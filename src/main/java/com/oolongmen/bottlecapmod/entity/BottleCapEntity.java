package com.oolongmen.bottlecapmod.entity;

import com.oolongmen.bottlecapmod.ModEntities;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.BottleCapConfig;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import com.oolongmen.bottlecapmod.physics.CapFriction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * 瓶盖实体。两种状态：放在地上等人弹（PLACED），或者正在飞（FLYING）。
 *
 * 物理是自己算的：不用原版 Entity#move 的那套碰撞，
 * 因为这里要的是"碰到方块反弹指定的次数，再落地"，原版那套只会贴住不动。
 *
 * 物理在两个端都跑（和原版弹射物一样）：客户端预测位移，服务端权威结算。
 * 只有伤害、掉落、扣耐久这类改世界的操作限在服务端。
 */
public class BottleCapEntity extends net.minecraft.world.entity.projectile.Projectile {

    /** 掉落物上的归属标记：只有写进去的那个玩家能捡。 */
    public static final String OWNER_TAG = "BottleCapOwner";

    private static final EntityDataAccessor<ItemStack> DATA_STACK =
            SynchedEntityData.defineId(BottleCapEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> DATA_TILT =
            SynchedEntityData.defineId(BottleCapEntity.class, EntityDataSerializers.FLOAT);

    /** 每 tick 的重力，比原版物品轻一点，飞得更远。 */
    private static final double GRAVITY = 0.02D;
    /** 空气阻力。 */
    private static final double DRAG = 0.98D;
    /** 撞实体后整体速度保留比例。 */
    private static final double ENTITY_BOUNCE_KEEP = 0.6D;
    /** 撞实体后竖直分量保留比例。 */
    private static final double VERTICAL_BOUNCE_KEEP = 0.85D;
    /** 撞到另一个瓶盖时，速度传递给对方的比例。 */
    private static final double CAP_TRANSFER = 0.75D;
    /**
     * 有抬升的弹射：满蓄力总位移里，靠地面摩擦压住的那部分占比（其余是起跳初期白送的空中段）。
     * 贴地滑行（点上半部分、不给抬升）时这段空中白送不存在，因子取 1.0，见 {@link #horizontalKeep()}。
     */
    private static final double SLIDE_SHARE = 0.532D;

    /** 低于这个速度就认为停下（不再消耗物理，也不做自转渲染）。 */
    private static final double REST_SPEED = 0.06D;

    /** 物理追踪开关：-Dbottlecap.phystrace=true 时逐 tick 打印碰撞细节。 */
    private static final boolean TRACE = Boolean.getBoolean("bottlecap.phystrace");
    private static final org.slf4j.Logger LOGGER =
            org.slf4j.LoggerFactory.getLogger("bottlecapmod");

    private static final double NORMAL_MIN_SPEED = 0.35D;
    private static final double NORMAL_MAX_SPEED = 1.15D;
    private static final double WEAPON_MIN_SPEED = 0.70D;
    private static final double WEAPON_MAX_SPEED = 1.90D;
    /** 主手剑的攻击伤害折进瓶盖伤害的比例（铁剑 6.0 → +1.5）。 */
    private static final float SWORD_BONUS_SHARE = 0.25F;

    /**
     * 点最下沿时给的初始竖直速度：顶点约 1.5 格。
     * 数值是按「重力 0.02 + 竖直阻力 0.98」逐 tick 模拟反解出来的，
     * 不是 sqrt(2gh)——有阻力时同样的初速到不了 1.5 格。
     */
    private static final double LIFT_MAX = 0.2782D;
    /** 点在竖向中部时给的最低抬升，刚好离地（顶点约 0.1 格）。 */
    private static final double LIFT_MIN = 0.0768D;
    /** 蓄力倾斜每 tick 给的侧向加速度。 */
    private static final double DRIFT_ACCEL = 0.006D;

    /** 撞方块/实体已经反弹的次数。 */
    private int bounceCount;
    /** 被左键累积的伤害。 */
    private float accumulatedDamage;
    /**
     * 放置这枚瓶盖的玩家：只有他能左键把它打成掉落物。
     * 注意这是**实体**上的数据，瓶盖物品本身不带，所以把物品给别人之后，对方再放下就归他。
     */
    private UUID placerUuid;
    /**
     * 最后一次把它弹出去的玩家：用来豁免"不会打到弹射者自己"，也是下线时连带消失的依据。
     * 别人弹你的瓶盖时只改这个，不改放置者。
     */
    private UUID launcherUuid;
    /**
     * 上一次弹射是不是手里拿着剑做的：只决定"能不能造成伤害"，纯服务端字段。
     * 不放进同步数据——它不影响外观，也不该把瓶盖分成"两种东西"。
     */
    private boolean weaponLaunched;

    /**
     * 本次弹射给的竖直初速（0 = 点在上半部分，瓶盖全程贴地滑行）。
     * 距离预算要按它分两档：贴地滑行没有起跳白送的空中段，不能再打 {@link #SLIDE_SHARE} 折扣。
     */
    private double launchLift;
    /** 主手剑的攻击伤害折算过来的额外伤害（已乘 0.25），空手弹射为 0。 */
    private float swordBonus;

    public BottleCapEntity(EntityType<? extends net.minecraft.world.entity.projectile.Projectile> type, Level level) {
        // 继承 Projectile（而不是裸 Entity）：方块的 onProjectileHit 系列钩子、投掷物震动事件
        // 都要求 Projectile 参数，这样"标靶、钟、蜡烛、TNT、紫颂花"等等才能按原版弹射物反应。
        super(type, level);
        // 物理与碰撞仍然自己算，禁掉原版的物理与碰撞挤压
        this.noPhysics = true;
    }

    // ---------------------------------------------------------------- 数据

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STACK, ItemStack.EMPTY);
        this.entityData.define(DATA_TILT, 0.0F);
    }

    public ItemStack getStack() {
        return this.entityData.get(DATA_STACK);
    }

    public void setStack(ItemStack stack) {
        this.entityData.set(DATA_STACK, stack);
    }

    /**
     * 是否在运动：只有"速度是不是 0"这一个判据。
     *
     * <p>瓶盖没有"放置 / 飞行"两种状态——放下、飞行、落地静止都只是速度不同的同一个实体，
     * 所以任何时刻都能被弹射，也不需要额外的状态字段去同步。
     */
    public boolean isInMotion() {
        return getDeltaMovement().lengthSqr() > REST_SPEED * REST_SPEED;
    }

    /** 上一次弹射是不是剑弹射（决定能不能造成伤害）。 */
    public boolean isWeaponThrow() {
        return this.weaponLaunched;
    }

    /** 蓄力时倾斜的量，-1..1，正值为向右手侧偏。 */
    public float tilt() {
        return this.entityData.get(DATA_TILT);
    }

    public void setTilt(float tilt) {
        this.entityData.set(DATA_TILT, Math.max(-1.0F, Math.min(1.0F, tilt)));
    }

    public UUID placerUuid() {
        return this.placerUuid;
    }

    public void setPlacer(UUID uuid) {
        this.placerUuid = uuid;
    }

    public UUID launcherUuid() {
        return this.launcherUuid;
    }

    public void setLauncher(UUID uuid) {
        this.launcherUuid = uuid;
    }

    /**
     * 这个玩家能不能弹这枚瓶盖。
     *
     * <p>带「忠诚」的瓶盖只认放置者——别人弹不了，但也不会自己飞回来（跟三叉戟不同）。
     * 没被放置过的瓶盖实体没有放置者（物品栏里的物品本来就不带这个数据），不受限制。
     */
    public boolean acceptsLaunchFrom(Player player) {
        if (this.placerUuid == null) {
            return true;
        }
        ItemStack stack = getStack();
        boolean loyal = !stack.isEmpty()
                && net.minecraft.world.item.enchantment.EnchantmentHelper
                        .getItemEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.LOYALTY, stack) > 0;
        return !loyal || this.placerUuid.equals(player.getUUID());
    }

    /** 当前瓶盖的材质；物品不正常时退回塑料，保证不崩。 */
    public CapMaterial material() {
        return getStack().getItem() instanceof BottleCapItem cap ? cap.material() : CapMaterial.PLASTIC;
    }

    /** 左键打几下才会掉：越好打的材质越结实。 */
    private float breakThreshold() {
        return Math.max(2.0F, material().durability() / 64.0F);
    }

    // ---------------------------------------------------------------- 存档

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        ItemStack stack = getStack();
        if (!stack.isEmpty()) {
            tag.put("Stack", stack.save(new CompoundTag()));
        }
        // 飞行中保存动量：服务端重启 / 退出重进后瓶盖继续按原速度和方向飞。
        Vec3 motion = getDeltaMovement();
        tag.putDouble("MotionX", motion.x);
        tag.putDouble("MotionY", motion.y);
        tag.putDouble("MotionZ", motion.z);
        tag.putBoolean("WeaponThrow", this.weaponLaunched);
        tag.putDouble("LaunchLift", this.launchLift);
        tag.putFloat("SwordBonus", this.swordBonus);
        tag.putFloat("Tilt", tilt());
        tag.putInt("Bounces", this.bounceCount);
        tag.putFloat("DamageAccum", this.accumulatedDamage);
        if (this.placerUuid != null) {
            tag.putUUID("Placer", this.placerUuid);
        }
        if (this.launcherUuid != null) {
            tag.putUUID("Launcher", this.launcherUuid);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Stack")) {
            setStack(ItemStack.of(tag.getCompound("Stack")));
        }
        if (tag.contains("MotionX")) {
            setDeltaMovement(tag.getDouble("MotionX"), tag.getDouble("MotionY"), tag.getDouble("MotionZ"));
        }
        this.weaponLaunched = tag.getBoolean("WeaponThrow");
        this.launchLift = tag.getDouble("LaunchLift");
        this.swordBonus = tag.getFloat("SwordBonus");
        setTilt(tag.getFloat("Tilt"));
        this.bounceCount = tag.getInt("Bounces");
        this.accumulatedDamage = tag.getFloat("DamageAccum");
        if (tag.hasUUID("Placer")) {
            this.placerUuid = tag.getUUID("Placer");
        } else if (tag.hasUUID("Owner")) {
            // 旧档只有 Owner，那时它同时表示放置者与弹射者
            this.placerUuid = tag.getUUID("Owner");
            this.launcherUuid = this.placerUuid;
        }
        if (tag.hasUUID("Launcher")) {
            this.launcherUuid = tag.getUUID("Launcher");
        }
    }

    // ---------------------------------------------------------------- tick

    @Override
    public void tick() {
        super.tick();
        // 统一模型：只要有速度就跑物理；速度归零就自然停下，没有状态切换。
        if (isInMotion()) {
            tickFlight();
        }
    }

    /**
     * 蓄力倾斜带来的侧向漂移：每 tick 沿"当前速度方向的右侧"加一点加速度。
     * 用当前速度方向算右侧，所以轨迹是越飞越弯的弧线，而不是整体平移。
     */
    private void applyTiltDrift() {
        float tilt = tilt();
        if (tilt == 0.0F) {
            return;
        }
        Vec3 motion = getDeltaMovement();
        Vec3 horizontal = new Vec3(motion.x, 0.0D, motion.z);
        if (horizontal.lengthSqr() < 1.0E-4D) {
            return;
        }
        Vec3 right = new Vec3(-horizontal.z, 0.0D, horizontal.x).normalize();
        setDeltaMovement(motion.add(right.scale(tilt * DRIFT_ACCEL)));
    }

    private void tickFlight() {
        applyTiltDrift();

        Vec3 motion = getDeltaMovement();
        // 水平动量按「底面接触的方块」衰减，竖直方向仍走重力与空气阻力。
        double keep = horizontalKeep();
        // 贴地滑行时不能再施加重力：每 tick 下沉 2 厘米会穿进地面方块，下一 tick 就撞上方块侧面当场停住。
        // 这也是"点上半部分不给抬升"时距离只剩一小段的根因。
        boolean grounded = motion.y <= 0.0D && CapFriction.touchingFloor(level(), getBoundingBox());
        if (grounded) {
            stickToFloor();
        }
        double vy = grounded ? 0.0D : (motion.y - GRAVITY) * DRAG;
        motion = new Vec3(motion.x * keep, vy, motion.z * keep);

        Vec3 from = position();
        Vec3 to = from.add(motion);

        BlockHitResult blockHit = level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (TRACE) {
            LOGGER.info("[phystrace] from={} to={} hit={} dir={} at={}", from, to,
                    blockHit.getType(), blockHit.getDirection(), blockHit.getLocation());
        }
        if (blockHit.getType() != HitResult.Type.MISS) {
            onBlockHit(blockHit, motion);
            return;
        }

        setPos(to);
        // 关键：把本 tick 结算过的速度写回去，否则重力与阻力只作用一帧，
        // 瓶盖会以恒定速度无限飞（表现为"一直向上飞，到一定高度后消失"）。
        setDeltaMovement(motion);
        if (new Vec3(motion.x, 0.0D, motion.z).length() < REST_SPEED && Math.abs(motion.y) < REST_SPEED) {
            settle();
            return;
        }
        handleEntityHits(from, to, motion);
    }

    /**
     * 贴地时把高度钉在脚下方块顶面上方 1 毫米，避免零高度穿模。
     *
     * <p>位置本来就贴着地面时几乎不动；从半格台阶上滑下来时顺手落到新表面。
     */
    private void stickToFloor() {
        AABB box = getBoundingBox();
        net.minecraft.world.phys.BlockHitResult down = level().clip(new ClipContext(
                new Vec3(getX(), box.maxY, getZ()),
                new Vec3(getX(), box.minY - 0.5D, getZ()),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (down.getType() == HitResult.Type.MISS) {
            return;
        }
        double surface = down.getLocation().y + 1.0E-3D;
        if (Math.abs(getY() - surface) > 1.0E-6D) {
            setPos(getX(), surface, getZ());
        }
    }

    /** 方块反弹：沿命中面的法线反射，反弹次数用完或速度过低就落地。 */
    private void onBlockHit(BlockHitResult hit, Vec3 motion) {
        Vec3 normal = new Vec3(
                hit.getDirection().getStepX(),
                hit.getDirection().getStepY(),
                hit.getDirection().getStepZ());
        setPos(hit.getLocation().add(normal.scale(0.02D)));

        // 原版弹射物的方块交互：标靶计强度、钟被敲响、蜡烛/营火被点燃、TNT 被引爆、
        // 紫颂花被打掉、避雷针/紫水晶/大垂滴叶等各自的反应。
        net.minecraft.world.level.block.state.BlockState hitState =
                level().getBlockState(hit.getBlockPos());
        if (!hitState.isAir()) {
            hitState.onProjectileHit(level(), hitState, hit, this);
            if (!level().isClientSide) {
                // 给幽匿感测体留振动信号（原版箭落地同样会发）
                level().gameEvent(net.minecraft.world.level.gameevent.GameEvent.PROJECTILE_LAND,
                        hit.getBlockPos(), net.minecraft.world.level.gameevent.GameEvent.Context.of(this));
            }
        }

        // 贴地滑行：从上方落到方块顶面且下落很轻时，不算一次反弹，
        // 直接压平竖直速度、保留水平动量继续滑——摩擦由底面方块决定。
        if (hit.getDirection() == net.minecraft.core.Direction.UP
                && motion.y <= 0.0D && motion.y > -0.15D) {
            // 注意不能把位置改成命中点：命中点几乎在段首，会把本 tick 的水平位移整段吃掉。
            // 正确的做法是保留完整的水平步长，只把高度压到方块顶面。
            Vec3 flat = position().add(motion.x, 0.0D, motion.z);
            setPos(flat.x, hit.getLocation().y + 1.0E-3D, flat.z);
            Vec3 slid = new Vec3(motion.x, 0.0D, motion.z);
            if (slid.length() < REST_SPEED) {
                settle();
                return;
            }
            setDeltaMovement(slid);
            return;
        }
        double dot = motion.dot(normal);
        if (dot >= 0) {
            // 已经朝外侧运动（刚贴上去的抖一下），直接压住速度
            setDeltaMovement(motion.scale(0.5D));
            return;
        }

        Vec3 reflected = motion.subtract(normal.scale(2.0D * dot));
        double keep = material().bounceKeep();
        reflected = new Vec3(reflected.x * keep, reflected.y * 0.85D, reflected.z * keep);

        if (TRACE) {
            LOGGER.info("[phystrace] reflect dot={} normal={} motion={} reflected={} bounces={}",
                    dot, normal, motion, reflected, this.bounceCount);
        }
        this.bounceCount++;
        if (this.bounceCount > material().maxBounces() || reflected.length() < REST_SPEED) {
            settle();
            return;
        }

        if (level().isClientSide) {
            level().playLocalSound(getX(), getY(), getZ(),
                    SoundEvents.STONE_HIT, SoundSource.NEUTRAL, 0.35F, 1.4F, false);
        }
        setDeltaMovement(reflected);
    }

    /**
     * 与实体的碰撞：按「本 tick 的位移线段」扫掠，而不是只看移动之后的落点。
     *
     * <p>瓶盖一 tick 能走 1 格以上，只检查落点会直接穿过去（尤其是打迎面飞来的瓶盖或小体型的怪）；
     * 而且在 z 轴上越过目标后，中心连线会指向身后，法线判定误以为「已在远离」而不处理。
     * 这里取所有候选实体中沿运动方向最先命中的那个。
     */
    private void handleEntityHits(Vec3 from, Vec3 to, Vec3 motion) {
        Vec3 delta = to.subtract(from);
        AABB sweep = getBoundingBox().expandTowards(delta.x, delta.y, delta.z).inflate(0.15D);
        List<Entity> targets = level().getEntities(this, sweep,
                e -> e.isAlive() && !e.isSpectator() && e != this);

        Entity best = null;
        Vec3 hitPoint = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity target : targets) {
            java.util.Optional<Vec3> hit = target.getBoundingBox().inflate(0.05D).clip(from, to);
            if (hit.isEmpty()) {
                continue;
            }
            double dist = hit.get().distanceToSqr(from);
            if (dist < bestDist) {
                bestDist = dist;
                best = target;
                hitPoint = hit.get();
            }
        }
        if (best == null || hitPoint == null) {
            return;
        }
        // 退回到命中点稍前一点，避免下一次 tick 从实体内部开始
        Vec3 back = motion.lengthSqr() > 1.0E-9D ? motion.normalize().scale(0.02D) : Vec3.ZERO;
        setPos(hitPoint.subtract(back));
        onEntityHit(best, motion);
    }

    /**
     * 撞实体的反弹几何：
     * 取两个中心在水平面上的连线作为法线，反射面就是与这条连线垂直的竖直平面，
     * 所以只需把速度的水平分量按该法线做镜像，竖直分量只做衰减。
     */
    private void onEntityHit(Entity target, Vec3 motion) {
        Vec3 self = position();
        Vec3 other = target.position();
        double dx = self.x - other.x;
        double dz = self.z - other.z;

        Vec3 normal;
        if (dx * dx + dz * dz < 1.0E-4D) {
            // 正好重合：用速度的反方向兜底
            normal = new Vec3(-motion.x, 0.0D, -motion.z);
            if (normal.lengthSqr() < 1.0E-6D) {
                return;
            }
            normal = normal.normalize();
        } else {
            normal = new Vec3(dx, 0.0D, dz).normalize();
        }

        double dot = motion.dot(normal);
        if (dot >= 0) {
            // 已经在远离（擦边或从背后掠过），不处理，避免抖动
            return;
        }

        Vec3 reflected = motion.subtract(normal.scale(2.0D * dot));
        reflected = new Vec3(
                reflected.x * ENTITY_BOUNCE_KEEP,
                reflected.y * VERTICAL_BOUNCE_KEEP,
                reflected.z * ENTITY_BOUNCE_KEEP);

        if (target instanceof BottleCapEntity cap) {
            // 瓶盖之间只传速度，不传伤害
            if (!level().isClientSide) {
                Vec3 push = normal.scale(Math.abs(dot) * CAP_TRANSFER);
                cap.setDeltaMovement(cap.getDeltaMovement().add(push.x, 0.12D, push.z));
                cap.bounceCount = 0;
                if (cap.launcherUuid == null) {
                    cap.launcherUuid = this.launcherUuid;
                }
            }
        } else if (!level().isClientSide && canDamage(target)) {
            // 相对速度：撞向迎面走来的目标会更疼，跟着同向跑的目标就轻
            Vec3 relative = motion.subtract(target.getDeltaMovement());
            target.hurt(level().damageSources().thrown(this, launcherEntity()),
                    impactDamage(relative));
            target.push(normal.x * 0.4D, 0.1D, normal.z * 0.4D);
            level().playSound(null, getX(), getY(), getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.6F, 1.0F);

            // 只有真正造成伤害才扣耐久，扣到 0 就消失
            damageCap(1);
            if (isRemoved()) {
                return;
            }
        }

        // 沿法线推回接触面外侧，防止下一 tick 又判定到同一个实体
        setPos(position().add(normal.scale(0.02D)));
        this.bounceCount++;

        if (this.bounceCount > material().maxBounces() || reflected.length() < REST_SPEED) {
            settle();
        } else {
            setDeltaMovement(reflected);
        }
    }

    /**
     * 命中伤害 = 该材质的基准伤害 × 速度系数。
     *
     * <p>速度系数取当前速度与「普通蓄力最高速」的比：低于 35% 按 35% 算（慢速蹭一下也有最低伤害），
     * 高于 115% 按 115% 封顶（剑弹射的极速不至于一刀翻倍）。
     * 静止（已落地）的瓶盖根本不走这条路径，所以不会造成伤害。
     */
    /** 主手剑的攻击伤害 × 0.25；主手不是剑就是 0（副手的剑不算）。 */
    public static float swordBonusOf(Player player) {
        ItemStack main = player.getMainHandItem();
        if (!main.is(ItemTags.SWORDS)) {
            return 0.0F;
        }
        double attack = 1.0D; // 玩家的基础攻击伤害
        for (AttributeModifier modifier
                : main.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE)) {
            attack += modifier.getAmount();
        }
        return (float) (attack * SWORD_BONUS_SHARE);
    }

    public void setSwordBonus(float bonus) {
        this.swordBonus = Math.max(0.0F, bonus);
    }

    public float swordBonus() {
        return this.swordBonus;
    }

    private float impactDamage(Vec3 relativeMotion) {
        double speed = relativeMotion.length();
        double factor = Math.max(0.35D, Math.min(1.15D, speed / NORMAL_MAX_SPEED));
        // 主手剑的攻击伤害折 1/4 加到结果上：相对速度和材质仍然照旧起作用
        return (float) (material().damage() * factor + this.swordBonus);
    }

    /** 剑弹射才造成伤害，并且不打弹射者本人、不打其它瓶盖、不打创造玩家。 */
    private boolean canDamage(Entity target) {
        if (!isWeaponThrow()) {
            return false;
        }
        if (target instanceof BottleCapEntity) {
            return false;
        }
        if (target instanceof Player player && player.isCreative()) {
            return false;
        }
        return this.launcherUuid == null || !this.launcherUuid.equals(target.getUUID());
    }

    private Entity launcherEntity() {
        if (this.launcherUuid == null || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.getPlayerByUUID(this.launcherUuid);
    }

    /**
     * 扣耐久。归属玩家在线时走 ItemStack#hurt（能吃到耐久附魔与统计），
     * 不在线就直接改 damage 值，保证离线也扣得动。
     */
    /**
     * 扣耐久（公开给自检用）。
     *
     * <p>走 {@link ItemStack#hurt(int, net.minecraft.util.RandomSource, ServerPlayer)}，
     * 所以原版的「耐久」概率免伤、「经验修补」相关判定都照常生效；
     * 弹射者不在线时传 null 也会照常吃「耐久」，不会退化成固定扣减。
     */
    public void damageCap(int amount) {
        ItemStack stack = getStack();
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return;
        }

        ServerPlayer serverPlayer = launcherEntity() instanceof ServerPlayer player ? player : null;
        boolean broken = stack.hurt(amount, level().random, serverPlayer);
        setStack(stack);

        if (broken || stack.isEmpty() || stack.getDamageValue() >= stack.getMaxDamage()) {
            // 耐久耗尽：直接消失，不吐物品
            discard();
        }
    }

    /** 停下来：清速度、清倾斜、清掉剑弹射标记（之后不再造成伤害）。 */
    private void settle() {
        setDeltaMovement(Vec3.ZERO);
        this.bounceCount = 0;
        setTilt(0.0F);
        this.weaponLaunched = false;
        this.launchLift = 0.0D;
        this.swordBonus = 0.0F;
    }

    // ---------------------------------------------------------------- 交互

    /** 按住右键蓄力、松手弹射由自定义包执行，这里只吃掉右键，避免顺带触发周围方块。 */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        // 放置态与飞行态都吃掉右键：飞行中的瓶盖也能被再次弹射（甚至可以在空中打飞它）。
        return InteractionResult.SUCCESS;
    }

    /**
     * 每 tick 水平速度的保留比例。
     *
     * <p>基础阻尼由「正常方块 + 满蓄力 = {@code throw.full_charge_distance} 格」反解：
     * 水平速度 v 每 tick 乘 keep，累计位移 = v / (1 - keep) = v / baseDamping，
     * 所以 {@code baseDamping = 普通蓄力最高速 / 目标距离}。
     * 再乘上方块倍率（空气 0.1、粘液块 2……）。
     */
    private double horizontalKeep() {
        double targetDistance = Math.max(0.5D,
                BottleCapConfig.throwFullChargeDistance() * materialDistanceScale());
        // 有抬升时：起跳后先有几 tick 处于空中（摩擦按空气算，几乎不减速），这段白送的位移
        //   让"纯滑行距离"只需要覆盖总目标的 53.2%（系数由 phystest 反解）。
        // 无抬升时（点上半部分）：全程贴地滑行，纯等比衰减。位移和 = v0(1-base)/base，
        //   要让它是 D，就得 base = v0/(D + v0)——注意不能写成 v0/D，那样会少掉 v0 那一截。
        double base = this.launchLift > 0.0D
                ? NORMAL_MAX_SPEED / (targetDistance * SLIDE_SHARE)
                : NORMAL_MAX_SPEED / (targetDistance + NORMAL_MAX_SPEED);
        double multiplier = CapFriction.under(level(), getBoundingBox());
        return Math.max(0.05D, Math.min(0.995D, 1.0D - base * multiplier));
    }

    /**
     * 等级越高飞得越短：每级扣 3%，高等级重盖滑行段明显更短。
     * 等级 0 = 1.0（满蓄力 5 格），等级 22 ≈ 0.34（约 1.7 格），下限 0.25。
     */
    private double materialDistanceScale() {
        int level = com.oolongmen.bottlecapmod.item.MoonlightBoxTier.indexOf(material());
        return Math.max(0.25D, 1.0D - BottleCapConfig.throwDistanceLossPerLevel() * Math.max(0, level));
    }

    /**
     * 点击瓶盖弹射（新模式）：方向由点击位置决定，竖直分量只由点击高度决定。
     *
     * @param hitY 点击点在包围盒里的相对高度 0..1；0.5 及以上不再额外抬升
     * @param dirX 水平方向 X（已归一化；传 0 表示回退到玩家视线水平方向）
     * @param dirZ 水平方向 Z
     */
    public void launchFromClick(Player player, float power, boolean weaponThrow,
                                float hitY, float dirX, float dirZ, float tilt) {
        float clamped = Math.max(0.0F, Math.min(1.0F, power));

        this.bounceCount = 0;
        this.launcherUuid = player.getUUID();
        this.weaponLaunched = weaponThrow;
        setTilt(tilt);

        double min = weaponThrow ? WEAPON_MIN_SPEED : NORMAL_MIN_SPEED;
        double max = weaponThrow ? WEAPON_MAX_SPEED : NORMAL_MAX_SPEED;
        double speed = min + (max - min) * clamped;

        Vec3 horizontal = new Vec3(dirX, 0.0D, dirZ);
        if (horizontal.lengthSqr() < 1.0E-6D) {
            Vec3 view = player.getViewVector(1.0F);
            horizontal = new Vec3(view.x, 0.0D, view.z);
        }
        if (horizontal.lengthSqr() < 1.0E-9D) {
            horizontal = new Vec3(0.0D, 0.0D, 1.0D);
        }
        horizontal = horizontal.normalize();

        double lift = liftFor(hitY);
        this.launchLift = lift;
        setDeltaMovement(horizontal.x * speed, lift, horizontal.z * speed);

        if (level().isClientSide) {
            return;
        }
        level().playSound(null, getX(), getY(), getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.6F, 1.1F);
    }

    /**
     * 点击高度 → 竖直初速。
     *
     * <p>竖向中部（hitY = 0.5）给 {@link #LIFT_MIN}，刚好离地；
     * 越往下越大，最下沿（hitY = 0）给 {@link #LIFT_MAX}，顶点约 1.5 格；
     * 上半部分不给抬升，瓶盖只会贴着地面滑出去。
     */
    public static double liftFor(float hitY) {
        if (hitY > 0.5F) {
            return 0.0D;
        }
        double t = Math.max(0.0D, Math.min(1.0D, (0.5D - hitY) / 0.5D));
        return LIFT_MIN + (LIFT_MAX - LIFT_MIN) * t;
    }

    /**
     * 蓄力弹射（旧规则，仅用于副手对空投掷：没有点击点，只能按视线方向）。
     *
     * @param power       蓄力值 0..1
     * @param weaponThrow 是否用剑弹射（决定伤害与速度档位）
     * @param hitY        点击点在瓶盖包围盒里的相对高度 0..1；小于 0.5 会给一个向上初速
     * @param tilt        蓄力时按左右方向键积累的倾斜量 -1..1
     */
    public void launch(Player player, float power, boolean weaponThrow, float hitY, float tilt) {
        float clamped = Math.max(0.0F, Math.min(1.0F, power));

        this.bounceCount = 0;
        this.launcherUuid = player.getUUID();
        this.weaponLaunched = weaponThrow;
        setTilt(tilt);

        double min = weaponThrow ? WEAPON_MIN_SPEED : NORMAL_MIN_SPEED;
        double max = weaponThrow ? WEAPON_MAX_SPEED : NORMAL_MAX_SPEED;
        double speed = min + (max - min) * clamped;
        Vec3 direction = player.getViewVector(1.0F).scale(speed);

        // 点得越靠下沿，起飞越高；最下沿对应约 1.5 格顶点
        double lift = hitY < 0.5F ? (0.5D - hitY) / 0.5D * LIFT_MAX : 0.0D;
        this.launchLift = lift;
        setDeltaMovement(direction.x, direction.y + lift, direction.z);

        if (level().isClientSide) {
            return;
        }
        level().playSound(null, getX(), getY(), getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.6F, 1.1F);
    }

    /**
     * 左键造成伤害。只有所有者能用空手或任意工具把它打成掉落物。
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) {
            return false;
        }
        // 只有玩家能击落，生物/爆炸/箭都不行
        if (!(source.getEntity() instanceof Player attacker)) {
            return false;
        }
        // 只认放置者：别人弹得再花，也得等放置者自己来收
        if (this.placerUuid != null && !this.placerUuid.equals(attacker.getUUID())) {
            level().playSound(null, getX(), getY(), getZ(),
                    SoundEvents.ARMOR_EQUIP_IRON, SoundSource.NEUTRAL, 0.25F, 1.6F);
            return false;
        }

        this.accumulatedDamage += amount;
        level().playSound(null, getX(), getY(), getZ(),
                SoundEvents.STONE_HIT, SoundSource.NEUTRAL, 0.4F, 1.3F);

        if (this.accumulatedDamage >= breakThreshold()) {
            dropStack();
            discard();
        }
        return true;
    }

    private void dropStack() {
        ItemStack stack = getStack();
        if (stack.isEmpty()) {
            return;
        }
        ItemStack dropped = stack.copy();
        if (this.placerUuid != null) {
            // 掉落物短暂只允许放置者拾取，见 ItemEntityOwnerMixin
            dropped.getOrCreateTag().putUUID(OWNER_TAG, this.placerUuid);
        }
        ItemEntity itemEntity = new ItemEntity(level(), getX(), getY() + 0.2D, getZ(), dropped);
        itemEntity.setDefaultPickUpDelay();
        level().addFreshEntity(itemEntity);
    }

    /** 准星能选中，左键才打得到。 */
    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public float getPickRadius() {
        return 0.5F;
    }

    /** 不做实体碰撞挤压，玩家不会被人为挡住。 */
    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    // ---------------------------------------------------------------- 工具

    public static BottleCapEntity create(Level level, Vec3 pos, ItemStack stack) {
        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, level);
        cap.setStack(stack);
        cap.setPos(pos);
        return cap;
    }
}
