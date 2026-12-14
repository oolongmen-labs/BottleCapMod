package com.oolongmen.bottlecapmod.debug;

import com.mojang.authlib.GameProfile;
import com.oolongmen.bottlecapmod.BottleCapConfig;
import com.oolongmen.bottlecapmod.BottleCapMod;
import com.oolongmen.bottlecapmod.ModEntities;
import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
        probe(world, fake, "grass-full-middle", Blocks.GRASS_BLOCK, 1.0F, 0.5F, true);
        probe(world, fake, "grass-full-bottom", Blocks.GRASS_BLOCK, 1.0F, 0.0F, true);
        probe(world, fake, "grass-zero-middle", Blocks.GRASS_BLOCK, 0.0F, 0.5F, true);
        probe(world, fake, "ice-full-middle", Blocks.ICE, 1.0F, 0.5F, true);
        probe(world, fake, "slime-full-middle", Blocks.SLIME_BLOCK, 1.0F, 0.5F, true);
        probe(world, fake, "air-full-middle", null, 1.0F, 0.5F, false);
    }

    private static void probe(ServerLevel world, ServerPlayer fake,
                              String label, Block floor, float power, float hitY, boolean buildFloor) {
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
        cap.setOwner(fake.getUUID());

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
                        cap.isFlying());
            }
            maxY = Math.max(maxY, cap.getY());
            if (!cap.isFlying()) {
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
                cap.isFlying() ? "FLYING" : "PLACED");

        cap.discard();
    }
}