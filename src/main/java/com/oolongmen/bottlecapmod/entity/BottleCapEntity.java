package com.oolongmen.bottlecapmod.entity;

import com.oolongmen.bottlecapmod.ModEntities;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.item.CapMaterial;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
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
public class BottleCapEntity extends Entity {

    public static final byte STATE_PLACED = 0;
    public static final byte STATE_FLYING = 1;

    private static final EntityDataAccessor<ItemStack> DATA_STACK =
            SynchedEntityData.defineId(BottleCapEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Byte> DATA_STATE =
            SynchedEntityData.defineId(BottleCapEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> DATA_WEAPON =
            SynchedEntityData.defineId(BottleCapEntity.class, EntityDataSerializers.BOOLEAN);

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
    /** 低于这个速度就认为飞不动了，转为放置状态。 */
    private static final double REST_SPEED = 0.06D;

    private static final double NORMAL_MIN_SPEED = 0.35D;
    private static final double NORMAL_MAX_SPEED = 1.15D;
    private static final double WEAPON_MIN_SPEED = 0.70D;
    private static final double WEAPON_MAX_SPEED = 1.90D;

    /** 撞方块已经反弹的次数。 */
    private int bounceCount;
    /** 被左键累积的伤害。 */
    private float accumulatedDamage;
    /** 弹射者，用来豁免"不能打到自己"。 */
    private UUID ownerUuid;

    public BottleCapEntity(EntityType<?> type, Level level) {
        super(type, level);
        // 自己算碰撞，禁掉原版的物理与碰撞挤压
        this.noPhysics = true;
    }

    // ---------------------------------------------------------------- 数据

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_STACK, ItemStack.EMPTY);
        this.entityData.define(DATA_STATE, STATE_PLACED);
        this.entityData.define(DATA_WEAPON, false);
    }

    public ItemStack getStack() {
        return this.entityData.get(DATA_STACK);
    }

    public void setStack(ItemStack stack) {
        this.entityData.set(DATA_STACK, stack);
    }

    public byte state() {
        return this.entityData.get(DATA_STATE);
    }

    private void setState(byte state) {
        this.entityData.set(DATA_STATE, state);
    }

    public boolean isPlaced() {
        return state() == STATE_PLACED;
    }

    public boolean isFlying() {
        return state() == STATE_FLYING;
    }

    /** 这次飞行是不是剑弹射（决定能不能造成伤害）。 */
    public boolean isWeaponThrow() {
        return this.entityData.get(DATA_WEAPON);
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
        tag.putByte("State", state());
        tag.putBoolean("WeaponThrow", isWeaponThrow());
        tag.putInt("Bounces", this.bounceCount);
        tag.putFloat("DamageAccum", this.accumulatedDamage);
        if (this.ownerUuid != null) {
            tag.putUUID("Owner", this.ownerUuid);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Stack")) {
            setStack(ItemStack.of(tag.getCompound("Stack")));
        }
        setState(tag.getByte("State"));
        this.entityData.set(DATA_WEAPON, tag.getBoolean("WeaponThrow"));
        this.bounceCount = tag.getInt("Bounces");
        this.accumulatedDamage = tag.getFloat("DamageAccum");
        if (tag.hasUUID("Owner")) {
            this.ownerUuid = tag.getUUID("Owner");
        }
    }

    // ---------------------------------------------------------------- tick

    @Override
    public void tick() {
        super.tick();
        if (isFlying()) {
            tickFlight();
        }
    }

    private void tickFlight() {
        Vec3 motion = getDeltaMovement();
        motion = new Vec3(motion.x * DRAG, (motion.y - GRAVITY) * DRAG, motion.z * DRAG);

        Vec3 from = position();
        Vec3 to = from.add(motion);

        BlockHitResult blockHit = level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (blockHit.getType() != HitResult.Type.MISS) {
            onBlockHit(blockHit, motion);
            return;
        }

        setPos(to);
        handleEntityHits(motion);
    }

