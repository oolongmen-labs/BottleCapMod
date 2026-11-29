package com.oolongmen.bottlecapmod.item;

/**
 * 瓶盖材质表。所有玩法数值集中在这里，后续做弹射实体时直接读，不再改动 Item 类。
 *
 * durability  耐久（只在武器弹射真正造成伤害时消耗 1 点）
 * damage      基础伤害（半颗心 = 1.0）
 * bounceKeep  撞方块反弹后保留的速度比例
 * maxBounces  允许的反弹次数，超过即落地
 * modId       需要哪个模组才注册；null 表示原版即可
 */
public enum CapMaterial {
    PLASTIC("plastic", "塑料瓶盖", 32, 0.50f, 0.55f, 1, null),
    COPPER("copper", "铜瓶盖", 96, 1.20f, 0.58f, 2, null),
    IRON("iron", "铁瓶盖", 160, 1.50f, 0.55f, 2, null),
    GOLD("gold", "金瓶盖", 64, 0.80f, 0.66f, 3, null),
    EMERALD("emerald", "绿宝石瓶盖", 210, 2.00f, 0.60f, 2, null),
    LAPIS("lapis", "青金石瓶盖", 120, 1.30f, 0.57f, 2, null),
    GLORYNIGHT("glorynight", "辉夜石瓶盖", 240, 2.20f, 0.62f, 3, "steelcloud-core"),
    DIAMOND("diamond", "钻石瓶盖", 320, 2.80f, 0.63f, 3, null),
    OBSIDIAN("obsidian", "黑曜石瓶盖", 200, 1.80f, 0.45f, 1, null),
    NETHERITE("netherite", "下界合金瓶盖", 512, 3.60f, 0.50f, 2, null),
    // ---- 以下为后续追加材质，顺序保持在末尾，避免打乱既有权重表 ----
    AMETHYST("amethyst", "紫水晶瓶盖", 150, 1.60f, 0.62f, 3, null),
    CORK("cork", "软木塞", 48, 0.60f, 0.48f, 2, null),
    BRASS("brass", "黄铜瓶盖", 140, 1.35f, 0.60f, 2, "create"),
    RESIN("resin", "树脂瓶盖", 110, 1.00f, 0.45f, 1, "vanillabackport");

    private final String key;
    private final String displayName;
    private final int durability;
    private final float damage;
    private final float bounceKeep;
    private final int maxBounces;
    private final String modId;

    CapMaterial(String key, String displayName, int durability, float damage, float bounceKeep,
                int maxBounces, String modId) {
        this.key = key;
        this.displayName = displayName;
        this.durability = durability;
        this.damage = damage;
        this.bounceKeep = bounceKeep;
        this.maxBounces = maxBounces;
        this.modId = modId;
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

    /** 需要的前置模组 ID；null 表示永远注册。 */
    public String modId() {
        return modId;
    }

    /** 是不是原版就能拿到的材质。 */
    public boolean vanillaAvailable() {
        return modId == null;
    }
}
