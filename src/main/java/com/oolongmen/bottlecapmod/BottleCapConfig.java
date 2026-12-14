package com.oolongmen.bottlecapmod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 本模组的运行期配置（config/bottlecapmod.json）。
 *
 * 这里只放"服主/整合包作者可能真想改"的数值；战斗手感数值（伤害、反弹保留率、
 * 反弹次数、耐久）仍写在 {@code CapMaterial} 里，属于平衡设计，不开放配置以免整包失衡。
 *
 * 所有取值在读取时都会做范围校正：配置写错不会让模组崩，只是回落到合法范围。
 *
 * 文件不存在时会写出一份带注释的模板；改完需要重启游戏/服务器生效
 * （数据中心在启动时构建，容量类数值在运行期随时可读）。
 */
public final class BottleCapConfig {

    private static final String FILE_NAME = "bottlecapmod.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** 政府售货员允许收购/售卖的最高瓶盖等级（0 基序号，塑料 = 0）。 */
    private static int tradeMaxCapLevel = 8;

    /**
     * 政府售价（CHB / 枚），key 是材质名（{@code CapMaterial.key()}）。
     *
     * <p>定价基准是"这枚瓶盖的原料在政府物价表里值多少钱"，不是耐久等级：
     * 铜锭 18 CHB 能压 2 枚 → 9 / 枚；锡锭按质量折价 → 5；金虽然耐久低但材料贵 → 20。
     * 收购价由钢云按售价 90% 自动算，所以每个数字都刻意卡在
     * "90% 不高于原料成本"这条线上，玩家拿锭压盖卖给政府不会凭空生钱。
     * 0 = 不在政府柜台交易。
     */
    private static final Map<String, Integer> DEFAULT_TRADE_PRICES = new LinkedHashMap<>();

    static {
        DEFAULT_TRADE_PRICES.put("plastic", 4);   // (3 黏液球 10 + 1 煤 24) / 2 塑料 / 8 枚 = 3.4
        DEFAULT_TRADE_PRICES.put("cork", 1);      // 木板 2 CHB / 6 枚 = 0.33
        DEFAULT_TRADE_PRICES.put("gold", 20);     // 金锭按同质量折价 ≈ 40 / 2 枚
        DEFAULT_TRADE_PRICES.put("aluminum", 1);  // 铝最轻，5.81 g / 7 枚 ≈ 0.8
        DEFAULT_TRADE_PRICES.put("tin", 5);       // 15.70 g / 3 枚 ≈ 4.9
        DEFAULT_TRADE_PRICES.put("zinc", 5);      // 15.33 g / 3 枚 ≈ 4.8
        DEFAULT_TRADE_PRICES.put("copper", 9);    // 铜锭 18 CHB / 2 枚 = 9
        DEFAULT_TRADE_PRICES.put("silver", 11);   // 22.56 g / 2 枚 ≈ 10.5
        DEFAULT_TRADE_PRICES.put("resin", 1);     // 树脂砖便宜，2.47 g / 6 枚
    }

    /** 运行期生效的售价表（默认值 + 配置文件覆盖）。 */
    private static final Map<String, Integer> tradePrices = new LinkedHashMap<>(DEFAULT_TRADE_PRICES);

    /** 配置结构版本；旧版本文件加载时会自动把月光宝盒容量迁移到 9 / +9 / 63，并补上售价表。 */
    private static final int CONFIG_VERSION = 5;

    /** 新建月光宝盒的初始容量。 */
    private static int boxDefaultCapacity = 9;
    /** 每次扩容增加的容量。 */
    private static int boxCapacityStep = 9;
    /** 月光宝盒容量上限。 */
    private static int boxMaxCapacity = 63;
    /** 盒子比瓶盖高出的等级跨度：等级 i 的盒子只能装等级 ≤ i + 此值的瓶盖。 */
    private static int boxStoreHeadRoom = 2;

    /** 压制台每产出一枚瓶盖需要的 tick。 */
    private static int pressCraftTicks = 20;
    /** 模具的档位数（3 = 完好/微磨/濒危）。 */
    private static int pressMoldTiers = 3;
    /** 每产出一枚瓶盖，模具掉一档的概率。 */
    private static double pressMoldWearChance = 0.125D;
    /** 前方摆放瓶盖时，被占位后每次侧移的格数。 */
    private static double pressOffsetStep = 0.3D;

    /** 满蓄力、正常方块上的水平滑行距离（格）。阻尼系数由它反解，改这个数就能整体调手感。 */
    private static double throwFullChargeDistance = 5.0D;
    /** 每高一级，满蓄力滑行距离减少的比例（等级 0 = 不减）。 */
    private static double throwDistanceLossPerLevel = 0.03D;

