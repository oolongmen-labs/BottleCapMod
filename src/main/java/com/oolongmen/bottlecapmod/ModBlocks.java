package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.press.BottleCapPressBlock;
import com.oolongmen.bottlecapmod.terrain.TerrainBlock;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

/**
 * 方块注册。场地地形只有一个方块类型，所有差异都在 BlockEntity 的零件数据里。
 */
public final class ModBlocks {

    public static final Block TERRAIN = Registry.register(
            BuiltInRegistries.BLOCK, BottleCapMod.id("terrain_block"), new TerrainBlock(TerrainBlock.properties()));

    /** 瓶盖制作台：唯一的瓶盖生产途径，配方见 data/bottlecapmod/recipes/bottle_cap_press.json。 */
    public static final Block BOTTLE_CAP_PRESS = Registry.register(
            BuiltInRegistries.BLOCK, BottleCapMod.id("bottle_cap_press"),
            new BottleCapPressBlock(BottleCapPressBlock.properties()));

    private ModBlocks() {
    }

    public static void register() {
        // 静态字段已完成注册，这里只是提供一个明确的初始化入口
    }
}
