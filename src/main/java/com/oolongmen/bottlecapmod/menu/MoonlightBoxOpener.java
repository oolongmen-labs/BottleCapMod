package com.oolongmen.bottlecapmod.menu;

import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import com.oolongmen.bottlecapmod.item.MoonlightBoxStorage;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;

/** 打开月光宝盒界面：玩家按键和 /bcbox open 走同一条路。 */
public final class MoonlightBoxOpener {

    private MoonlightBoxOpener() {
    }

    public static boolean open(ServerPlayer player, ItemStack box) {
        if (box.isEmpty() || !(box.getItem() instanceof MoonlightBoxItem)) {
            return false;
        }
        player.openMenu(new SimpleMenuProvider(
                (syncId, inventory, p) -> new MoonlightBoxMenu(syncId, inventory, new MoonlightBoxStorage(box)),
                Component.translatable("container.bottlecapmod.moonlight_box")));
        return true;
    }
}
