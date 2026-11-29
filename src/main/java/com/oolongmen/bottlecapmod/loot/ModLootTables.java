package com.oolongmen.bottlecapmod.loot;

import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import com.oolongmen.bottlecapmod.item.CapTagSource;
import com.oolongmen.bottlecapmod.BottleCapConfig;
import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import com.oolongmen.bottlecapmod.item.MoonlightBoxTier;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.fabricmc.fabric.api.loot.v2.LootTableSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetNbtFunction;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * 箱子战利品注入。
 *
 * 不覆盖原版 loot table（数据包只能整表替换，一改就和原版错位），
 * 而是在运行时通过 Fabric 的 LootTableEvents.MODIFY 追加一个独立池子，
 * 原版内容完全不受影响。
 *
 * 概率模型：一个池子 rolls=1，里面是"各类瓶盖条目 + 一个空条目"，
 * 权重比就是概率。空条目权重越高，出东西越少。
 *
 * 没装前置模组的材质（黄铜/树脂/辉夜石）不会进池子，
 * 否则 LootItem 会指向一个不存在的物品，直接崩在加载期。
 */
public final class ModLootTables {

    /** 瓶子模具：村庄所有职业房屋（不含 5 种住宅）。 */
    private static final Set<ResourceLocation> VILLAGE_PROFESSION = Set.of(
            vanilla("chests/village/village_armorer"),
            vanilla("chests/village/village_butcher"),
            vanilla("chests/village/village_cartographer"),
            vanilla("chests/village/village_fisherman"),
            vanilla("chests/village/village_fletcher"),
            vanilla("chests/village/village_mason"),
            vanilla("chests/village/village_shepherd"),
            vanilla("chests/village/village_tannery"),
            vanilla("chests/village/village_temple"),
            vanilla("chests/village/village_toolsmith"),
            vanilla("chests/village/village_weaponsmith")
    );

    /** 5 种住宅箱：只出瓶盖，不出模具。 */
    private static final Set<ResourceLocation> VILLAGE_HOUSE = Set.of(
            vanilla("chests/village/village_plains_house"),
            vanilla("chests/village/village_desert_house"),
            vanilla("chests/village/village_savanna_house"),
            vanilla("chests/village/village_snowy_house"),
            vanilla("chests/village/village_taiga_house")
    );

    /** 中档：掠夺者前哨站、林地府邸。 */
    private static final Set<ResourceLocation> MID_TIER = Set.of(
            vanilla("chests/pillager_outpost"),
            vanilla("chests/woodland_mansion")
    );

    /** 高档：末地城 + 猪灵堡垒 4 张表（1.20.1 堡垒是 4 张，不是 1 张）。 */
    private static final Set<ResourceLocation> HIGH_TIER = Set.of(
            vanilla("chests/end_city_treasure"),
            vanilla("chests/bastion_treasure"),
            vanilla("chests/bastion_other"),
            vanilla("chests/bastion_bridge"),
            vanilla("chests/bastion_hoglin_stable")
    );

    /** 村庄 / 前哨 / 府邸：平民箱子，塑料和铜占大头。 */
    private static final Map<CapMaterial, Integer> COMMON_WEIGHTS = new EnumMap<>(CapMaterial.class);
    /** 末地城 / 猪灵堡垒：高档箱子，钻石和绿宝石明显抬高。 */
    private static final Map<CapMaterial, Integer> HIGH_WEIGHTS = new EnumMap<>(CapMaterial.class);

