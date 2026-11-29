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

    /** 新建月光宝盒的初始容量。 */
    private static int boxDefaultCapacity = 8;
    /** 每次扩容增加的容量。 */
    private static int boxCapacityStep = 8;
    /** 月光宝盒容量上限。 */
    private static int boxMaxCapacity = 64;
    /** 盒子比瓶盖高出的等级跨度：等级 i 的盒子只能装等级 ≤ i + 此值的瓶盖。 */
    private static int boxStoreHeadRoom = 2;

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
            }
            JsonObject box = object(root, "moonlight_box");
            if (box != null) {
                boxDefaultCapacity = intOf(box, "default_capacity", boxDefaultCapacity);
                boxCapacityStep = intOf(box, "capacity_step", boxCapacityStep);
                boxMaxCapacity = intOf(box, "max_capacity", boxMaxCapacity);
                boxStoreHeadRoom = intOf(box, "store_head_room", boxStoreHeadRoom);
            }
            sanitize();
            BottleCapMod.LOGGER.info(
                    "Config loaded: trade max cap level = {}, box capacity {}/{}/{} (+{}), store head room = {}",
                    tradeMaxCapLevel, boxDefaultCapacity, boxMaxCapacity, boxDefaultCapacity,
                    boxCapacityStep, boxStoreHeadRoom);
        } catch (Exception e) {
            BottleCapMod.LOGGER.warn("读取 {} 失败，使用默认值：{}", FILE_NAME, e.toString());
        }
    }

    private static void sanitize() {
        int maxLevel = com.oolongmen.bottlecapmod.item.MoonlightBoxTier.values().length - 1;
        tradeMaxCapLevel = Math.max(0, Math.min(maxLevel, tradeMaxCapLevel));
        boxDefaultCapacity = Math.max(1, boxDefaultCapacity);
        boxCapacityStep = Math.max(1, boxCapacityStep);
        boxMaxCapacity = Math.max(boxDefaultCapacity + boxCapacityStep, boxMaxCapacity);
        boxMaxCapacity = Math.min(boxMaxCapacity, 1024);
        boxStoreHeadRoom = Math.max(0, Math.min(maxLevel, boxStoreHeadRoom));
    }

    private static JsonObject object(JsonObject root, String key) {
        return root.has(key) && root.get(key).isJsonObject() ? root.getAsJsonObject(key) : null;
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
                  "government_trade": {
                    "_comment": "政府售货员允许交易的最高瓶盖等级。0 = 塑料瓶盖，8 = 树脂瓶盖。",
                    "max_cap_level": 8
                  },
                  "moonlight_box": {
                    "_comment": "月光宝盒容量：初始 / 每级扩容 / 上限，以及盒子比瓶盖高出的等级跨度。",
                    "default_capacity": 8,
                    "capacity_step": 8,
                    "max_capacity": 64,
                    "store_head_room": 2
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

    /** 供 API/调试用的当前配置快照。 */
    public static JsonObject snapshot() {
        JsonObject root = new JsonObject();
        JsonObject trade = new JsonObject();
        trade.addProperty("max_cap_level", tradeMaxCapLevel);
        root.add("government_trade", trade);
        JsonObject box = new JsonObject();
        box.addProperty("default_capacity", boxDefaultCapacity);
        box.addProperty("capacity_step", boxCapacityStep);
        box.addProperty("max_capacity", boxMaxCapacity);
        box.addProperty("store_head_room", boxStoreHeadRoom);
        root.add("moonlight_box", box);
        return root;
    }

    static String toJson(JsonObject object) {
        return GSON.toJson(object);
    }
}
