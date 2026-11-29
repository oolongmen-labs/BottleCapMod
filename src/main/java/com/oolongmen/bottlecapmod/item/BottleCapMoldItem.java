package com.oolongmen.bottlecapmod.item;

import net.minecraft.world.item.Item;

/**
 * 瓶盖模具：作为合成材料使用时返还自身，所以一个模具可以无限次压瓶盖。
 *
 * 原版 1.20.1 的 Item#getCraftingRemainingItem() 是 final，子类无法直接重写，
 * 因此把"使用后返还"的行为通过 Mixin 注入到 Item 上，
 * 见 {@link com.oolongmen.bottlecapmod.mixin.ItemCraftingRemainderMixin}。
 */
public class BottleCapMoldItem extends Item {
    public BottleCapMoldItem() {
        super(new Item.Properties().stacksTo(1));
    }
}
