package com.oolongmen.bottlecapmod.terrain;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/**
 * 场地地形的放置物品（课本 / 练习册 / 笔袋）。
 *
 * 判定逻辑全在 {@link TerrainPlacer} 里，月光宝盒走同一份，保证规则不会分叉。
 */
public class TerrainItem extends Item {

    private final TerrainType type;

    public TerrainItem(TerrainType type) {
        super(new Item.Properties());
        this.type = type;
    }

    public TerrainType type() {
        return type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return TerrainPlacer.place(context, type, null, SoundEvents.WOOD_PLACE);
    }
}