    static {
        // 下界合金不在任何表里：只能靠锻造台升级，不给箱子
        COMMON_WEIGHTS.put(CapMaterial.PLASTIC, 40);
        COMMON_WEIGHTS.put(CapMaterial.COPPER, 22);
        COMMON_WEIGHTS.put(CapMaterial.IRON, 15);
        COMMON_WEIGHTS.put(CapMaterial.GOLD, 8);
        COMMON_WEIGHTS.put(CapMaterial.EMERALD, 5);
        COMMON_WEIGHTS.put(CapMaterial.LAPIS, 6);
        COMMON_WEIGHTS.put(CapMaterial.GLORYNIGHT, 3);
        COMMON_WEIGHTS.put(CapMaterial.DIAMOND, 1);
        COMMON_WEIGHTS.put(CapMaterial.OBSIDIAN, 3);
        COMMON_WEIGHTS.put(CapMaterial.AMETHYST, 6);
        COMMON_WEIGHTS.put(CapMaterial.CORK, 12);
        COMMON_WEIGHTS.put(CapMaterial.BRASS, 5);
        COMMON_WEIGHTS.put(CapMaterial.RESIN, 4);
        COMMON_WEIGHTS.put(CapMaterial.TIN, 6);
        COMMON_WEIGHTS.put(CapMaterial.LEAD, 3);
        COMMON_WEIGHTS.put(CapMaterial.SILVER, 4);
        COMMON_WEIGHTS.put(CapMaterial.NICKEL, 3);
        COMMON_WEIGHTS.put(CapMaterial.ZINC, 5);
        COMMON_WEIGHTS.put(CapMaterial.BRONZE, 3);
        COMMON_WEIGHTS.put(CapMaterial.STEEL, 1);
        COMMON_WEIGHTS.put(CapMaterial.URANIUM, 0);
        COMMON_WEIGHTS.put(CapMaterial.ALUMINUM, 6);

        HIGH_WEIGHTS.put(CapMaterial.PLASTIC, 2);
        HIGH_WEIGHTS.put(CapMaterial.COPPER, 4);
        HIGH_WEIGHTS.put(CapMaterial.IRON, 12);
        HIGH_WEIGHTS.put(CapMaterial.GOLD, 10);
        HIGH_WEIGHTS.put(CapMaterial.EMERALD, 16);
        HIGH_WEIGHTS.put(CapMaterial.LAPIS, 12);
        HIGH_WEIGHTS.put(CapMaterial.GLORYNIGHT, 6);
        HIGH_WEIGHTS.put(CapMaterial.DIAMOND, 8);
        HIGH_WEIGHTS.put(CapMaterial.OBSIDIAN, 12);
        HIGH_WEIGHTS.put(CapMaterial.AMETHYST, 10);
        HIGH_WEIGHTS.put(CapMaterial.CORK, 4);
        HIGH_WEIGHTS.put(CapMaterial.BRASS, 8);
        HIGH_WEIGHTS.put(CapMaterial.RESIN, 6);
        HIGH_WEIGHTS.put(CapMaterial.TIN, 4);
        HIGH_WEIGHTS.put(CapMaterial.LEAD, 5);
        HIGH_WEIGHTS.put(CapMaterial.SILVER, 8);
        HIGH_WEIGHTS.put(CapMaterial.NICKEL, 6);
        HIGH_WEIGHTS.put(CapMaterial.ZINC, 4);
        HIGH_WEIGHTS.put(CapMaterial.BRONZE, 6);
        HIGH_WEIGHTS.put(CapMaterial.STEEL, 6);
        HIGH_WEIGHTS.put(CapMaterial.URANIUM, 3);
        HIGH_WEIGHTS.put(CapMaterial.ALUMINUM, 4);
    }

    private static final int COMMON_EMPTY = 100;
    private static final int HIGH_EMPTY = 60;

    private ModLootTables() {
    }

    public static void register() {
        LootTableEvents.MODIFY.register((resourceManager, lootManager, id, table, source) -> {
            if (source != LootTableSource.VANILLA) {
                return;
            }
            if (VILLAGE_PROFESSION.contains(id)) {
                table.withPool(moldPool());
                table.withPool(capPool(COMMON_WEIGHTS, COMMON_EMPTY));
                table.withPool(moonlightBoxPool(COMMON_WEIGHTS, COMMON_EMPTY));
            } else if (VILLAGE_HOUSE.contains(id) || MID_TIER.contains(id)) {
                table.withPool(capPool(COMMON_WEIGHTS, COMMON_EMPTY));
                table.withPool(moonlightBoxPool(COMMON_WEIGHTS, COMMON_EMPTY));
            } else if (HIGH_TIER.contains(id)) {
                table.withPool(capPool(HIGH_WEIGHTS, HIGH_EMPTY));
                table.withPool(moonlightBoxPool(HIGH_WEIGHTS, HIGH_EMPTY));
            }
        });
    }

    /** 模具：weight 1 对 空 3，即 25%。11 张职业箱完全等概率。 */
    private static LootPool.Builder moldPool() {
        return LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .add(LootItem.lootTableItem(ModItems.BOTTLE_CAP_MOLD).setWeight(1))
                .add(EmptyLootItem.emptyItem().setWeight(3));
    }

