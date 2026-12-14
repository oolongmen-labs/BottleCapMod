package com.oolongmen.bottlecapmod.client;

import com.oolongmen.bottlecapmod.BottleCapMod;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * 客户端启动时打印一次「语言自检」，用来回答「物品名为什么还是英文」这类问题。
 *
 * <p>打印的是 {@link Component#translatable} 在当前语言下真正渲染出来的字符串，
 * 也就是玩家在物品栏里会看到的那一行；同时打印客户端当前语言代码，
 * 以及直接从 mod jar 里数出来的两份 lang 的键数。
 *
 * <p>判读方式：
 * <ul>
 *   <li>{@code active language = en_us} → 客户端设的就是英文，物品名英文是正常的；</li>
 *   <li>{@code active language = zh_cn} 但后面渲染出英文 → 语言表里没有该键（会显示原始键名）或资源被覆盖；</li>
 *   <li>{@code packaged lang keys: zh_cn=-1} → lang 没打进 jar。</li>
 * </ul>
 */
public final class LangCheck {

    private LangCheck() {
    }

    /** 抽查用的键：固定材质瓶盖、月光宝盒、实体名、技术方块名、一条命令反馈。 */
    private static final String[] SAMPLES = {
            "item.bottlecapmod.copper_bottle_cap",
            "item.bottlecapmod.moonlight_box_copper",
            "entity.bottlecapmod.bottle_cap",
            "block.bottlecapmod.terrain_block",
            "bottlecapmod.command.no_box",
    };

    public static void register() {
        ClientLifecycleEvents.CLIENT_STARTED.register(LangCheck::report);
        // CLIENT_STARTED 时首次资源重载可能还没把语言表换掉，所以进游戏后第一 tick 再打一次，
        // 这一份才是玩家真正看到的字符串。
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (ticked || ++ticks < 200) {
                return;
            }
            ticked = true;
            BottleCapMod.LOGGER.info("[langcheck] ---- in-game recheck ----");
            report(client);
        });
    }

    private static boolean ticked;
    private static int ticks;

    private static void report(Minecraft client) {
        BottleCapMod.LOGGER.info("[langcheck] active language = {}", client.options.languageCode);
        for (String key : SAMPLES) {
            BottleCapMod.LOGGER.info("[langcheck] {} -> {}", key, Component.translatable(key).getString());
        }
        BottleCapMod.LOGGER.info("[langcheck] packaged lang keys: zh_cn={}, en_us={}",
                countKeys("zh_cn"), countKeys("en_us"));
        BottleCapMod.LOGGER.info("[langcheck] packaged zh_cn sample: {} = {}",
                SAMPLES[0], valueOf("zh_cn", SAMPLES[0]));
    }

    /** 从 jar 里取某个键在指定语言表里的值，用于证明中文确实打进了包。 */
    private static String valueOf(String code, String key) {
        var container = net.fabricmc.loader.api.FabricLoader.getInstance()
                .getModContainer("bottlecapmod").orElse(null);
        if (container == null) {
            return "<no container>";
        }
        var path = container.findPath("assets/bottlecapmod/lang/" + code + ".json").orElse(null);
        if (path == null) {
            return "<no file>";
        }
        try (var reader = java.nio.file.Files.newBufferedReader(path, java.nio.charset.StandardCharsets.UTF_8)) {
            var json = com.google.gson.JsonParser.parseReader(reader);
            return json.isJsonObject() && json.getAsJsonObject().has(key)
                    ? json.getAsJsonObject().get(key).getAsString()
                    : "<missing>";
        } catch (Exception e) {
            return "<parse error>";
        }
    }

    /**
     * 直接从 mod jar 里读 {@code assets/bottlecapmod/lang/<code>.json} 的键数。
     * 读不到返回 -1，便于区分「没打进 jar」和「打进去了但没被加载」。
     */
    private static int countKeys(String code) {
        var container = net.fabricmc.loader.api.FabricLoader.getInstance()
                .getModContainer("bottlecapmod").orElse(null);
        if (container == null) {
            return -1;
        }
        var path = container.findPath("assets/bottlecapmod/lang/" + code + ".json").orElse(null);
        if (path == null) {
            return -1;
        }
        try (var reader = java.nio.file.Files.newBufferedReader(path, java.nio.charset.StandardCharsets.UTF_8)) {
            var json = com.google.gson.JsonParser.parseReader(reader);
            return json.isJsonObject() ? json.getAsJsonObject().size() : -1;
        } catch (Exception e) {
            return -1;
        }
    }
}