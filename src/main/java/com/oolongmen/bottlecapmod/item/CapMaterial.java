package com.oolongmen.bottlecapmod.item;

/**
 * 瓶盖材质表。所有玩法数值集中在这里，后续做弹射实体时直接读，不再改动 Item 类。
 *
 * durability  耐久（每次弹射消耗 1 点）
 * damage      基础伤害（半颗心 = 1.0）
 * bounceKeep  撞方块反弹后保留的速度比例
 * maxBounces  允许的反弹次数，超过即落地
 */
public enum CapMaterial {
    PLASTIC("plastic", "塑料瓶盖", 32, 0.50f, 0.55f, 1),
    COPPER("copper", "铜瓶盖", 96, 1.20f, 0.58f, 2),
    IRON("iron", "铁瓶盖", 160, 1.50f, 0.55f, 2),
    GOLD("gold", "金瓶盖", 64, 0.80f, 0.66f, 3),
    EMERALD("emerald", "绿宝石瓶盖", 210, 2.00f, 0.60f, 2),
    LAPIS("lapis", "青金石瓶盖", 120, 1.30f, 0.57f, 2),
    GLORYNIGHT("glorynight", "辉夜石瓶盖", 240, 2.20f, 0.62f, 3),
    DIAMOND("diamond", "钻石瓶盖", 320, 2.80f, 0.63f, 3),
    OBSIDIAN("obsidian", "黑曜石瓶盖", 200, 1.80f, 0.45f, 1),
    NETHERITE("netherite", "下界合金瓶盖", 512, 3.60f, 0.50f, 2);

    private final String key;
    private final String displayName;
    private final int durability;
    private final float damage;
    private final float bounceKeep;
    private final int maxBounces;

    CapMaterial(String key, String displayName, int durability, float damage, float bounceKeep, int maxBounces) {
        this.key = key;
        this.displayName = displayName;
        this.durability = durability;
        this.damage = damage;
        this.bounceKeep = bounceKeep;
        this.maxBounces = maxBounces;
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
}
