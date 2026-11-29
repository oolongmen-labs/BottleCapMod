package com.oolongmen.bottlecapmod.item;

import com.oolongmen.bottlecapmod.ModItems;

import java.util.HashMap;
import java.util.Map;

/**
 * 月光宝盒的等级链。
 *
 * 顺序 = 瓶盖强度顺序（耐久为主，同值按枚举顺序），所以"盒子等级"和"能装的瓶盖强度档"
 * 是同一把尺子。枚举的 ordinal 就是等级序号，不要在中间插值、不要调序，
 * 调整顺序只影响"高两个等级"的可存范围，不会破坏别处数据。
 *
 * 辉夜石位置按需求排在青金石之后、钻石之前。
 *
 * 存限制：等级 i 的盒子只能装等级 ≤ i + 2 的瓶盖，低等级永远能装。
 */
public enum MoonlightBoxTier {
    // 0
    PLASTIC(CapMaterial.PLASTIC),      // 32
    // 1
    CORK(CapMaterial.CORK),            // 48
    // 2
    GOLD(CapMaterial.GOLD),            // 64
    // 3
    ALUMINUM(CapMaterial.ALUMINUM),    // 70
    // 4
    TIN(CapMaterial.TIN),              // 80
    // 5
    ZINC(CapMaterial.ZINC),            // 90
    // 6
    COPPER(CapMaterial.COPPER),        // 96
    // 7
    SILVER(CapMaterial.SILVER),        // 100
    // 8
    RESIN(CapMaterial.RESIN),          // 110
    // 9
    LAPIS(CapMaterial.LAPIS),          // 120
    // 10
    LEAD(CapMaterial.LEAD),            // 130
    // 11
    BRASS(CapMaterial.BRASS),          // 140
    // 12
    AMETHYST(CapMaterial.AMETHYST),    // 150
    // 13
    BRONZE(CapMaterial.BRONZE),        // 150
    // 14
    IRON(CapMaterial.IRON),            // 160
    // 15
    NICKEL(CapMaterial.NICKEL),        // 170
    // 16
    OBSIDIAN(CapMaterial.OBSIDIAN),    // 200
    // 17
    EMERALD(CapMaterial.EMERALD),      // 210
    // 18
    GLORYNIGHT(CapMaterial.GLORYNIGHT),// 240
    // 19
    URANIUM(CapMaterial.URANIUM),      // 240
    // 20
    STEEL(CapMaterial.STEEL),          // 280
    // 21
    DIAMOND(CapMaterial.DIAMOND),      // 320
    // 22
    NETHERITE(CapMaterial.NETHERITE);  // 512

    /** 盒子的等级跨度：默认 2，实际取值见 config/bottlecapmod.json 的 store_head_room。 */
    public static int storeHeadRoom() {
        return com.oolongmen.bottlecapmod.BottleCapConfig.boxStoreHeadRoom();
    }

    private static final Map<CapMaterial, Integer> BY_MATERIAL = new HashMap<>();

    static {
        for (MoonlightBoxTier tier : values()) {
            BY_MATERIAL.put(tier.material, tier.ordinal());
        }
    }

    private final CapMaterial material;

    MoonlightBoxTier(CapMaterial material) {
        this.material = material;
    }

    /** 等级序号，从 0 开始。 */
    public int index() {
        return ordinal();
    }

    public CapMaterial material() {
        return material;
    }

    public String boxId() {
        return "moonlight_box_" + material.key();
    }

    public String translationKey() {
        return "item.bottlecapmod." + boxId();
    }

    /** 该等级是否已实际注册：瓶盖存在，且标签材质确实有模组提供。 */
    public boolean available() {
        return ModItems.capOrNull(material) != null && CapTagSource.available(material);
    }

    /** 这个盒子能不能装该材质的瓶盖。 */
    public boolean canStore(CapMaterial cap) {
        int capIndex = indexOf(cap);
        return capIndex >= 0 && capIndex <= index() + storeHeadRoom();
    }

    /** 可存范围内的最高等级（用于 tooltip）。 */
    public CapMaterial topStorable() {
        int cap = Math.min(index() + storeHeadRoom(), values().length - 1);
        return values()[cap].material;
    }

    public static int indexOf(CapMaterial material) {
        Integer index = BY_MATERIAL.get(material);
        return index == null ? -1 : index;
    }

    public static MoonlightBoxTier of(CapMaterial material) {
        Integer index = BY_MATERIAL.get(material);
        return index == null ? null : values()[index];
    }

    /**
     * 战利品里"高一级"用：返回比该材质高一级且已注册的等级；
     * 已经到顶（或下一级模组没装）就退回自身。
     */
    public static MoonlightBoxTier nextAvailable(CapMaterial material) {
        int start = indexOf(material);
        if (start < 0) {
            return null;
        }
        for (int i = start + 1; i < values().length; i++) {
            MoonlightBoxTier candidate = values()[i];
            if (candidate.available()) {
                return candidate;
            }
        }
        MoonlightBoxTier self = values()[start];
        return self.available() ? self : null;
    }
}
