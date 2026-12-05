package com.oolongmen.bottlecapmod.client;

import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import com.oolongmen.bottlecapmod.net.OpenMoonlightBoxPayload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 手持月光宝盒时，把 E（原版"打开物品栏"键）改成"打开盒子界面"。
 *
 * <p>时机很关键：{@code Minecraft.tick()} 里先触发 Fabric 的 START_CLIENT_TICK，之后才调
 * {@code handleKeybinds()} 处理 keyInventory。所以在 START 阶段把这次点击 consume 掉，
 * 原版就不会再弹物品栏。
 *
 * <p>注意顺序：必须先判断手持物再 consumeClick()。反过来写的话，玩家没拿盒子时
 * 这次点击也会被吃掉，原版的 consumeClick() 拿到空，物品栏就永远打不开。
 *
 * <p>没人能保证事件顺序永远不变，所以 END 阶段留了一道兜底：如果这一 tick 真的被原版
 * 抢先打开了物品栏，就把它关掉，服务端随后发来的 OpenScreen 会把盒子界面顶上来。
 */
public final class MoonlightBoxClientKeys {

    private static boolean requestedThisTick;

    private MoonlightBoxClientKeys() {
    }

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            requestedThisTick = false;
            if (client.screen != null || client.player == null) {
                return;
            }
            if (!holdsBox(client.player)) {
                // 手上没有盒子就完全不碰按键状态，E 必须留给原版开物品栏。
                return;
            }
            if (!client.options.keyInventory.consumeClick()) {
                return;
            }
            requestedThisTick = true;
            ClientPlayNetworking.send(new OpenMoonlightBoxPayload());
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!requestedThisTick) {
                return;
            }
            requestedThisTick = false;
            if (client.screen instanceof InventoryScreen) {
                // 原版抢先打开了物品栏：关掉，等服务端的 OpenScreen 把盒子界面接上。
                client.setScreen(null);
            }
        });
    }

    /** 主手或副手拿着月光宝盒。 */
    public static boolean holdsBox(Player player) {
        return holds(player.getMainHandItem()) || holds(player.getOffhandItem());
    }

    private static boolean holds(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof MoonlightBoxItem;
    }
}