    private static LootPool.Builder capPool(Map<CapMaterial, Integer> weights, int emptyWeight) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F));
        for (Map.Entry<CapMaterial, Integer> entry : weights.entrySet()) {
            int weight = entry.getValue();
            if (weight <= 0) {
                continue;
            }
            BottleCapItem item = ModItems.capOrNull(entry.getKey());
            if (item == null) {
                // 前置模组没装，这个材质根本没注册，跳过
                continue;
            }
            // 标签材质：没有任何模组提供该标签时也不该往箱子里塞
            if (!CapTagSource.available(entry.getKey())) {
                continue;
            }
            pool.add(LootItem.lootTableItem(item).setWeight(weight));
        }
        pool.add(EmptyLootItem.emptyItem().setWeight(emptyWeight));
        return pool;
    }

    /**
     * 月光宝盒池。
     *
     * 目标：某个等级的宝盒概率 = 同等级瓶盖概率的一半。
     * 瓶盖概率是 w / (Σw + 空权重)，所以宝盒池的权重按 20 倍分母来配：
     * 条目总权重 10 * Σw（每级 6 个变体合计 10w），空条目 10 * Σw + 20 * 空权重，
     * 分母正好 20 * (Σw + 空权重)，于是宝盒概率 = 10w / (20 * (Σw + 空权重)) = 一半。
     *
     * 每个等级 6 个变体：容量 8/16 各半（权重 3w 对 3w），
     * 内含瓶盖 40%（权重 4w：同级 2w + 高一级 2w），空 60%（6w）。
     * NBT 直接用原版 set_nbt 写死，不用自己注册战利品函数。
     */
    private static LootPool.Builder moonlightBoxPool(Map<CapMaterial, Integer> weights, int emptyWeight) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F));

        int capWeightSum = 0;
        for (Map.Entry<CapMaterial, Integer> entry : weights.entrySet()) {
            if (!isCapAvailable(entry.getKey(), entry.getValue())) {
                continue;
            }
            capWeightSum += entry.getValue();
        }
        if (capWeightSum <= 0) {
            // 这张表压根不出瓶盖，也就不出宝盒
            pool.add(EmptyLootItem.emptyItem().setWeight(1));
            return pool;
        }

        int entryWeightSum = 0;
        for (Map.Entry<CapMaterial, Integer> entry : weights.entrySet()) {
            CapMaterial material = entry.getKey();
            int weight = entry.getValue();
            if (!isCapAvailable(material, weight)) {
                continue;
            }
            MoonlightBoxTier tier = MoonlightBoxTier.of(material);
            Item box = tier == null ? null : ModItems.boxOrNull(tier);
            if (box == null) {
                continue;
            }
            BottleCapItem sameCap = ModItems.capOrNull(material);
            MoonlightBoxTier higherTier = MoonlightBoxTier.nextAvailable(material);
            BottleCapItem higherCap = higherTier == null ? null : ModItems.capOrNull(higherTier.material());
            if (higherCap == null) {
                higherCap = sameCap;
            }

            for (int capacity : new int[]{BottleCapConfig.boxDefaultCapacity(),
                    BottleCapConfig.boxDefaultCapacity() + BottleCapConfig.boxCapacityStep()}) {
                addBoxVariant(pool, box, weight * 3, capacity, null);
                addBoxVariant(pool, box, weight, capacity, sameCap);
                addBoxVariant(pool, box, weight, capacity, higherCap);
            }
            entryWeightSum += weight * 10;
        }

        if (entryWeightSum <= 0) {
            pool.add(EmptyLootItem.emptyItem().setWeight(1));
            return pool;
        }

        int emptyEntryWeight = 2 * (capWeightSum + emptyWeight) * 10 - entryWeightSum;
        pool.add(EmptyLootItem.emptyItem().setWeight(Math.max(1, emptyEntryWeight)));
        return pool;
    }

    /** 与 capPool 完全同一套过滤，保证两边概率口径一致。 */
    private static boolean isCapAvailable(CapMaterial material, int weight) {
        if (weight <= 0) {
            return false;
        }
        if (ModItems.capOrNull(material) == null) {
            return false;
        }
        return CapTagSource.available(material);
    }

    private static void addBoxVariant(LootPool.Builder pool, Item box, int weight, int capacity, Item content) {
        CompoundTag tag = new CompoundTag();
        tag.putInt(MoonlightBoxItem.TAG_CAPACITY, capacity);
        if (content != null) {
            CompoundTag stackTag = new CompoundTag();
            stackTag.putString("id", BuiltInRegistries.ITEM.getKey(content).toString());
            stackTag.putByte("Count", (byte) 1);
            ListTag items = new ListTag();
            items.add(stackTag);
            tag.put(MoonlightBoxItem.TAG_ITEMS, items);
        }
        pool.add(LootItem.lootTableItem(box)
                .setWeight(weight)
                .apply(SetNbtFunction.setTag(tag)));
    }

    private static ResourceLocation vanilla(String path) {
        return new ResourceLocation("minecraft", path);
    }
}