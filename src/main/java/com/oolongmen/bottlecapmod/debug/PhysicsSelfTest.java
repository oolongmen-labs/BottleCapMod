package com.oolongmen.bottlecapmod.debug;

import com.mojang.authlib.GameProfile;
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
import net.minecraft.world.level.block.Blocks;

import java.util.UUID;

/**
 * 服务端自检：复现"极小力度弹射时瓶盖离奇上升"。
 *
 * <p>模拟的是玩家站在地面上、准星斜向下点一下地上瓶盖的情形：
 * 力度接近 0、方向大部分朝下，只走了 1 tick 就松手。
 *
 * <p>开关 {@code -Dbottlecap.phystest=true}，跑完自动关服。
 */
public final class PhysicsSelfTest {

    private PhysicsSelfTest() {
    }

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
        // 一块 7x7 的石台，顶面 y=101，四周清空
        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                world.setBlockAndUpdate(new BlockPos(x, 100, z), Blocks.STONE.defaultBlockState());
                for (int y = 101; y <= 110; y++) {
                    world.setBlockAndUpdate(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }

        ServerPlayer fake = new ServerPlayer(server, world,
                new GameProfile(UUID.nameUUIDFromBytes("bcphysics".getBytes()), "bcphysics"));
        fake.setPos(0.5D, 101.0D, 2.5D);
        fake.setYRot(180.0F);

        // 场景：力度 / 点击高度 / 俯仰角
        probe(world, fake, "tiny-down-45", 0.0F, 0.5F, 45.0F);
        probe(world, fake, "tiny-down-60", 0.0F, 0.5F, 60.0F);
        probe(world, fake, "tiny-horizontal", 0.0F, 0.5F, 2.0F);
        probe(world, fake, "tiny-bottom-hit", 0.0F, 0.05F, 45.0F);
        probe(world, fake, "small-power", 0.08F, 0.5F, 45.0F);
    }

    private static void probe(ServerLevel world, ServerPlayer fake,
                              String label, float power, float hitY, float pitch) {
        fake.setXRot(pitch);

        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, world);
        cap.setStack(new ItemStack(ModItems.cap(CapMaterial.PLASTIC)));
        cap.setPos(0.5D, 101.0D, 0.5D);
        cap.setOwner(fake.getUUID());

        double startY = cap.getY();
        cap.launch(fake, power, false, hitY, 0.0F);
        double launchDy = cap.getDeltaMovement().y;

        double maxY = startY;
        int settleTick = -1;
        int ticks = 240;
        for (int i = 0; i < ticks; i++) {
            cap.tick();
            maxY = Math.max(maxY, cap.getY());
            if (label.equals("tiny-down-45") && i < 40) {
                BottleCapMod.LOGGER.info("[phystest-trace] t={} y={} dy={} dx={} dz={} flying={}",
                        i, String.format("%.4f", cap.getY()), String.format("%.4f", cap.getDeltaMovement().y),
                        String.format("%.4f", cap.getDeltaMovement().x), String.format("%.4f", cap.getDeltaMovement().z),
                        cap.isFlying());
            }
            if (!cap.isFlying() && settleTick < 0) {
                settleTick = i;
                break;
            }
            if (cap.isRemoved()) {
                break;
            }
        }

        boolean floating = !cap.isFlying() && cap.getY() > startY + 0.1D;
        BottleCapMod.LOGGER.info(
                "[phystest] {} power={} hitY={} pitch={} -> launchDy={} maxRise={} finalY={} state={} settleTick={} removed={} floating={}",
                label, power, hitY, pitch,
                String.format("%.4f", launchDy),
                String.format("%.3f", maxY - startY),
                String.format("%.3f", cap.getY() - startY),
                cap.isFlying() ? "FLYING" : "PLACED",
                settleTick, cap.isRemoved(), floating);

        cap.discard();
    }
}