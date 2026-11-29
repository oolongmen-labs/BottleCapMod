package com.oolongmen.bottlecapmod.terrain;

import com.oolongmen.bottlecapmod.BottleCapMod;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * 场地地形的种类表。
 *
 * 每种地形就是一个物品（课本 / 练习册 / 笔袋），尺寸在这里写死：
 * width 沿 X（本地 +X），depth 沿 Z（本地 +Z），height 沿 Y，单位是"格"（1.0 = 一整格）。
 * 所有尺寸都必须 ≤ 1，并且同一格内叠起来的总高度也不能超过 1 格。
 *
 * 朝向由玩家的水平朝向决定：type 的"正面"（纹理的上边）指向玩家面朝的方向，
 * 因此东西朝向时物体的 X/Z 尺寸要互换，见 {@link TerrainPart#localBox()}。
 */
public enum TerrainType {
    TEXTBOOK("textbook", "课本", 0.70, 0.10, 0.90, true),
    WORKBOOK("workbook", "练习册", 0.66, 0.08, 0.86, true),
    PENCIL_CASE("pencil_case", "笔袋", 0.80, 0.16, 0.34, true),
    // 月光宝盒：它本身是独立的物品（23 个等级），这里只借用"地形零件"这套壳，
    // 所以不注册 TerrainItem、也不进地形物品栏；贴图与颜色由零件的 data 决定。
    MOONLIGHT_BOX("moonlight_box", "月光宝盒", 0.50, 0.25, 0.50, false);

    private static final Map<String, TerrainType> BY_ID = new HashMap<>();

    static {
        for (TerrainType type : values()) {
            BY_ID.put(type.id, type);
        }
    }

    private final String id;
    private final String displayName;
    private final double width;
    private final double height;
    private final double depth;
    /** 是否有独立的放置物品（月光宝盒为 false，它用 MoonlightBoxItem 自己放置）。 */
    private final boolean hasItem;

    TerrainType(String id, String displayName, double width, double height, double depth,
                boolean hasItem) {
        this.id = id;
        this.displayName = displayName;
        this.width = width;
        this.height = height;
        this.depth = depth;
        this.hasItem = hasItem;
    }

    /** 物品 ID，同时也是 NBT 里记录的种类名。 */
    public String id() {
        return id;
    }

    public String displayName() {
        return displayName;
    }

    public double width() {
        return width;
    }

    public double height() {
        return height;
    }

    public double depth() {
        return depth;
    }

    /** 是否有独立的放置物品。false 的条目只作为零件种类存在。 */
    public boolean hasItem() {
        return hasItem;
    }

    public String translationKey() {
        return "item.bottlecapmod." + id;
    }

    /** 渲染用的方块图集贴图。 */
    public ResourceLocation blockTexture() {
        return BottleCapMod.id("block/terrain_" + id);
    }

    public static TerrainType byId(String id) {
        return BY_ID.get(id);
    }
}
