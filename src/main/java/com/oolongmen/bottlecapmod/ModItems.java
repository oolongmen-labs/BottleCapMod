package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.item.BottleCapMoldItem;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * 全部物品注册。瓶盖由 {@link CapMaterial} 循环生成，避免 10 段复制粘贴。
 */
public final class ModItems {
    private static final Map<CapMaterial, BottleCapItem> CAPS = new EnumMap<>(CapMaterial.class);

    public static final Item BOTTLE_CAP_MOLD = register("bottle_cap_mold", new BottleCapMoldItem());

    /** 独立的创造模式物品栏，11 个物品都放在这里，不混进原版栏目。 */
    public static final CreativeModeTab CAPS_TAB = FabricItemGroup.builder()
            .icon(() -> new ItemStack(BOTTLE_CAP_MOLD))
            .title(Component.translatable("itemGroup.bottlecapmod.bottle_caps"))
            .displayItems((parameters, output) -> {
                for (CapMaterial material : CapMaterial.values()) {
                    BottleCapItem cap = CAPS.get(material);
                    if (cap != null) {
                        output.accept(cap);
                    }
                }
                output.accept(BOTTLE_CAP_MOLD);
            })
            .build();

    private ModItems() {
    }

    public static void register() {
        // 模具已由静态字段注册，这里只补瓶盖与物品栏
        for (CapMaterial material : CapMaterial.values()) {
            CAPS.put(material, register(material.itemId(), new BottleCapItem(material)));
        }
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, BottleCapMod.id("bottle_caps"), CAPS_TAB);
    }

    public static BottleCapItem cap(CapMaterial material) {
        BottleCapItem cap = CAPS.get(material);
        if (cap == null) {
            throw new IllegalStateException("Cap material not registered: " + material);
        }
        return cap;
    }

    public static Collection<BottleCapItem> caps() {
        return Collections.unmodifiableCollection(CAPS.values());
    }

    private static <T extends Item> T register(String path, T item) {
        return Registry.register(BuiltInRegistries.ITEM, BottleCapMod.id(path), item);
    }
}
