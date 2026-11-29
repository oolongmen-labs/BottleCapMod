package com.oolongmen.bottlecapmod.item;

/**
 * 瓶盖材质表。所有玩法数值集中在这里，后续做弹射实体时直接读，不再改动 Item 类。
 *
 * durability  耐久（只在武器弹射真正造成伤害时消耗 1 点）
 * damage      基础伤害（半颗心 = 1.0）
 * bounceKeep  撞方块反弹后保留的速度比例
 * maxBounces  允许的反弹次数，超过即落地
 * modId       需要哪个模组才注册；null 表示原版即可
 * tag         Fabric 通用标签；null 表示按固定原料合成
 */
public enum CapMaterial {
    PLASTIC("plastic", "塑料瓶盖", 32, 0.50f, 0.55f, 1, null, null),
    COPPER("copper", "铜瓶盖", 96, 1.20f, 0.58f, 2, null, null),
    IRON("iron", "铁瓶盖", 160, 1.50f, 0.55f, 2, null, null),
    GOLD("gold", "金瓶盖", 64, 0.80f, 0.66f, 3, null, null),
    EMERALD("emerald", "绿宝石瓶盖", 210, 2.00f, 0.60f, 2, null, null),
    LAPIS("lapis", "青金石瓶盖", 120, 1.30f, 0.57f, 2, null, null),
    GLORYNIGHT("glorynight", "辉夜石瓶盖", 240, 2.20f, 0.62f, 3, "steelcloud-core", null),
    DIAMOND("diamond", "钻石瓶盖", 320, 2.80f, 0.63f, 3, null, null),
    OBSIDIAN("obsidian", "黑曜石瓶盖", 200, 1.80f, 0.45f, 1, null, null),
    NETHERITE("netherite", "下界合金瓶盖", 512, 3.60f, 0.50f, 2, null, null),
    // ---- 以下为后续追加材质，顺序保持在末尾，避免打乱既有权重表 ----
    AMETHYST("amethyst", "紫水晶瓶盖", 150, 1.60f, 0.62f, 3, null, null),
    CORK("cork", "软木塞", 48, 0.60f, 0.48f, 2, null, null),
    BRASS("brass", "黄铜瓶盖", 140, 1.35f, 0.60f, 2, "create", null),
    RESIN("resin", "树脂瓶盖", 110, 1.00f, 0.45f, 1, "vanillabackport", null),
    // ---- 通用标签材质：一个标签一种瓶盖，谁提供标签都能合成 ----
    TIN("tin", "锡瓶盖", 80, 0.90f, 0.58f, 3, null, "c:tin_ingots"),
    LEAD("lead", "铅瓶盖", 130, 1.60f, 0.40f, 1, null, "c:lead_ingots"),
    SILVER("silver", "银瓶盖", 100, 1.40f, 0.65f, 3, null, "c:silver_ingots"),
    NICKEL("nickel", "镍瓶盖", 170, 1.45f, 0.56f, 2, null, "c:nickel_ingots"),
    ZINC("zinc", "锌瓶盖", 90, 0.85f, 0.60f, 3, null, "c:zinc_ingots"),
    BRONZE("bronze", "青铜瓶盖", 150, 1.40f, 0.58f, 2, null, "c:bronze_ingots"),
    STEEL("steel", "钢瓶盖", 280, 2.20f, 0.50f, 2, null, "c:steel_ingots"),
    URANIUM("uranium", "铀瓶盖", 240, 3.00f, 0.52f, 1, null, "c:uranium_ingots"),
    ALUMINUM("aluminum", "铝瓶盖", 70, 0.70f, 0.66f, 3, null, "c:aluminum_ingots");

    private final String key;
    private final String displayName;
    private final int durability;
    private final float damage;
    private final float bounceKeep;
    private final int maxBounces;
    private final String modId;
    /** Fabric 通用标签（如 c:tin_ingots）；null 表示不用标签，直接按固定原料合成。 */
    private final String tag;

    CapMaterial(String key, String displayName, int durability, float damage, float bounceKeep,
                int maxBounces, String modId, String tag) {
        this.key = key;
        this.displayName = displayName;
        this.durability = durability;
        this.damage = damage;
        this.bounceKeep = bounceKeep;
        this.maxBounces = maxBounces;
        this.modId = modId;
        this.tag = tag;
    }

    /** 物品 ID 前缀，例如 copper -> copper_bottle_cap */
    public String key() {
        return key;
    }

    public String itemId() {
        return key + "_bottle_cap";
    }

    public String translationKey() {
        return "item.bottlecapmod." + itemId();
    }

    public String displayName() {
        return displayName;
    }

    public int durability() {
        return durability;
    }

    public float damage() {
        return damage;
    }

    public float bounceKeep() {
        return bounceKeep;
    }

    public int maxBounces() {
        return maxBounces;
    }

    /** 对应的 Fabric 通用标签；null 表示不按标签走。 */
    public String tag() {
        return tag;
    }

    /** 需要的前置模组 ID；null 表示永远注册。 */
    public String modId() {
        return modId;
    }

    /** 是不是原版就能拿到的材质。 */
    public boolean vanillaAvailable() {
        return modId == null;
    }
}
