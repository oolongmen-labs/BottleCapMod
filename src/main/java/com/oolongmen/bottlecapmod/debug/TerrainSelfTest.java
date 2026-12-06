package com.oolongmen.bottlecapmod.debug;

import com.mojang.authlib.GameProfile;
import com.oolongmen.bottlecapmod.BottleCapMod;
import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.item.MoonlightBoxTier;
import com.oolongmen.bottlecapmod.terrain.TerrainBlockEntity;
import com.oolongmen.bottlecapmod.terrain.TerrainPlacer;
import com.oolongmen.bottlecapmod.terrain.TerrainType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 服务端自检：不经客户端，用假玩家直接触发 {@link TerrainPlacer#place}，
 * 验证"放置地形"这条链路的判定与落块结果。
 *
 * <p>只在开发期用来复现问题，正式发布前应移除（或加配置开关）。
 */
public final class TerrainSelfTest {

    private TerrainSelfTest() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            // 开关沿用文档里的 -Dbottlecap.terraintest=true；旧名 bottlecap.selftest 也认，避免老脚本失效
            if (!Boolean.getBoolean("bottlecap.terraintest") && !Boolean.getBoolean("bottlecap.selftest")) {
                return;
            }
            try {
                run(server);
            } catch (Throwable t) {
                BottleCapMod.LOGGER.warn("[terraintest] 地形自检异常", t);
            }
            SelfTestExit.schedule(server);
        });
    }

    private static void run(MinecraftServer server) {
        ServerLevel world = server.overworld();
        BlockPos base = new BlockPos(0, 100, 0);
        world.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());

        ServerPlayer fake = new ServerPlayer(server, world,
                new GameProfile(UUID.nameUUIDFromBytes("bcdebug".getBytes()), "bcdebug"));
        fake.setPos(0.5D, 101.0D, 2.5D);

        probe(world, fake, base, TerrainType.TEXTBOOK, "textbook");
        probe(world, fake, base.offset(2, 0, 0), TerrainType.MOONLIGHT_BOX, "moonlight_box");
        probeCapacity();
    }

    /** 容量链路自检：默认值、旧存档归一化、扩容与封顶。 */
    private static void probeCapacity() {
        int def = com.oolongmen.bottlecapmod.BottleCapConfig.boxDefaultCapacity();
        int step = com.oolongmen.bottlecapmod.BottleCapConfig.boxCapacityStep();
        int max = com.oolongmen.bottlecapmod.BottleCapConfig.boxMaxCapacity();
        BottleCapMod.LOGGER.info("[terraintest] capacity config: default={} step={} max={}", def, step, max);

        for (int raw : new int[]{0, 8, 16, 54, 63, 64}) {
            ItemStack stack = new ItemStack(ModItems.boxItem(MoonlightBoxTier.PLASTIC));
            if (raw > 0) {
                stack.getOrCreateTag().putInt(
                        com.oolongmen.bottlecapmod.item.MoonlightBoxItem.TAG_CAPACITY, raw);
            }
            BottleCapMod.LOGGER.info("[terraintest] capacity raw={} -> shown={} upgradeable={}",
                    raw, com.oolongmen.bottlecapmod.item.MoonlightBoxItem.capacity(stack),
                    com.oolongmen.bottlecapmod.item.MoonlightBoxItem.capacity(stack) < max);
        }
    }

    private static void probe(ServerLevel world, ServerPlayer fake, BlockPos base,
                              TerrainType type, String label) {
        world.setBlockAndUpdate(base, Blocks.STONE.defaultBlockState());
        world.setBlockAndUpdate(base.above(), Blocks.AIR.defaultBlockState());

        ItemStack stack = type == TerrainType.MOONLIGHT_BOX
                ? new ItemStack(ModItems.boxItem(MoonlightBoxTier.PLASTIC))
                : new ItemStack(ModItems.terrainItem(type));
        fake.setItemInHand(InteractionHand.MAIN_HAND, stack);

        Vec3 hit = new Vec3(base.getX() + 0.5D, base.getY() + 1.0D, base.getZ() + 0.5D);
        BlockHitResult hitResult = new BlockHitResult(hit, Direction.UP, base, false);
        UseOnContext context = new UseOnContext(fake, InteractionHand.MAIN_HAND, hitResult);

        CompoundTag data = type == TerrainType.MOONLIGHT_BOX ? stack.save(new CompoundTag()) : null;
        InteractionResult result;
        try {
            result = TerrainPlacer.place(context, type, data, SoundEvents.BUNDLE_INSERT);
        } catch (Throwable t) {
            BottleCapMod.LOGGER.warn("[terraintest] {} 抛异常", label, t);
            return;
        }

        BlockPos cell = base.above();
        String parts = world.getBlockEntity(cell) instanceof TerrainBlockEntity be
                ? be.parts().toString() : "no-block-entity";
        BottleCapMod.LOGGER.info("[terraintest] {} -> result={} state={} dropped={} parts={}",
                label, result, world.getBlockState(cell),
                stack.getCount(), parts);
    }
}
