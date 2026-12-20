package com.oolongmen.bottlecapmod.physics;

import com.oolongmen.bottlecapmod.BottleCapConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;

/**
 * 瓶盖底面接触的方块 → 动量衰减倍率。
 *
 * <p>倍率是"摩擦强度"的倍数：1.0 = 正常方块（草方块、石头……），
 * 0.1 = 空气（几乎不减速，所以同样力度飞 10 倍远），2.0 = 粘液块（很快停住）。
 *
 * <p>取值顺序：模组 API 注册的覆盖 → 配置文件 {@code friction.blocks} → 配置的默认值。
 * 空中的判定是"碰撞箱底面没有接触到任何非空气方块"，此时用 {@code friction.air}。
 *
 * <p>注意取的是底面覆盖到的所有方块里**最粘**的那一个：瓶盖骑在草方块和冰的交界上时，
 * 按草方块算，避免出现"只要压到一格冰就整段滑走"的取巧。
 */
public final class CapFriction {

    /** 模组 API 注册的覆盖值，按 {@code namespace:path} 索引。 */
    private static final Map<String, Double> OVERRIDES = new HashMap<>();

    private CapFriction() {
    }

    /** 供 {@link com.oolongmen.bottlecapmod.api.BottleCapApi} 使用：给某个方块设定摩擦倍率。 */
    public static void setOverride(ResourceLocation blockId, double multiplier) {
        OVERRIDES.put(blockId.toString(), clamp(multiplier));
    }

    /** 清掉所有 API 覆盖，回到纯配置表（调试/自检用）。 */
    public static void clearOverrides() {
        OVERRIDES.clear();
    }

    /** 单个方块的摩擦倍率：API 覆盖 → 配置表 → 默认 1.0。 */
    public static double multiplierOf(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String key = id.toString();
        Double override = OVERRIDES.get(key);
        if (override != null) {
            return override;
        }
        Double configured = BottleCapConfig.frictionBlocks().get(key);
        if (configured != null) {
            return configured;
        }
        return BottleCapConfig.frictionDefault();
    }

    /**
     * 与碰撞箱底面接触的方块里最粘的那个倍率；什么都没接触（悬空）时按空气算。
     *
     * <p>采样点取自碰撞箱正下方一条极薄的平面（{@code minY - 1e-3}），
     * 而不是"坐标减一格"，这样瓶盖贴在台阶侧面、或者刚好压在方块顶面时都能正确取值。
     */
    public static double under(Level level, AABB box) {
        double best = Double.NEGATIVE_INFINITY;
        // 往下探 1 厘米：碰撞箱底面本身可能正好压在方块顶面上（浮点误差会把 floor 抬一格），
        // 悬空超过 1 厘米就按空气算。
        double sampleY = box.minY - 0.01D;
        int blockY = Mth.floor(sampleY);
        int minX = Mth.floor(box.minX + 1.0E-4D);
        int maxX = Mth.floor(box.maxX - 1.0E-4D);
        int minZ = Mth.floor(box.minZ + 1.0E-4D);
        int maxZ = Mth.floor(box.maxZ - 1.0E-4D);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                BlockState state = level.getBlockState(new BlockPos(x, blockY, z));
                if (state.isAir()) {
                    continue;
                }
                best = Math.max(best, multiplierOf(state));
            }
        }
        return best == Double.NEGATIVE_INFINITY ? BottleCapConfig.frictionAir() : best;
    }

    /**
     * 碰撞箱底面是否贴着方块（判定口径与 {@link #under} 一致：底面下方 1 厘米内有没有非空气方块）。
     *
     * <p>用来决定这一 tick 还要不要施加重力：贴地滑行时如果每 tick 都下沉 2 厘米，
     * 瓶盖会穿进地面方块、撞上下一格的侧面而当场停住（点上半部分不给抬升时就是这样）。
     */
    public static boolean touchingFloor(Level level, AABB box) {
        double sampleY = box.minY - 0.01D;
        int blockY = Mth.floor(sampleY);
        int minX = Mth.floor(box.minX + 1.0E-4D);
        int maxX = Mth.floor(box.maxX - 1.0E-4D);
        int minZ = Mth.floor(box.minZ + 1.0E-4D);
        int maxZ = Mth.floor(box.maxZ - 1.0E-4D);
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!level.getBlockState(new BlockPos(x, blockY, z)).isAir()) {
                    return true;
                }
            }
        }
        return false;
    }

    private static double clamp(double value) {
        return Math.max(0.01D, Math.min(10.0D, value));
    }
}