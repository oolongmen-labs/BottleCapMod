package com.oolongmen.bottlecapmod.item;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 通用标签材质的“产地”解析。
 *
 * <p>一个标签（如 c:tin_ingots）可能被好几个模组同时填充，所以瓶盖的原料归属
 * 不是固定的。真实归属记在每一枚瓶盖的 NBT 里（见 {@link CapSourceTag}），
 * 这里只负责两件事：
 * <ol>
 *   <li>把命名空间翻译成模组显示名（带缓存，每帧渲染都要用）；</li>
 *   <li>给没有 NBT 的老物品 / 创造栏物品提供一个兜底来源。</li>
 * </ol>
 *
 * <p>兜底来源取标签的第一个条目——同一个标签有多家提供时它只能代表其中一家，
 * 这是已知的、只应当出现在“物品没有记录”场合的近似值。
 */
public final class CapTagSource {

    /** 材质 → 兜底来源显示名（只用于无 NBT 的物品与创造栏）。 */
    private static final Map<CapMaterial, String> FALLBACK = new EnumMap<>(CapMaterial.class);
    /** 命名空间 → 模组显示名。 */
    private static final Map<String, String> DISPLAY = new HashMap<>();

    private CapTagSource() {
    }

    /**
     * 材质标签的 TagKey。
     * 材质的 {@code tag} 字段可能带 "#" 前缀（标签定义 / 配方里这么写），
     * 而 {@link ResourceLocation} 不接受 "#"，所以解析时统一剥掉。
     */
    private static TagKey<Item> tagKey(CapMaterial material) {
        String raw = material.tag();
        String id = raw.startsWith("#") ? raw.substring(1) : raw;
        return TagKey.create(BuiltInRegistries.ITEM.key(), new ResourceLocation(id));
    }

    /** 标签是否已经加载完毕（还一条都没有说明还没重载完）。 */
    public static boolean tagsLoaded() {
        return BuiltInRegistries.ITEM.getTagNames().findAny().isPresent();
    }

    /** 命名空间 → 模组显示名；查不到这个模组（或它不是模组）时原样返回命名空间。 */
    public static String displayName(String namespace) {
        if (namespace == null || namespace.isEmpty()) {
            return "";
        }
        String cached = DISPLAY.get(namespace);
        if (cached != null) {
            return cached;
        }
        String name = FabricLoader.getInstance().getModContainer(namespace)
                .map(container -> container.getMetadata().getName())
                .orElse(namespace);
        DISPLAY.put(namespace, name);
        return name;
    }

    /**
     * 这个标签材质“当前默认由谁提供”；只作为无 NBT 物品的兜底，标签为空或尚未加载时返回 null。
     */
    public static String sourceMod(CapMaterial material) {
        if (material.tag() == null) {
            return null;
        }
        String cached = FALLBACK.get(material);
        if (cached != null) {
            return cached;
        }

        Optional<HolderSet.Named<Item>> named = BuiltInRegistries.ITEM.getTag(tagKey(material));
        if (named.isEmpty() || !named.get().iterator().hasNext()) {
            return null;
        }

        Holder<Item> first = named.get().iterator().next();
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(first.value());
        if (id == null) {
            return null;
        }

        String name = displayName(id.getNamespace());
        FALLBACK.put(material, name);
        return name;
    }

    /** 该材质的标签有没有货：和“谁提供”无关，只看标签是否非空。 */
    public static boolean available(CapMaterial material) {
        if (material.tag() == null) {
            return true;
        }
        if (!tagsLoaded()) {
            // 还没重载完，先当作可用，避免刚进游戏时物品被误藏
            return true;
        }
        Optional<HolderSet.Named<Item>> named = BuiltInRegistries.ITEM.getTag(tagKey(material));
        return named.isPresent() && named.get().iterator().hasNext();
    }
}
