package com.oolongmen.bottlecapmod.debug;

import com.mojang.authlib.GameProfile;
import com.oolongmen.bottlecapmod.BottleCapConfig;
import com.oolongmen.bottlecapmod.BottleCapMod;
import com.oolongmen.bottlecapmod.ModEntities;
import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import com.oolongmen.bottlecapmod.item.MoonlightBoxTier;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.ItemTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * 服务端自检：新弹射模型的定量验证（无客户端）。
 *
 * <p>模拟一条 41 格长的地台，把瓶盖放在起点、按「点击中部 / 点击下沿」两种抬升分别弹出去，
 * 记录水平位移、最大抬升、静止 tick。用来回答三件事：
 * <ul>
 *   <li>草方块 + 满蓄力 = {@code throw.full_charge_distance} 格（默认 5）；</li>
 *   <li>冰 / 粘液块 按各自的倍率缩短或拉长；</li>
 *   <li>点击中部只抬一点点、点击下沿顶点约 1.5 格。</li>
 * </ul>
 *
 * <p>开关 {@code -Dbottlecap.phystest=true}，跑完自动关服。
 */
public final class PhysicsSelfTest {

    private PhysicsSelfTest() {
    }

    /** 地台长度（格）：空气场景要飞到 50 格，这里给足余量。 */
    private static final int PLATFORM = 60;

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (!Boolean.getBoolean("bottlecap.phystest")) {
                return;
            }
            try {
                run(server);
            } catch (Throwable t) {
                BottleCapMod.LOGGER.warn("[phystest] 物理自检异常", t);
            }
            SelfTestExit.schedule(server);
        });
    }

    private static void run(MinecraftServer server) {
        ServerLevel world = server.overworld();
        ServerPlayer fake = new ServerPlayer(server, world,
                new GameProfile(UUID.nameUUIDFromBytes("bcphysics".getBytes()), "bcphysics"));
        fake.setPos(0.5D, 101.0D, 0.5D);
        fake.setYRot(0.0F);   // 朝 +Z
        fake.setXRot(0.0F);

        BottleCapMod.LOGGER.info("[phystest] full_charge_distance = {}，平台方块倍率 {}",
                BottleCapConfig.throwFullChargeDistance(), BottleCapConfig.frictionBlocks());

        // 方向固定朝 +Z，点击高度 0.5 → 只给最小抬升
        double fullMiddle = probe(world, fake, "grass-full-middle", Blocks.GRASS_BLOCK, 1.0F, 0.5F, true);
        probe(world, fake, "grass-full-bottom", Blocks.GRASS_BLOCK, 1.0F, 0.0F, true);
        // 点上半部分 = 不给抬升、全程贴地滑行（实机最常见的情况，必须也是满蓄力距离）
        double fullTop = probe(world, fake, "grass-full-top", Blocks.GRASS_BLOCK, 1.0F, 0.85F, true);
        probe(world, fake, "ice-full-top", Blocks.ICE, 1.0F, 0.85F, true);
        double target = BottleCapConfig.throwFullChargeDistance();
        boolean topReach = Math.abs(fullTop - target) <= target * 0.15D;
        boolean consistent = Math.abs(fullTop - fullMiddle) <= target * 0.15D;
        BottleCapMod.LOGGER.info("[phystest] grounded-reach 目标={} 贴地={} 抬升={} -> {}",
                target, String.format("%.3f", fullTop), String.format("%.3f", fullMiddle),
                (topReach && consistent) ? "OK" : "FAIL");
        probe(world, fake, "grass-zero-middle", Blocks.GRASS_BLOCK, 0.0F, 0.5F, true);
        probe(world, fake, "ice-full-middle", Blocks.ICE, 1.0F, 0.5F, true);
        probe(world, fake, "slime-full-middle", Blocks.SLIME_BLOCK, 1.0F, 0.5F, true);
        probe(world, fake, "air-full-middle", null, 1.0F, 0.5F, false);

        // 等级越高飞得越短
        probeMaterial(world, fake, "cap-plastic", CapMaterial.PLASTIC);
        probeMaterial(world, fake, "cap-copper", CapMaterial.COPPER);
        probeMaterial(world, fake, "cap-gold", CapMaterial.GOLD);

        targetProbe(world, fake);
        extraChecks(server, world, fake);
    }

    /** 同一场景换材质，验证「等级越高距离越短」。 */
    private static void probeMaterial(ServerLevel world, ServerPlayer fake, String label, CapMaterial material) {
        clearPlatform(world, Blocks.GRASS_BLOCK);
        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        cap.setStack(new ItemStack(ModItems.cap(material)));
        cap.setPos(0.5D, 100.0D, 0.5D);
        cap.setPlacer(fake.getUUID());
        double startZ = cap.getZ();
        cap.launchFromClick(fake, 1.0F, false, 0.5F, 0.0F, 1.0F, 0.0F);
        for (int i = 0; i < 400; i++) {
            cap.tick();
            if (!cap.isInMotion() || cap.isRemoved() || cap.getZ() > PLATFORM) {
                break;
            }
        }
        BottleCapMod.LOGGER.info("[phystest] {} -> distance={} state={}",
                label, String.format("%.3f", cap.getZ() - startZ), cap.isInMotion() ? "MOVING" : "REST");
        cap.discard();
    }

    /**
     * 三条不依赖客户端的验证：
     * 动量存档往返（= 重启后续飞）、飞行中再次弹射、剑弹射的伤害与速度/材质相关。
     */
    private static void extraChecks(MinecraftServer server, ServerLevel world, ServerPlayer fake) {
        // A. 存档往返：写完 NBT 再读回来，动量与状态必须一致
        BottleCapEntity a = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        a.setStack(new ItemStack(ModItems.cap(CapMaterial.PLASTIC)));
        a.setPos(1.5D, 100.0D, 1.5D);
        a.launchFromClick(fake, 1.0F, true, 0.0F, 0.0F, 1.0F, 0.0F);
        CompoundTag tag = new CompoundTag();
        a.saveWithoutId(tag);
        BottleCapEntity b = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        b.load(tag);
        double diff = b.getDeltaMovement().distanceTo(a.getDeltaMovement());
        BottleCapMod.LOGGER.info("[phystest] motion-roundtrip flying={} dMotion={} speed={} -> {}",
                b.isInMotion(), String.format("%.5f", diff),
                String.format("%.3f", b.getDeltaMovement().length()),
                (b.isInMotion() && diff < 1.0E-6D) ? "OK" : "FAIL");

        // B. 飞行中再次弹射：反向再弹一次，状态必须仍是 FLYING 且方向真的反过来
        for (int i = 0; i < 3; i++) {
            a.tick();
        }
        a.launchFromClick(fake, 1.0F, false, 0.5F, 0.0F, -1.0F, 0.0F);
        BottleCapMod.LOGGER.info("[phystest] relaunch flying={} vz={} -> {}",
                a.isInMotion(), String.format("%.3f", a.getDeltaMovement().z),
                (a.isInMotion() && a.getDeltaMovement().z < -0.3D) ? "OK" : "FAIL");
        a.discard();

        // C. 伤害：剑弹射打出伤害，空手弹射为 0
        damageProbe(world, fake, "weapon-hit", true, 0.0D);
        damageProbe(world, fake, "weapon-hit-closing", true, -0.4D);
        damageProbe(world, fake, "barehit", false, 0.0D);
        pigProbe(world, fake);

        // D. 只有放置者能把它打成掉落物
        ServerPlayer other = new ServerPlayer(server, world,
                new GameProfile(UUID.nameUUIDFromBytes("bcother".getBytes()), "bcother"));
        BottleCapEntity p = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        p.setStack(new ItemStack(ModItems.cap(CapMaterial.COPPER)));
        p.setPos(2.5D, 100.0D, 2.5D);
        p.setPlacer(fake.getUUID());
        world.addFreshEntity(p);
        boolean blocked = !p.hurt(world.damageSources().playerAttack(other), 100.0F) && !p.isRemoved();
        boolean allowed = p.hurt(world.damageSources().playerAttack(fake), 100.0F) && p.isRemoved();
        BottleCapMod.LOGGER.info("[phystest] placer-lock 他人击打被拒={} 放置者击落={} -> {}",
                blocked, allowed, (blocked && allowed) ? "OK" : "FAIL");

        // E. 忠诚：带忠诚的瓶盖只认放置者；没放过的不限制
        ItemStack loyalStack = new ItemStack(ModItems.cap(CapMaterial.COPPER));
        loyalStack.enchant(Enchantments.LOYALTY, 1);
        BottleCapEntity loyal = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        loyal.setStack(loyalStack);
        loyal.setPlacer(fake.getUUID());
        boolean onlyPlacer = loyal.acceptsLaunchFrom(fake) && !loyal.acceptsLaunchFrom(other);
        ItemStack plainStack = new ItemStack(ModItems.cap(CapMaterial.COPPER));
        BottleCapEntity unbound = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        unbound.setStack(loyalStack.copy());
        boolean unboundOk = unbound.acceptsLaunchFrom(other);
        BottleCapEntity noLoyalty = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        noLoyalty.setStack(plainStack);
        noLoyalty.setPlacer(fake.getUUID());
        boolean plainOk = noLoyalty.acceptsLaunchFrom(other);
        BottleCapMod.LOGGER.info("[phystest] loyalty 只认放置者={} 无归属放行={} 无忠诚放行={} -> {}",
                onlyPlacer, unboundOk, plainOk, (onlyPlacer && unboundOk && plainOk) ? "OK" : "FAIL");

        // E2. 附魔：耐久 / 经验修补可附；耐久按概率免伤；各材质耐久本来就不一样
        ItemStack mendingStack = new ItemStack(ModItems.cap(CapMaterial.IRON));
        ItemStack unbreakingStack = new ItemStack(ModItems.cap(CapMaterial.IRON));
        boolean enchOk = Enchantments.MENDING.canEnchant(mendingStack)
                && Enchantments.UNBREAKING.canEnchant(unbreakingStack);
        int plainWear = wearOf(world, fake, 0, 200);
        int toughWear = wearOf(world, fake, 3, 200);
        BottleCapMod.LOGGER.info("[phystest] enchant 可附魔={} 200次裸扣={} 耐久III扣={} -> {}",
                enchOk, plainWear, toughWear,
                (enchOk && plainWear == 200 && toughWear < plainWear) ? "OK" : "FAIL");

        int minDurability = Integer.MAX_VALUE;
        int maxDurability = 0;
        for (CapMaterial material : CapMaterial.values()) {
            minDurability = Math.min(minDurability, material.durability());
            maxDurability = Math.max(maxDurability, material.durability());
        }
        BottleCapMod.LOGGER.info("[phystest] durability-range min={} max={}（各材质不同）",
                minDurability, maxDurability);

        // E3. 永存：可附魔（除鞘翅）、耐久耗尽时钉在 1 点并锁定、修到 1/3 解锁
        boolean everOk = com.oolongmen.bottlecapmod.item.ModEnchantments.everlasting() != null
                && com.oolongmen.bottlecapmod.item.ModEnchantments.everlasting()
                        .canEnchant(new ItemStack(ModItems.cap(CapMaterial.IRON)))
                && !com.oolongmen.bottlecapmod.item.ModEnchantments.everlasting()
                        .canEnchant(new ItemStack(Items.ELYTRA));
        ItemStack ever = new ItemStack(ModItems.cap(CapMaterial.IRON));
        ever.enchant(com.oolongmen.bottlecapmod.item.ModEnchantments.everlasting(), 1);
        ever.setDamageValue(ever.getMaxDamage() - 1);
        boolean wouldBreak = ever.hurt(5, world.random, fake);
        boolean locked = com.oolongmen.bottlecapmod.enchant.Everlasting.isLocked(ever);
        boolean pinned = ever.getDamageValue() == ever.getMaxDamage() - 1;
        boolean noAttrs = ever.getAttributeModifiers(EquipmentSlot.MAINHAND).isEmpty();
        boolean noSpeed = ever.getDestroySpeed(Blocks.STONE.defaultBlockState()) == 1.0F;
        boolean noWeapon = !com.oolongmen.bottlecapmod.enchant.Everlasting.allowsWeaponThrow(ever);
        ever.setDamageValue(ever.getMaxDamage()
                - com.oolongmen.bottlecapmod.enchant.Everlasting.unlockAt(ever.getMaxDamage()));
        boolean unlocked = !com.oolongmen.bottlecapmod.enchant.Everlasting.isLocked(ever);
        BottleCapMod.LOGGER.info(
                "[phystest] everlasting 可附魔={} 未碎={} 锁定={} 钉在1点={} 无属性={} 手速={} 禁武器={} 修复后解锁={} -> {}",
                everOk, !wouldBreak, locked, pinned, noAttrs, noSpeed, noWeapon, unlocked,
                (everOk && !wouldBreak && locked && pinned && noAttrs && noSpeed && noWeapon && unlocked)
                        ? "OK" : "FAIL");

        // F. 下界合金防火 + 金瓶盖进猪灵偏爱标签
        ItemStack netherite = new ItemStack(ModItems.cap(CapMaterial.NETHERITE));
        ItemStack netheriteBox = new ItemStack(ModItems.boxItem(MoonlightBoxTier.NETHERITE));
        ItemStack gold = new ItemStack(ModItems.cap(CapMaterial.GOLD));
        boolean fireSafe = netherite.getItem().isFireResistant() && (netheriteBox.isEmpty() || netheriteBox.getItem().isFireResistant());
        boolean piglinLoved = gold.is(ItemTags.PIGLIN_LOVED);
        BottleCapMod.LOGGER.info("[phystest] netherite-fire={} box-fire={} piglin-loved={} -> {}",
                netherite.getItem().isFireResistant(), netheriteBox.isEmpty() ? "n/a" : netheriteBox.getItem().isFireResistant(),
                piglinLoved, (fireSafe && piglinLoved) ? "OK" : "FAIL");
    }

    /** 连续扣 200 次耐久，返回累计损耗（耐久魔咒会按概率少扣）。 */
    private static int wearOf(ServerLevel world, ServerPlayer fake, int unbreaking, int times) {
        ItemStack stack = new ItemStack(ModItems.cap(CapMaterial.NETHERITE));
        if (unbreaking > 0) {
            stack.enchant(Enchantments.UNBREAKING, unbreaking);
        }
        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        cap.setStack(stack);
        cap.setPos(0.5D, 100.0D, 0.5D);
        cap.setPlacer(fake.getUUID());
        for (int i = 0; i < times && !cap.isRemoved(); i++) {
            cap.damageCap(1);
        }
        int wear = cap.isRemoved() ? times : cap.getStack().getDamageValue();
        cap.discard();
        return wear;
    }

    /** 塑料瓶盖剑弹射打猪：确认"伤害是真的掉在血量上"，不是只算了个数。 */
    private static void pigProbe(ServerLevel world, ServerPlayer fake) {
        clearPlatform(world, Blocks.GRASS_BLOCK);
        Mob pig = EntityType.PIG.create(world);
        if (pig == null) {
            return;
        }
        pig.setPos(0.5D, 100.0D, 4.5D);
        pig.setNoAi(true);
        world.addFreshEntity(pig);
        float max = pig.getMaxHealth();
        float before = pig.getHealth();

        // 主手铁剑：剑伤 6.0 折 1/4 = +1.5
        fake.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        float bonus = BottleCapEntity.swordBonusOf(fake);

        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        cap.setStack(new ItemStack(ModItems.cap(CapMaterial.PLASTIC)));
        cap.setPos(0.5D, 100.0D, 0.5D);
        cap.setPlacer(fake.getUUID());
        cap.setSwordBonus(bonus);
        world.addFreshEntity(cap);
        cap.launchFromClick(fake, 1.0F, true, 0.5F, 0.0F, 1.0F, 0.0F);
        for (int i = 0; i < 60; i++) {
            if (!cap.isInMotion()) {
                break;
            }
            cap.tick();
        }
        float dealt = before - pig.getHealth();
        BottleCapMod.LOGGER.info(
                "[phystest] plastic-pig 猪满血={} 命中前={} 命中后={} 伤害={}（{} 颗心） 剑加成={} -> {}",
                max, before, pig.getHealth(), String.format("%.3f", dealt),
                String.format("%.2f", dealt / 2.0F), String.format("%.2f", bonus),
                (dealt > 1.5F) ? "OK" : "FAIL");
        cap.discard();
        pig.discard();
        fake.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static void damageProbe(ServerLevel world, ServerPlayer fake, String label,
                                    boolean weapon, double targetVz) {
        clearPlatform(world, Blocks.GRASS_BLOCK);
        Zombie zombie = EntityType.ZOMBIE.create(world);
        if (zombie == null) {
            return;
        }
        zombie.setPos(0.5D, 100.0D, 4.5D);
        zombie.setNoAi(true);
        if (targetVz != 0.0D) {
            // 目标朝瓶盖迎面靠近：用来验证伤害按相对速度算
            zombie.setDeltaMovement(0.0D, 0.0D, targetVz);
        }
        world.addFreshEntity(zombie);
        float before = zombie.getHealth();

        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        cap.setStack(new ItemStack(ModItems.cap(CapMaterial.COPPER)));
        cap.setPos(0.5D, 100.0D, 0.5D);
        cap.setPlacer(fake.getUUID());
        world.addFreshEntity(cap);
        cap.launchFromClick(fake, 1.0F, weapon, 0.5F, 0.0F, 1.0F, 0.0F);
        for (int i = 0; i < 60; i++) {
            if (!cap.isInMotion()) {
                break;
            }
            cap.tick();
        }
        float dealt = before - zombie.getHealth();
        BottleCapMod.LOGGER.info("[phystest] {} weapon={} targetVz={} -> damage={} state={}",
                label, weapon, targetVz, String.format("%.2f", dealt),
                cap.isInMotion() ? "MOVING" : "REST");
        cap.discard();
        zombie.discard();
    }

    /** 标靶：瓶盖命中后应该点亮红石，强度随命中位置变化。 */
    private static void targetProbe(ServerLevel world, ServerPlayer fake) {
        clearPlatform(world, Blocks.GRASS_BLOCK);
        BlockPos pos = new BlockPos(0, 100, 6);
        world.setBlockAndUpdate(pos, Blocks.TARGET.defaultBlockState());
        int power = 0;
        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        cap.setStack(new ItemStack(ModItems.cap(CapMaterial.COPPER)));
        cap.setPos(0.5D, 100.05D, 0.5D);
        cap.setPlacer(fake.getUUID());
        world.addFreshEntity(cap);
        cap.launchFromClick(fake, 1.0F, false, 0.5F, 0.0F, 1.0F, 0.0F);
        for (int i = 0; i < 80; i++) {
            cap.tick();
            power = Math.max(power, world.getBlockState(pos).getValue(BlockStateProperties.POWER));
            if (power > 0 || !cap.isInMotion()) {
                break;
            }
        }
        // 标靶的红石由它自己的方块 tick 结算（自检整段跑在同一个服务器 tick 里），
        // 所以除了看 power，还要确认它确实收到了投掷物——表现是挂上了一次方块 tick。
        boolean scheduled = world.getBlockTicks().hasScheduledTick(pos, Blocks.TARGET);
        BottleCapMod.LOGGER.info("[phystest] target-block power={} scheduled={} -> {}",
                power, scheduled, (power > 0 || scheduled) ? "OK" : "FAIL");
        cap.discard();
    }

    private static void clearPlatform(ServerLevel world, Block floor) {
        for (int i = 0; i <= PLATFORM; i++) {
            for (int y = 98; y <= 110; y++) {
                world.setBlockAndUpdate(new BlockPos(0, y, i), Blocks.AIR.defaultBlockState());
            }
            world.setBlockAndUpdate(new BlockPos(0, 99, i), floor.defaultBlockState());
        }
    }

    private static double probe(ServerLevel world, ServerPlayer fake,
                                String label, Block floor, float power, float hitY, boolean buildFloor) {
        // 只跑匹配场景：-Dbottlecap.phystest.filter=top
        String filter = System.getProperty("bottlecap.phystest.filter");
        if (filter != null && !filter.isEmpty() && !label.contains(filter)) {
            return 0.0D;
        }
        // 清空 + 铺地台：起点 z=0.5，朝 +Z 飞
        for (int i = 0; i <= PLATFORM; i++) {
            for (int y = 98; y <= 110; y++) {
                world.setBlockAndUpdate(new BlockPos(0, y, i), Blocks.AIR.defaultBlockState());
            }
            if (buildFloor) {
                BlockState state = floor == null ? Blocks.STONE.defaultBlockState() : floor.defaultBlockState();
                world.setBlockAndUpdate(new BlockPos(0, 99, i), state);
            }
        }

        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        cap.setStack(new ItemStack(ModItems.cap(CapMaterial.PLASTIC)));
        cap.setPos(0.5D, 100.0D, 0.5D);
        cap.setPlacer(fake.getUUID());

        double startX = cap.getX();
        double startZ = cap.getZ();
        double startY = cap.getY();
        // 方向朝 +Z，点击高度决定抬升
        cap.launchFromClick(fake, power, false, hitY, 0.0F, 1.0F, 0.0F);
        double launchDy = cap.getDeltaMovement().y;

        double maxY = startY;
        int settleTick = -1;
        for (int i = 0; i < 400; i++) {
            cap.tick();
            if (Boolean.getBoolean("bottlecap.phystrace")) {
                BottleCapMod.LOGGER.info("[phystest-tick] {} t={} y={} mult={} v={} vy={} flying={}",
                        label, i, String.format("%.3f", cap.getY()),
                        String.format("%.3f", com.oolongmen.bottlecapmod.physics.CapFriction.under(world, cap.getBoundingBox())),
                        String.format("%.3f", cap.getDeltaMovement().horizontalDistance()),
                        String.format("%.3f", cap.getDeltaMovement().y),
                        cap.isInMotion());
            }
            maxY = Math.max(maxY, cap.getY());
            if (!cap.isInMotion()) {
                settleTick = i;
                break;
            }
            if (cap.isRemoved() || cap.getZ() > PLATFORM) {
                break;
            }
        }

        double dx = cap.getX() - startX;
        double dz = cap.getZ() - startZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        BottleCapMod.LOGGER.info(
                "[phystest] {} power={} hitY={} -> distance={} maxRise={} launchDy={} settleTick={} state={}",
                label, power, hitY,
                String.format("%.3f", distance),
                String.format("%.3f", maxY - startY),
                String.format("%.4f", launchDy),
                settleTick,
                cap.isInMotion() ? "MOVING" : "REST");

        cap.discard();
        return distance;
    }
}