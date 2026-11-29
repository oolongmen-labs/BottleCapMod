package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.item.BottleCapMoldItem;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import com.oolongmen.bottlecapmod.item.CapTagSource;
import com.oolongmen.bottlecapmod.terrain.TerrainItem;
import com.oolongmen.bottlecapmod.terrain.TerrainType;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.loader.api.FabricLoader;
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
 * 全部物品注册。瓶盖由 {@link CapMaterial} 循环生成，避免十几段复制粘贴。
 *
 * 带前置模组的材质（黄铜=机械动力、树脂=VanillaBackport、辉夜石=钢云纪元）
 * 只在对应模组加载时才注册；没装就整条跳过，物品、配方、战利品池都不会出现。
 */
public final class ModItems {
    private static final Map<CapMaterial, BottleCapItem> CAPS = new EnumMap<>(CapMaterial.class);
    private static final Map<TerrainType, TerrainItem> TERRAIN = new EnumMap<>(TerrainType.class);

    public static final Item BOTTLE_CAP_MOLD = register("bottle_cap_mold", new BottleCapMoldItem());

    /** 独立的创造模式物品栏，所有物品都放在这里，不混进原版栏目。 */
    public static final CreativeModeTab CAPS_TAB = FabricItemGroup.builder()
            .icon(() -> new ItemStack(BOTTLE_CAP_MOLD))
            .title(Component.translatable("itemGroup.bottlecapmod.bottle_caps"))
            .displayItems((parameters, output) -> {
                for (CapMaterial material : CapMaterial.values()) {
                    BottleCapItem cap = CAPS.get(material);
                    if (cap == null) {
                        continue;
                    }
                    // 标签材质只有在真正有模组提供该标签时才露出来
                    if (!CapTagSource.available(material)) {
                        continue;
                    }
                    output.accept(cap);
                }
                output.accept(BOTTLE_CAP_MOLD);
            })
            .build();

    /** 场地地形单独一个物品栏，和瓶盖分开放。 */
    public static final CreativeModeTab TERRAIN_TAB = FabricItemGroup.builder()
            .icon(() -> new ItemStack(terrainItem(TerrainType.TEXTBOOK)))
            .title(Component.translatable("itemGroup.bottlecapmod.terrain"))
            .displayItems((parameters, output) -> {
                for (TerrainType type : TerrainType.values()) {
                    output.accept(terrainItem(type));
                }
            })
            .build();

    private ModItems() {
    }

    public static void register() {
        // 模具已由静态字段注册，这里只补瓶盖与物品栏
        for (CapMaterial material : CapMaterial.values()) {
            if (!isAvailable(material)) {
                BottleCapMod.LOGGER.info("Skipping {} bottle cap: mod '{}' not loaded",
                        material.key(), material.modId());
                continue;
            }
            CAPS.put(material, register(material.itemId(), new BottleCapItem(material)));
        }
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, BottleCapMod.id("bottle_caps"), CAPS_TAB);

        for (TerrainType type : TerrainType.values()) {
            TERRAIN.put(type, register(type.id(), new TerrainItem(type)));
        }
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, BottleCapMod.id("terrain"), TERRAIN_TAB);
    }

    /** 该材质是否具备注册条件。 */
    public static boolean isAvailable(CapMaterial material) {
        String modId = material.modId();
        return modId == null || FabricLoader.getInstance().isModLoaded(modId);
    }

    /** 取已注册的瓶盖物品；未注册（前置模组缺失）返回 null。 */
    public static BottleCapItem capOrNull(CapMaterial material) {
        return CAPS.get(material);
    }

    public static BottleCapItem cap(CapMaterial material) {
        BottleCapItem cap = CAPS.get(material);
        if (cap == null) {
            throw new IllegalStateException("Cap material not registered: " + material);
        }
        return cap;
    }

    /** 取场地地形的放置物品；一定会注册，所以直接用。 */
    public static TerrainItem terrainItem(TerrainType type) {
        TerrainItem item = TERRAIN.get(type);
        if (item == null) {
            throw new IllegalStateException("Terrain type not registered: " + type);
        }
        return item;
    }

    public static Collection<BottleCapItem> caps() {
        return Collections.unmodifiableCollection(CAPS.values());
    }

    private static <T extends Item> T register(String path, T item) {
        return Registry.register(BuiltInRegistries.ITEM, BottleCapMod.id(path), item);
    }
}
