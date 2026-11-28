package com.oolongmen.bottlecapmod.loot;

import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import net.fabricmc.fabric.api.loot.v2.LootTableEvents;
import net.fabricmc.fabric.api.loot.v2.LootTableSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.List;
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
 */
public final class ModLootTables {

    /** 瓶盖模具：村庄所有职业房屋（不含 5 种住宅）。 */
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

    /** 下界合金瓶盖不进箱子，只能锻造台获得。 */
    private static final List<CapMaterial> LOOT_CAPS = List.of(
            CapMaterial.PLASTIC,
            CapMaterial.COPPER,
            CapMaterial.IRON,
            CapMaterial.GOLD,
            CapMaterial.EMERALD,
            CapMaterial.LAPIS,
            CapMaterial.GLORYNIGHT,
            CapMaterial.DIAMOND,
            CapMaterial.OBSIDIAN
    );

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
            } else if (VILLAGE_HOUSE.contains(id) || MID_TIER.contains(id)) {
                table.withPool(capPool(COMMON_WEIGHTS, COMMON_EMPTY));
            } else if (HIGH_TIER.contains(id)) {
                table.withPool(capPool(HIGH_WEIGHTS, HIGH_EMPTY));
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

    private static LootPool.Builder capPool(int[] weights, int emptyWeight) {
        LootPool.Builder pool = LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F));
        for (CapMaterial material : LOOT_CAPS) {
            int weight = weights[material.ordinal()];
            if (weight <= 0) {
                continue;
            }
            pool.add(LootItem.lootTableItem(ModItems.cap(material)).setWeight(weight));
        }
        pool.add(EmptyLootItem.emptyItem().setWeight(emptyWeight));
        return pool;
    }

    private static ResourceLocation vanilla(String path) {
        return new ResourceLocation("minecraft", path);
    }

    // ---- 权重表（按 CapMaterial.ordinal 排列；下界合金恒为 0，不参与）----

    /** 村庄 / 前哨 / 府邸：平民箱子，塑料和铜占大头。 */
    private static final int[] COMMON_WEIGHTS = weights(40, 22, 15, 8, 5, 6, 0, 1, 3, 0);
    private static final int COMMON_EMPTY = 100;

    /** 末地城 / 猪灵堡垒：高档箱子，钻石和绿宝石明显抬高。 */
    private static final int[] HIGH_WEIGHTS = weights(2, 4, 12, 10, 16, 12, 0, 8, 12, 0);
    private static final int HIGH_EMPTY = 60;

    /**
     * 按 CapMaterial 声明顺序填一张表，参数顺序：
     * plastic, copper, iron, gold, emerald, lapis, glorynight, diamond, obsidian, netherite
     */
    private static int[] weights(int plastic, int copper, int iron, int gold, int emerald,
                                 int lapis, int glorynight, int diamond, int obsidian, int netherite) {
        int[] table = new int[CapMaterial.values().length];
        table[CapMaterial.PLASTIC.ordinal()] = plastic;
        table[CapMaterial.COPPER.ordinal()] = copper;
        table[CapMaterial.IRON.ordinal()] = iron;
        table[CapMaterial.GOLD.ordinal()] = gold;
        table[CapMaterial.EMERALD.ordinal()] = emerald;
        table[CapMaterial.LAPIS.ordinal()] = lapis;
        table[CapMaterial.GLORYNIGHT.ordinal()] = glorynight;
        table[CapMaterial.DIAMOND.ordinal()] = diamond;
        table[CapMaterial.OBSIDIAN.ordinal()] = obsidian;
        table[CapMaterial.NETHERITE.ordinal()] = netherite;
        return table;
    }
}
