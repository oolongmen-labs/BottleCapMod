package com.oolongmen.bottlecapmod.menu;

import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import com.oolongmen.bottlecapmod.item.MoonlightBoxStorage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;

/** 打开月光宝盒界面：玩家按 E 和 /bottlecap box open 走同一条路。 */
public final class MoonlightBoxOpener {

    private MoonlightBoxOpener() {
    }

    public static boolean open(ServerPlayer player, ItemStack box) {
        if (box.isEmpty() || !(box.getItem() instanceof MoonlightBoxItem)) {
            return false;
        }
        if (player.connection == null) {
            // 服务端自检用的假玩家没有连接，开不了窗；返回 false 让调用方知道没开成。
            return false;
        }
        player.openMenu(new SimpleMenuProvider(
                (syncId, inventory, p) -> new MoonlightBoxMenu(syncId, inventory, new MoonlightBoxStorage(box)),
                Component.translatable("container.bottlecapmod.moonlight_box")));
        return true;
    }
}