    /** 方块反弹：沿命中面的法线反射，反弹次数用完或速度过低就落地。 */
    private void onBlockHit(BlockHitResult hit, Vec3 motion) {
        Vec3 normal = new Vec3(
                hit.getDirection().getStepX(),
                hit.getDirection().getStepY(),
                hit.getDirection().getStepZ());
        setPos(hit.getLocation().add(normal.scale(0.02D)));

        double dot = motion.dot(normal);
        if (dot >= 0) {
            // 已经朝外侧运动（刚贴上去的抖一下），直接压住速度
            setDeltaMovement(motion.scale(0.5D));
            return;
        }

        Vec3 reflected = motion.subtract(normal.scale(2.0D * dot));
        double keep = material().bounceKeep();
        reflected = new Vec3(reflected.x * keep, reflected.y * 0.85D, reflected.z * keep);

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

    /** 与实体的碰撞。一个 tick 只处理最近的一个。 */
    private void handleEntityHits(Vec3 motion) {
        AABB box = getBoundingBox().inflate(0.15D);
        List<Entity> targets = level().getEntities(this, box,
                e -> e.isAlive() && !e.isSpectator() && e != this);
        for (Entity target : targets) {
            if (!box.intersects(target.getBoundingBox())) {
                continue;
            }
            onEntityHit(target, motion);
            return;
        }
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
                cap.setState(STATE_FLYING);
                cap.bounceCount = 0;
                if (cap.ownerUuid == null) {
                    cap.ownerUuid = this.ownerUuid;
                }
            }
        } else if (!level().isClientSide && canDamage(target)) {
            target.hurt(level().damageSources().thrown(this, ownerEntity()),
                    material().damage());
            target.push(normal.x * 0.4D, 0.1D, normal.z * 0.4D);
            level().playSound(null, getX(), getY(), getZ(),
                    SoundEvents.SHIELD_BLOCK, SoundSource.NEUTRAL, 0.6F, 1.0F);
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
        return this.ownerUuid == null || !this.ownerUuid.equals(target.getUUID());
    }

    private Entity ownerEntity() {
        if (this.ownerUuid == null || !(level() instanceof ServerLevel serverLevel)) {
            return null;
        }
        return serverLevel.getPlayerByUUID(this.ownerUuid);
    }

    private void settle() {
        setState(STATE_PLACED);
        setDeltaMovement(Vec3.ZERO);
        this.bounceCount = 0;
        this.entityData.set(DATA_WEAPON, false);
    }

    // ---------------------------------------------------------------- 交互

    /** 按住右键蓄力、松手弹射由自定义包执行，这里只吃掉右键，避免顺带触发周围方块。 */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (isFlying()) {
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * 蓄力弹射。power 是 0..1 的蓄力值，weaponThrow 表示这次是用剑弹的。
     */
    public void launch(Player player, float power, boolean weaponThrow) {
        float clamped = Math.max(0.0F, Math.min(1.0F, power));

        setState(STATE_FLYING);
        this.bounceCount = 0;
        this.ownerUuid = player.getUUID();
        this.entityData.set(DATA_WEAPON, weaponThrow);

        double min = weaponThrow ? WEAPON_MIN_SPEED : NORMAL_MIN_SPEED;
        double max = weaponThrow ? WEAPON_MAX_SPEED : NORMAL_MAX_SPEED;
        double speed = min + (max - min) * clamped;
        setDeltaMovement(player.getViewVector(1.0F).scale(speed));

        if (level().isClientSide) {
            return;
        }

        ItemStack stack = getStack();
        if (stack.isDamageableItem()) {
            stack.hurt(1, level().random, player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
        }
        if (stack.isEmpty() || stack.getDamageValue() >= stack.getMaxDamage()) {
            // 耐久耗尽：直接消失，不吐物品
            discard();
            return;
        }
        level().playSound(null, getX(), getY(), getZ(),
                SoundEvents.SNOWBALL_THROW, SoundSource.NEUTRAL, 0.6F, 1.1F);
    }

    /**
     * 左键造成伤害。用空手或任意工具打，累积到阈值就掉落成物品。
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) {
            return false;
        }
        if (source.getEntity() == null && source.getDirectEntity() == null) {
            // 只接受实体造成的伤害（玩家、生物、弹射物都算）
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
        ItemEntity itemEntity = new ItemEntity(level(), getX(), getY() + 0.2D, getZ(), stack.copy());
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
        cap.setState(STATE_PLACED);
        return cap;
    }
}
