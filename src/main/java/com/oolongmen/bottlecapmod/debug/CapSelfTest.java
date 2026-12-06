package com.oolongmen.bottlecapmod.debug;

import com.oolongmen.bottlecapmod.BottleCapMod;
import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import com.oolongmen.bottlecapmod.item.CapSourceTag;
import com.oolongmen.bottlecapmod.item.CapTagSource;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 瓶盖“原料来源”链路的自检：不开客户端、不装第二个模组，直接验证
 * 「NBT 写入 → NBT 读取 → 显示名组装 → 无记录回退 → 未知命名空间降级」。
 *
 * <p>跑法：{@code JAVA_TOOL_OPTIONS="-Dbottlecap.captest=true" ./gradlew runServer}
 */
public final class CapSelfTest {

    private static int failures;

    private CapSelfTest() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (!Boolean.getBoolean("bottlecap.captest")) {
                return;
            }
            failures = 0;
            try {
                run();
            } catch (Throwable t) {
                BottleCapMod.LOGGER.warn("[captest] 自检异常", t);
                failures++;
            }
            BottleCapMod.LOGGER.info("[captest] 结束，失败 {} 项", failures);
            SelfTestExit.schedule(server);
        });
    }

    private static void run() {
        CapMaterial tagged = firstTagged();
        if (tagged == null) {
            check("存在标签材质", false, "材质表里没有 tag 材质");
            return;
        }
        // 纯净服里 c:* 标签本来就是空的（正是要覆盖的场景），所以这里只要求解析不抛异常
        boolean parsed = true;
        String parseDetail = tagged.key() + " tag=" + tagged.tag();
        try {
            parseDetail += " available=" + CapTagSource.available(tagged)
                    + " source=" + CapTagSource.sourceMod(tagged);
        } catch (Throwable t) {
            parsed = false;
            parseDetail += " threw=" + t;
        }
        check("标签解析不抛异常", parsed, parseDetail);

        // 1. NBT 写入 / 读取往返
        ItemStack cap = new ItemStack(ModItems.capOrNull(tagged));
        check("新瓶盖没有来源记录", !CapSourceTag.has(cap), "fresh stack");
        CapSourceTag.write(cap, "thermal");
        check("写入后可读出", "thermal".equals(CapSourceTag.read(cap)), CapSourceTag.read(cap));

        // 2. 名字用 NBT 而不是标签首条目
        String shown = cap.getHoverName().getString();
        check("显示名带 NBT 来源", shown.contains("Thermal") || shown.contains("thermal"),
                shown);

        // 3. 同一材质、不同来源，名字必须不同
        ItemStack other = new ItemStack(ModItems.capOrNull(tagged));
        CapSourceTag.write(other, "mekanism");
        String shownOther = other.getHoverName().getString();
        check("两个来源显示名不同", !shown.equals(shownOther),
                shown + " vs " + shownOther);

        // 4. 无 NBT 回退到标签首条目，且不抛异常
        ItemStack legacy = new ItemStack(ModItems.capOrNull(tagged));
        String fallback = legacy.getHoverName().getString();
        check("无记录回退不抛异常", fallback != null && !fallback.isEmpty(), fallback);

        // 5. 未知命名空间降级为原名
        ItemStack unknown = new ItemStack(ModItems.capOrNull(tagged));
        CapSourceTag.write(unknown, "not_a_real_mod");
        String unknownName = unknown.getHoverName().getString();
        check("未知命名空间降级", unknownName.contains("not_a_real_mod"), unknownName);

        // 6. 非标签材质不拼后缀
        ItemStack copper = new ItemStack(ModItems.capOrNull(CapMaterial.COPPER));
        CapSourceTag.write(copper, "thermal");
        String copperName = copper.getHoverName().getString();
        check("固定原料材质不加后缀", !copperName.contains("Thermal"), copperName);

        // 7. 原料命名空间解析：原版物品 -> minecraft
        String ironNs = CapSourceTag.namespaceOf(new ItemStack(Items.COPPER_INGOT));
        check("原料命名空间解析", "minecraft".equals(ironNs), ironNs);
        check("空物品无命名空间", CapSourceTag.namespaceOf(ItemStack.EMPTY) == null, "empty");
    }

    /** 挑一个“标签真有内容”的材质，纯净环境下就是 cork（#minecraft:planks）。 */
    private static CapMaterial firstTagged() {
        CapMaterial anyTagged = null;
        for (CapMaterial material : CapMaterial.values()) {
            if (material.tag() == null || ModItems.capOrNull(material) == null) {
                continue;
            }
            if (anyTagged == null) {
                anyTagged = material;
            }
            if (CapTagSource.available(material)) {
                return material;
            }
        }
        return anyTagged;
    }

    private static void check(String name, boolean ok, String detail) {
        if (ok) {
            BottleCapMod.LOGGER.info("[captest] PASS {} ({})", name, detail);
        } else {
            failures++;
            BottleCapMod.LOGGER.warn("[captest] FAIL {} ({})", name, detail);
        }
    }
}
