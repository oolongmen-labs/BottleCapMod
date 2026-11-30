package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.press.BottleCapPressBlockEntity;
import com.oolongmen.bottlecapmod.terrain.TerrainBlockEntity;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;

public final class ModBlockEntities {

    public static final BlockEntityType<TerrainBlockEntity> TERRAIN = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BottleCapMod.id("terrain_block"),
            FabricBlockEntityTypeBuilder.create(TerrainBlockEntity::new, ModBlocks.TERRAIN).build());

    public static final BlockEntityType<BottleCapPressBlockEntity> BOTTLE_CAP_PRESS = Registry.register(
            BuiltInRegistries.BLOCK_ENTITY_TYPE,
            BottleCapMod.id("bottle_cap_press"),
            FabricBlockEntityTypeBuilder.create(BottleCapPressBlockEntity::new, ModBlocks.BOTTLE_CAP_PRESS).build());

    private ModBlockEntities() {
    }

    public static void register() {
        // 静态字段已完成注册
    }
}
