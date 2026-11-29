package com.oolongmen.bottlecapmod.item;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * 通用标签材质的“产地”解析。
 *
 * 一个标签（如 c:tin_ingots）可能被好几个模组同时填充，所以瓶盖的原料归属
 * 不是固定的，只能运行时才知道。做法是：读这个标签的第一个条目，
 * 拿它的注册名命名空间（thermal:tin_ingot -> thermal）当模组 ID，
 * 再向 FabricLoader 要这个模组显示名，最后拼到物品名后面。
 *
 * 标签在资源重载后才可用，所以解析结果做缓存，标签还没加载就先返回 null。
 */
public final class CapTagSource {

    private static final Map<CapMaterial, String> CACHE = new EnumMap<>(CapMaterial.class);

    private CapTagSource() {
    }

    /** 标签是否已经加载完毕（还一条都没有说明还没重载完）。 */
    public static boolean tagsLoaded() {
        return BuiltInRegistries.ITEM.getTagNames().findAny().isPresent();
    }

    /**
     * 这个标签材质现在实际由哪个模组提供；标签为空或尚未加载时返回 null。
     */
    public static String sourceMod(CapMaterial material) {
        if (material.tag() == null) {
            return null;
        }
        String cached = CACHE.get(material);
        if (cached != null) {
            return cached;
        }

        TagKey<Item> key = TagKey.create(BuiltInRegistries.ITEM.key(),
                new ResourceLocation(material.tag()));
        Optional<HolderSet.Named<Item>> named = BuiltInRegistries.ITEM.getTag(key);
        if (named.isEmpty() || !named.get().iterator().hasNext()) {
            return null;
        }

        Holder<Item> first = named.get().iterator().next();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(first.value());
        if (id == null) {
            return null;
        }

        String namespace = id.getNamespace();
        String modName = FabricLoader.getInstance().getModContainer(namespace)
                .map(container -> container.getMetadata().getName())
                .orElse(namespace);
        CACHE.put(material, modName);
        return modName;
    }

    /** 该材质在创造栏里是否算“可用”：无标签永远可用，有标签则要求标签非空。 */
    public static boolean available(CapMaterial material) {
        if (material.tag() == null) {
            return true;
        }
        if (!tagsLoaded()) {
            // 还没重载完，先当作可用，避免刚进游戏时物品被误藏
            return true;
        }
        return sourceMod(material) != null;
    }
}
