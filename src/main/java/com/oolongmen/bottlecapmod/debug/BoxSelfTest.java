package com.oolongmen.bottlecapmod.debug;

import com.mojang.authlib.GameProfile;
import com.oolongmen.bottlecapmod.BottleCapMod;
import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import com.oolongmen.bottlecapmod.item.MoonlightBoxStorage;
import com.oolongmen.bottlecapmod.item.MoonlightBoxTier;
import com.oolongmen.bottlecapmod.menu.MoonlightBoxMenu;
import com.oolongmen.bottlecapmod.menu.MoonlightBoxOpener;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * 月光宝盒存取链路的服务端自检：不开界面、不连客户端，直接用假玩家跑
 * 「容量 → 放入 → 满/等级拒绝 → 取出 → 扩容 → shift 转移」。
 *
 * <p>跑法：{@code JAVA_TOOL_OPTIONS="-Dbottlecap.boxtest=true" ./gradlew runServer}
 *
 * <p>每一步都打一行 {@code [boxtest]}，最后一行是汇总，方便和玩家实际操作对照。
 */
public final class BoxSelfTest {

    private static int failures;

    private BoxSelfTest() {
    }

    public static void register() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            if (!Boolean.getBoolean("bottlecap.boxtest")) {
                return;
            }
            failures = 0;
            try {
                run(server);
            } catch (Throwable t) {
                BottleCapMod.LOGGER.warn("[boxtest] 自检异常", t);
                failures++;
            }
            BottleCapMod.LOGGER.info("[boxtest] 结束，失败 {} 项", failures);
            SelfTestExit.schedule(server);
        });
    }

    private static void run(MinecraftServer server) {
        ServerLevel world = server.overworld();
        ServerPlayer fake = new ServerPlayer(server, world,
                new GameProfile(UUID.nameUUIDFromBytes("bcboxtest".getBytes()), "bcboxtest"));

        ItemStack plastic = new ItemStack(ModItems.capOrNull(CapMaterial.PLASTIC));
        ItemStack iron = new ItemStack(ModItems.capOrNull(CapMaterial.IRON));

        ItemStack box = new ItemStack(ModItems.boxItem(MoonlightBoxTier.PLASTIC));
        fake.setItemInHand(InteractionHand.MAIN_HAND, box);

        // 1 新建盒子
        check("容量", MoonlightBoxItem.capacity(box) == 9, "capacity=" + MoonlightBoxItem.capacity(box));
        MoonlightBoxStorage storage = new MoonlightBoxStorage(box);
        check("行数", storage.rows() == 1, "rows=" + storage.rows() + " size=" + storage.getContainerSize());

        // 2 存 5 枚
        for (int i = 0; i < 5; i++) {
            storage.insertOne(plastic);
        }
        check("存 5 枚", storage.count() == 5, "count=" + storage.count());

        // 3 NBT 往返
        MoonlightBoxStorage reopened = new MoonlightBoxStorage(box);
        check("重开仍是 5 枚", reopened.count() == 5, "count=" + reopened.count());
        check("第 0 格是塑料瓶盖", !reopened.getItem(0).isEmpty(), "slot0=" + reopened.getItem(0));

        // 4 装满 9 格（每次都从 NBT 新建视图，模拟玩家重新打开界面）
        MoonlightBoxStorage full = new MoonlightBoxStorage(box);
        for (int i = 0; i < 10; i++) {
            full.insertOne(plastic);
        }
        check("装满 9 格", new MoonlightBoxStorage(box).count() == 9,
                "count=" + new MoonlightBoxStorage(box).count());
        check("第 10 枚被拒", full.insertOne(plastic) < 0, "no free slot");

        // 5 等级限制：塑料盒只能存到金（序号 2）
        MoonlightBoxStorage empty = new MoonlightBoxStorage(new ItemStack(ModItems.boxItem(MoonlightBoxTier.PLASTIC)));
        check("铁瓶盖被拒", empty.insertOne(iron) < 0, "iron should be rejected");

        // 6 取出指定槽
        MoonlightBoxStorage taker = new MoonlightBoxStorage(box);
        ItemStack taken = taker.extractOne(2);
        MoonlightBoxStorage after = new MoonlightBoxStorage(box);
        check("取第 2 格", !taken.isEmpty() && after.count() == 8,
                "taken=" + taken + " count=" + after.count());
        check("取出后第 2 格空", after.getItem(2).isEmpty(), "slot2=" + after.getItem(2));
        check("第 0 格没受影响", !after.getItem(0).isEmpty(), "slot0=" + after.getItem(0));

        // 7 扩容到 27：行数变 3，原内容还在原格
        int beforeUpgrade = new MoonlightBoxStorage(box).count();
        MoonlightBoxItem.setCapacity(box, 27);
        MoonlightBoxStorage upgraded = new MoonlightBoxStorage(box);
        check("扩容后 3 行", upgraded.rows() == 3, "rows=" + upgraded.rows());
        check("扩容后内容不丢", upgraded.count() == beforeUpgrade,
                "count=" + upgraded.count() + " before=" + beforeUpgrade);
        check("扩容后第 0 格仍在", !upgraded.getItem(0).isEmpty(), "slot0=" + upgraded.getItem(0));

        // 8 shift 转移：等价于玩家在背包里 shift 点击瓶盖
        fake.getInventory().clearContent();
        for (int i = 0; i < 3; i++) {
            fake.getInventory().setItem(i, new ItemStack(ModItems.capOrNull(CapMaterial.PLASTIC)));
        }
        MoonlightBoxStorage shiftBox = new MoonlightBoxStorage(
                new ItemStack(ModItems.boxItem(MoonlightBoxTier.PLASTIC)));
        MoonlightBoxMenu menu = new MoonlightBoxMenu(0, fake.getInventory(), shiftBox);
        for (int i = menu.slots.size() - 1; i >= menu.boxSlots(); i--) {
            menu.quickMoveStack(fake, i);
        }
        check("shift 存入 3 枚", shiftBox.count() == 3, "count=" + shiftBox.count());

        // 9 反方向 shift：盒子 -> 背包
        fake.getInventory().clearContent();
        for (int i = 0; i < menu.boxSlots(); i++) {
            menu.quickMoveStack(fake, i);
        }
        check("shift 倒空", shiftBox.count() == 0, "count=" + shiftBox.count());
        check("倒回背包", fake.getInventory().countItem(ModItems.capOrNull(CapMaterial.PLASTIC).asItem()) == 3,
                "inventory has " + fake.getInventory().countItem(ModItems.capOrNull(CapMaterial.PLASTIC).asItem()));

        // 10 命令树：/bottlecap box {open,dump,put,take,moveall}
        var root = server.getCommands().getDispatcher().getRoot();
        var bottlecap = root.getChild("bottlecap");
        var boxNode = bottlecap == null ? null : bottlecap.getChild("box");
        check("/bottlecap 存在", bottlecap != null, "root");
        for (String sub : new String[]{"open", "dump", "put", "take", "moveall"}) {
            check("命令 " + sub, boxNode != null && boxNode.getChild(sub) != null,
                    "bottlecap box " + sub);
        }

        // 11 开窗入口：空手拒绝；假玩家无连接时安全返回 false
        check("空物品开窗被拒", !MoonlightBoxOpener.open(fake, ItemStack.EMPTY), "empty stack");

        fake.discard();
    }

    private static void check(String label, boolean ok, String detail) {
        if (!ok) {
            failures++;
        }
        BottleCapMod.LOGGER.info("[boxtest] {} {}", ok ? "PASS" : "FAIL", label + " (" + detail + ")");
    }
}
