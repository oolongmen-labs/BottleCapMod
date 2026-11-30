package com.oolongmen.bottlecapmod.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 瓶盖材质表。所有玩法数值集中在这里，后续做弹射实体时直接读，不再改动 Item 类。
 *
 * durability  耐久（只在武器弹射真正造成伤害时消耗 1 点）
 * damage      基础伤害（半颗心 = 1.0）
 * bounceKeep  撞方块反弹后保留的速度比例
 * maxBounces  允许的反弹次数，超过即落地
 * modId       需要哪个模组才注册；null 表示原版即可
 * tag         Fabric 通用标签；null 表示按固定原料合成
 * massGrams   单枚瓶盖的现实质量（克）：以塑料瓶盖 2 g 为锚点、按等体积换算，
 *             是后续物理参数与产出数量的依据，不参与战斗结算
 * capsPerUnit 一份原料压出几枚瓶盖；0 表示不能压制（下界合金只能锻造）
 * pressInput  压制台接受的原料（"item:id" 或 "#tag:id"）；null 表示不可压制
 */
public enum CapMaterial {
    PLASTIC("plastic", "塑料瓶盖", 32, 0.50f, 0.55f, 1, null, null,
            2.00, 8, "bottlecapmod:plastic"),
    COPPER("copper", "铜瓶盖", 96, 1.20f, 0.58f, 2, null, null,
            19.27, 2, "minecraft:copper_ingot"),
    IRON("iron", "铁瓶盖", 160, 1.50f, 0.55f, 2, null, null,
            16.92, 2, "minecraft:iron_ingot"),
    GOLD("gold", "金瓶盖", 64, 0.80f, 0.66f, 3, null, null,
            41.55, 2, "minecraft:gold_ingot"),
    EMERALD("emerald", "绿宝石瓶盖", 210, 2.00f, 0.60f, 2, null, null,
            5.85, 7, "minecraft:emerald"),
    LAPIS("lapis", "青金石瓶盖", 120, 1.30f, 0.57f, 2, null, null,
            6.02, 7, "minecraft:lapis_lazuli"),
    GLORYNIGHT("glorynight", "辉夜石瓶盖", 240, 2.20f, 0.62f, 3, "steelcloud-core", null,
            6.88, 6, "steelcloud:glorynight_stone"),
    DIAMOND("diamond", "钻石瓶盖", 320, 2.80f, 0.63f, 3, null, null,
            7.57, 5, "minecraft:diamond"),
    OBSIDIAN("obsidian", "黑曜石瓶盖", 200, 1.80f, 0.45f, 1, null, null,
            5.16, 8, "minecraft:obsidian"),
    NETHERITE("netherite", "下界合金瓶盖", 512, 3.60f, 0.50f, 2, null, null,
            26.88, 0, null),
    // ---- 以下为后续追加材质，顺序保持在末尾，避免打乱既有权重表 ----
    AMETHYST("amethyst", "紫水晶瓶盖", 150, 1.60f, 0.62f, 3, null, null,
            5.70, 7, "minecraft:amethyst_shard"),
    CORK("cork", "软木塞", 48, 0.60f, 0.48f, 2, null, null,
            0.52, 6, "#minecraft:planks"),
    BRASS("brass", "黄铜瓶盖", 140, 1.35f, 0.60f, 2, "create", null,
            18.28, 2, "create:brass_ingot"),
    RESIN("resin", "树脂瓶盖", 110, 1.00f, 0.45f, 1, "vanillabackport", null,
            2.47, 6, "minecraft:resin_brick"),
    // ---- 通用标签材质：一个标签一种瓶盖，谁提供标签都能合成 ----
    TIN("tin", "锡瓶盖", 80, 0.90f, 0.58f, 3, null, "c:tin_ingots",
            15.70, 3, "#c:tin_ingots"),
    LEAD("lead", "铅瓶盖", 130, 1.60f, 0.40f, 1, null, "c:lead_ingots",
            24.39, 2, "#c:lead_ingots"),
    SILVER("silver", "银瓶盖", 100, 1.40f, 0.65f, 3, null, "c:silver_ingots",
            22.56, 2, "#c:silver_ingots"),
    NICKEL("nickel", "镍瓶盖", 170, 1.45f, 0.56f, 2, null, "c:nickel_ingots",
            19.14, 2, "#c:nickel_ingots"),
    ZINC("zinc", "锌瓶盖", 90, 0.85f, 0.60f, 3, null, "c:zinc_ingots",
            15.33, 3, "#c:zinc_ingots"),
    BRONZE("bronze", "青铜瓶盖", 150, 1.40f, 0.58f, 2, null, "c:bronze_ingots",
            18.92, 2, "#c:bronze_ingots"),
    STEEL("steel", "钢瓶盖", 280, 2.20f, 0.50f, 2, null, "c:steel_ingots",
            16.88, 2, "#c:steel_ingots"),
    URANIUM("uranium", "铀瓶盖", 240, 3.00f, 0.52f, 1, null, "c:uranium_ingots",
            41.08, 2, "#c:uranium_ingots"),
    ALUMINUM("aluminum", "铝瓶盖", 70, 0.70f, 0.66f, 3, null, "c:aluminum_ingots",
            5.81, 7, "#c:aluminum_ingots");

    private final String key;
    private final String displayName;
    private final int durability;
    private final float damage;
    private final float bounceKeep;
    private final int maxBounces;
    private final String modId;
    /** Fabric 通用标签（如 c:tin_ingots）；null 表示不用标签，直接按固定原料合成。 */
    private final String tag;
    /** 单枚瓶盖的现实质量（克）。 */
    private final double massGrams;
    /** 一份原料能压出几枚瓶盖；0 = 不能压制。 */
    private final int capsPerUnit;
    /** 压制台接受的原料（"item:id" 或 "#tag:id"）；null = 不可压制。 */
    private final String pressInput;

    CapMaterial(String key, String displayName, int durability, float damage, float bounceKeep,
                int maxBounces, String modId, String tag,
                double massGrams, int capsPerUnit, String pressInput) {
        this.key = key;
        this.displayName = displayName;
        this.durability = durability;
        this.damage = damage;
        this.bounceKeep = bounceKeep;
        this.maxBounces = maxBounces;
        this.modId = modId;
        this.tag = tag;
        this.massGrams = massGrams;
        this.capsPerUnit = capsPerUnit;
        this.pressInput = pressInput;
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

    /** 单枚瓶盖的现实质量（克）：现实密度 × 固定体积换算得到。 */
    public double massGrams() {
        return massGrams;
    }

    /** 一份原料能压出几枚瓶盖；0 表示这种材质不能压制。 */
    public int capsPerUnit() {
        return capsPerUnit;
    }

    /** 压制台能否接受这种原料。 */
    public boolean pressable() {
        return capsPerUnit > 0 && pressInput != null;
    }

    /** 这个物品能不能压成该材质的瓶盖。 */
    public boolean accepts(ItemStack stack) {
        if (!pressable() || stack.isEmpty()) {
            return false;
        }
        if (pressInput.startsWith("#")) {
            TagKey<Item> tagKey = TagKey.create(Registries.ITEM,
                    new ResourceLocation(pressInput.substring(1)));
            return stack.is(tagKey);
        }
        Item item = BuiltInRegistries.ITEM.get(new ResourceLocation(pressInput));
        return stack.is(item);
    }

    /** 反查：这个物品能压成哪种瓶盖；不能压返回 null。 */
    public static CapMaterial ofInput(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        for (CapMaterial material : values()) {
            if (material.accepts(stack)) {
                return material;
            }
        }
        return null;
    }
}
