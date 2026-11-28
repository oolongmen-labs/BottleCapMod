package com.oolongmen.bottlecapmod.item;

import net.minecraft.world.item.Item;

/**
 * 瓶盖物品。耐久由 {@link CapMaterial#durability()} 决定，带耐久的物品自动不可堆叠。
 *
 * 弹射行为（use()）留到实体注册那一步再接入，这里只承载物品数据，
 * 避免出现"能扣耐久但扔不出东西"的半成品行为。
 */
public class BottleCapItem extends Item {
    private final CapMaterial material;

    public BottleCapItem(CapMaterial material) {
        super(new Item.Properties().durability(material.durability()));
        this.material = material;
    }

    public CapMaterial material() {
        return material;
    }
}