    private static double frictionDefault = 1.0D;
    private static double frictionAir = 0.1D;

    /** 默认摩擦表：方块 id → 摩擦倍率。空气 0.1、冰系 0.3～0.5、粘液块 2；其余按 1.0。 */
    private static final Map<String, Double> DEFAULT_FRICTION = new LinkedHashMap<>();
    private static final Map<String, Double> frictionBlocks = new LinkedHashMap<>();

    static {
        DEFAULT_FRICTION.put("minecraft:blue_ice", 0.3D);
        DEFAULT_FRICTION.put("minecraft:frosted_ice", 0.4D);
        DEFAULT_FRICTION.put("minecraft:packed_ice", 0.45D);
        DEFAULT_FRICTION.put("minecraft:ice", 0.5D);
        DEFAULT_FRICTION.put("minecraft:water", 0.7D);
        DEFAULT_FRICTION.put("minecraft:gravel", 1.2D);
        DEFAULT_FRICTION.put("minecraft:sand", 1.2D);
        DEFAULT_FRICTION.put("minecraft:hay_block", 1.4D);
        DEFAULT_FRICTION.put("minecraft:soul_sand", 1.6D);
        DEFAULT_FRICTION.put("minecraft:honey_block", 1.8D);
        DEFAULT_FRICTION.put("minecraft:slime_block", 2.0D);
        frictionBlocks.putAll(DEFAULT_FRICTION);
    }

    private BottleCapConfig() {
    }

    /** 在模组初始化最早期调用，必须早于战利品表构建与配方注册。 */
    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
        if (!Files.exists(path)) {
            writeTemplate(path);
        }
        if (!Files.exists(path)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject trade = object(root, "government_trade");
            if (trade != null) {
                tradeMaxCapLevel = intOf(trade, "max_cap_level", tradeMaxCapLevel);
                JsonObject prices = object(trade, "prices");
                if (prices != null) {
                    for (String key : prices.keySet()) {
                        if (key.startsWith("_")) {
                            continue;
                        }
                        tradePrices.put(key, Math.max(0, intOf(prices, key, 0)));
                    }
                }
            }
            JsonObject press = object(root, "bottle_cap_press");
            if (press != null) {
                pressCraftTicks = intOf(press, "craft_ticks", pressCraftTicks);
                pressMoldTiers = intOf(press, "mold_tiers", pressMoldTiers);
                pressMoldWearChance = doubleOf(press, "mold_wear_chance", pressMoldWearChance);
                pressOffsetStep = doubleOf(press, "output_offset_step", pressOffsetStep);
            }
            JsonObject friction = object(root, "friction");
            if (friction != null) {
                frictionDefault = doubleOf(friction, "default", frictionDefault);
                frictionAir = doubleOf(friction, "air", frictionAir);
                JsonObject blocks = object(friction, "blocks");
                if (blocks != null) {
                    frictionBlocks.putAll(DEFAULT_FRICTION);
                    for (String key : blocks.keySet()) {
                        if (key.startsWith("_")) {
                            continue;
                        }
                        frictionBlocks.put(key, doubleOf(blocks, key, 1.0D));
                    }
                }
            }
            JsonObject throwSection = object(root, "throw");
            if (throwSection != null) {
                throwFullChargeDistance = doubleOf(throwSection, "full_charge_distance", throwFullChargeDistance);
                throwDistanceLossPerLevel = doubleOf(throwSection, "distance_loss_per_level", throwDistanceLossPerLevel);
            }
            JsonObject box = object(root, "moonlight_box");
            if (box != null) {
                boxDefaultCapacity = intOf(box, "default_capacity", boxDefaultCapacity);
                boxCapacityStep = intOf(box, "capacity_step", boxCapacityStep);
                boxMaxCapacity = intOf(box, "max_capacity", boxMaxCapacity);
                boxStoreHeadRoom = intOf(box, "store_head_room", boxStoreHeadRoom);
            }
            // 旧版配置（没有 config_version）里的 8 / +8 / 64 是上一版设计，
            // 新设计是 9 / +9 / 63，直接迁移并写回，免得改了代码还要手动改配置。
            if (intOf(root, "config_version", 1) < CONFIG_VERSION) {
                boxDefaultCapacity = 9;
                boxCapacityStep = 9;
                boxMaxCapacity = 63;
                migrateConfig(path, root);
            }
            sanitize();
            BottleCapMod.LOGGER.info(
                    "Config loaded: trade max cap level = {}, priced caps = {}, box capacity {}/{}/{} (+{}), store head room = {}, "
                            + "press {} ticks / {} mold tiers / wear {}, offset {}, "
                            + "throw full-charge {} blocks, friction blocks {} (default {}, air {})",
                    tradeMaxCapLevel, pricedCapCount(), boxDefaultCapacity, boxMaxCapacity, boxDefaultCapacity,
                    boxCapacityStep, boxStoreHeadRoom,
                    pressCraftTicks, pressMoldTiers, pressMoldWearChance, pressOffsetStep,
                    throwFullChargeDistance, frictionBlocks.size(), frictionDefault, frictionAir);
        } catch (Exception e) {
            BottleCapMod.LOGGER.warn("读取 {} 失败，使用默认值：{}", FILE_NAME, e.toString());
        }
    }

    private static void sanitize() {
        int maxLevel = com.oolongmen.bottlecapmod.item.MoonlightBoxTier.values().length - 1;
        tradeMaxCapLevel = Math.max(0, Math.min(maxLevel, tradeMaxCapLevel));
        tradePrices.replaceAll((key, value) -> Math.max(0, Math.min(1_000_000, value)));
        boxDefaultCapacity = Math.max(1, boxDefaultCapacity);
        boxCapacityStep = Math.max(1, boxCapacityStep);
        boxMaxCapacity = Math.max(boxDefaultCapacity + boxCapacityStep, boxMaxCapacity);
        boxMaxCapacity = Math.min(boxMaxCapacity, 1024);
        boxStoreHeadRoom = Math.max(0, Math.min(maxLevel, boxStoreHeadRoom));
        pressCraftTicks = Math.max(1, Math.min(200, pressCraftTicks));
        pressMoldTiers = Math.max(1, Math.min(16, pressMoldTiers));
        pressMoldWearChance = Math.max(0.0D, Math.min(1.0D, pressMoldWearChance));
        pressOffsetStep = Math.max(0.05D, Math.min(1.0D, pressOffsetStep));
        throwFullChargeDistance = Math.max(0.5D, Math.min(64.0D, throwFullChargeDistance));
        throwDistanceLossPerLevel = Math.max(0.0D, Math.min(0.2D, throwDistanceLossPerLevel));
        frictionDefault = Math.max(0.01D, Math.min(10.0D, frictionDefault));
        frictionAir = Math.max(0.01D, Math.min(10.0D, frictionAir));
        frictionBlocks.replaceAll((key, value) -> Math.max(0.01D, Math.min(10.0D, value)));
    }

    /** 把旧版配置文件改写成当前版本：只动月光宝盒容量三项，其余字段原样保留。 */
    private static void migrateConfig(Path path, JsonObject root) {
        JsonObject box = object(root, "moonlight_box");
        if (box == null) {
            box = new JsonObject();
            root.add("moonlight_box", box);
        }
        box.addProperty("default_capacity", boxDefaultCapacity);
        box.addProperty("capacity_step", boxCapacityStep);
        box.addProperty("max_capacity", boxMaxCapacity);
        // v3 起多了政府售价表：旧文件的 government_trade 段里没有 prices，补一份默认值，
        // 否则升级后瓶盖不会有价，柜台也不会上架。
        JsonObject trade = object(root, "government_trade");
        if (trade == null) {
            trade = new JsonObject();
            trade.addProperty("_comment", "政府售货员允许交易的最高瓶盖等级。0 = 塑料瓶盖，8 = 树脂瓶盖。");
            trade.addProperty("max_cap_level", tradeMaxCapLevel);
            root.add("government_trade", trade);
        }
        if (!trade.has("prices")) {
            JsonObject prices = new JsonObject();
            prices.addProperty("_comment", "政府售价（CHB/枚），收购价由钢云按 90% 自动算；0 = 不在政府柜台交易。");
            for (Map.Entry<String, Integer> entry : tradePrices.entrySet()) {
                prices.addProperty(entry.getKey(), entry.getValue());
            }
            trade.add("prices", prices);
        }
        root.addProperty("config_version", CONFIG_VERSION);
        // 旧文件可能连 bottle_cap_press 段都没有，迁移时把缺的段一并补上，
        // 免得用户打开配置发现少了半截。
        JsonObject full = snapshot();
        for (String key : full.keySet()) {
            if (!root.has(key)) {
                root.add(key, full.get(key));
            }
        }
        try {
            Files.writeString(path, GSON.toJson(root), StandardCharsets.UTF_8);
            BottleCapMod.LOGGER.info("配置已升级到 v{}：月光宝盒容量 {} 起 / 每次 +{} / {} 封顶",
                    CONFIG_VERSION, boxDefaultCapacity, boxCapacityStep, boxMaxCapacity);
        } catch (Exception e) {
            BottleCapMod.LOGGER.warn("写回升级后的配置失败：{}", e.toString());
        }
    }

    private static JsonObject object(JsonObject root, String key) {        return root.has(key) && root.get(key).isJsonObject() ? root.getAsJsonObject(key) : null;
    }

    private static double doubleOf(JsonObject json, String key, double fallback) {
        try {
            return json.has(key) ? json.get(key).getAsDouble() : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int intOf(JsonObject json, String key, int fallback) {
        try {
            return json.has(key) ? json.get(key).getAsInt() : fallback;
        } catch (Exception e) {
            return fallback;
        }
    }

    private static void writeTemplate(Path path) {
        String template = """
                {
                  "_comment": "BottleCapMod 配置。改完重启生效；数值会自动夹到合法范围。",
                  "config_version": 4,
                  "government_trade": {
                    "_comment": "政府售货员允许交易的最高瓶盖等级。0 = 塑料瓶盖，8 = 树脂瓶盖。",
                    "max_cap_level": 8,
                    "prices": {
                      "_comment": "政府售价（CHB/枚），收购价由钢云按 90% 自动算；0 = 不在政府柜台交易。",
                      "plastic": 4,
                      "cork": 1,
                      "gold": 20,
                      "aluminum": 1,
                      "tin": 5,
                      "zinc": 5,
                      "copper": 9,
                      "silver": 11,
                      "resin": 1
                    }
                  },
                  "moonlight_box": {
                    "_comment": "月光宝盒容量：初始 / 每级扩容 / 上限，以及盒子比瓶盖高出的等级跨度。",
                    "default_capacity": 9,
                    "capacity_step": 9,
                    "max_capacity": 63,
                    "store_head_room": 2
                  },
                  "bottle_cap_press": {
                    "_comment": "制作台：每枚瓶盖的节拍、模具档数、每枚掉档概率、前方摆放的侧移步长。",
                    "craft_ticks": 20,
                    "mold_tiers": 3,
                    "mold_wear_chance": 0.125,
                    "output_offset_step": 0.3
                  },
                  "throw": {
                    "_comment": "满蓄力在正常方块上的水平距离（格）。阻尼系数由它反解，改这里等于整体调手感。",
                    "full_charge_distance": 5.0,
                    "_comment_level": "每高一级扣多少距离比例：0.03 = 每级 -3%，高等级瓶盖滑行更短。",
                    "distance_loss_per_level": 0.03
                  },
                  "friction": {
                    "_comment": "摩擦倍率：1.0 = 正常方块，0.1 = 空气（飞 10 倍远），2.0 = 粘液块。blocks 里没写的方块按 default。",
                    "default": 1.0,
                    "air": 0.1,
                    "blocks": {
                      "minecraft:blue_ice": 0.3,
                      "minecraft:frosted_ice": 0.4,
                      "minecraft:packed_ice": 0.45,
                      "minecraft:ice": 0.5,
                      "minecraft:water": 0.7,
                      "minecraft:gravel": 1.2,
                      "minecraft:sand": 1.2,
                      "minecraft:hay_block": 1.4,
                      "minecraft:soul_sand": 1.6,
                      "minecraft:honey_block": 1.8,
                      "minecraft:slime_block": 2.0
                    }
                  }
                }
                """;
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
                writer.write(template);
            }
            BottleCapMod.LOGGER.info("已生成配置模板 {}", FILE_NAME);
        } catch (IOException e) {
            BottleCapMod.LOGGER.warn("写入配置模板失败：{}", e.toString());
        }
    }

    // ---------------------------------------------------------------- 读取

    public static int tradeMaxCapLevel() {
        return tradeMaxCapLevel;
    }

    /** 某材质瓶盖的政府售价；0 表示不在政府柜台交易。 */
    public static int tradePrice(String materialKey) {
        return tradePrices.getOrDefault(materialKey, 0);
    }

    /** 当前生效的售价表（只读副本，按材质名索引）。 */
    public static Map<String, Integer> tradePrices() {
        return Map.copyOf(tradePrices);
    }

    /** 售价 > 0 的材质数量，仅用于日志。 */
    private static int pricedCapCount() {
        return (int) tradePrices.values().stream().filter(price -> price > 0).count();
    }

    public static int boxDefaultCapacity() {
        return boxDefaultCapacity;
    }

    public static int boxCapacityStep() {
        return boxCapacityStep;
    }

    public static int boxMaxCapacity() {
        return boxMaxCapacity;
    }

    public static int boxStoreHeadRoom() {
        return boxStoreHeadRoom;
    }

    public static int pressCraftTicks() {
        return pressCraftTicks;
    }

    public static int pressMoldTiers() {
        return pressMoldTiers;
    }

    public static double pressMoldWearChance() {
        return pressMoldWearChance;
    }

    public static double pressOffsetStep() {
        return pressOffsetStep;
    }

    /** 满蓄力在正常方块上的水平滑行距离（格），阻尼系数由它反解。 */
    public static double throwFullChargeDistance() {
        return throwFullChargeDistance;
    }

    /** 每高一级，满蓄力滑行距离减少的比例。 */
    public static double throwDistanceLossPerLevel() {
        return throwDistanceLossPerLevel;
    }

    /** 未在摩擦表里出现的方块用这个倍率。 */
    public static double frictionDefault() {
        return frictionDefault;
    }

    /** 悬空（底面没接触任何方块）时的摩擦倍率。 */
    public static double frictionAir() {
        return frictionAir;
    }

    /** 当前生效的摩擦表（只读副本，按 {@code namespace:path} 索引）。 */
    public static Map<String, Double> frictionBlocks() {
        return Map.copyOf(frictionBlocks);
    }

    /** 供 API/调试用的当前配置快照。 */
    public static JsonObject snapshot() {
        JsonObject root = new JsonObject();
        root.addProperty("config_version", CONFIG_VERSION);
        JsonObject trade = new JsonObject();
        trade.addProperty("_comment", "政府售货员允许交易的最高瓶盖等级。0 = 塑料瓶盖，8 = 树脂瓶盖。");
        trade.addProperty("max_cap_level", tradeMaxCapLevel);
        JsonObject prices = new JsonObject();
        prices.addProperty("_comment", "政府售价（CHB/枚），收购价由钢云按 90% 自动算；0 = 不在政府柜台交易。"
                + "定价按原料成本：铜 18/2 枚 = 9、锡按质量折价 5、金材料贵 20。");
        for (Map.Entry<String, Integer> entry : tradePrices.entrySet()) {
            prices.addProperty(entry.getKey(), entry.getValue());
        }
        trade.add("prices", prices);
        root.add("government_trade", trade);
        JsonObject box = new JsonObject();
        box.addProperty("_comment", "月光宝盒容量：初始 / 每级扩容 / 上限，以及盒子比瓶盖高出的等级跨度。");
        box.addProperty("default_capacity", boxDefaultCapacity);
        box.addProperty("capacity_step", boxCapacityStep);
        box.addProperty("max_capacity", boxMaxCapacity);
        box.addProperty("store_head_room", boxStoreHeadRoom);
        root.add("moonlight_box", box);
        JsonObject press = new JsonObject();
        press.addProperty("_comment", "制作台：每枚瓶盖的节拍、模具档数、每枚掉档概率、前方摆放的侧移步长。");
        press.addProperty("craft_ticks", pressCraftTicks);
        press.addProperty("mold_tiers", pressMoldTiers);
        press.addProperty("mold_wear_chance", pressMoldWearChance);
        press.addProperty("output_offset_step", pressOffsetStep);
        root.add("bottle_cap_press", press);
        JsonObject throwSection = new JsonObject();
        throwSection.addProperty("_comment", "满蓄力在正常方块上的水平距离（格）。阻尼系数由它反解。");
        throwSection.addProperty("full_charge_distance", throwFullChargeDistance);
        throwSection.addProperty("distance_loss_per_level", throwDistanceLossPerLevel);
        root.add("throw", throwSection);
        JsonObject friction = new JsonObject();
        friction.addProperty("_comment", "摩擦倍率：1.0 = 正常方块，0.1 = 空气，2.0 = 粘液块。");
        friction.addProperty("default", frictionDefault);
        friction.addProperty("air", frictionAir);
        JsonObject blocks = new JsonObject();
        blocks.addProperty("_comment", "方块 id → 摩擦倍率；未列出的按 default。");
        for (Map.Entry<String, Double> entry : frictionBlocks.entrySet()) {
            blocks.addProperty(entry.getKey(), entry.getValue());
        }
        friction.add("blocks", blocks);
        root.add("friction", friction);
        return root;
    }

    static String toJson(JsonObject object) {
        return GSON.toJson(object);
    }
}
