package com.oolongmen.bottlecapmod.net;

import com.oolongmen.bottlecapmod.BottleCapMod;
import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import com.oolongmen.bottlecapmod.menu.MoonlightBoxOpener;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 客户端 → 服务端的"打开手上的月光宝盒"请求。
 *
 * <p>玩家按 E 时客户端只表达"我想开盒子"这个意图，不带任何物品数据：
 * 打开哪个盒子、容量多少、里面有什么，全部由服务端从玩家手持物品自己读。
 * 这样客户端就算被改，也只能开自己手里真实存在的盒子。
 */
public record OpenMoonlightBoxPayload() implements FabricPacket {

    public static final PacketType<OpenMoonlightBoxPayload> TYPE =
            PacketType.create(BottleCapMod.id("open_moonlight_box"), buf -> new OpenMoonlightBoxPayload());

    @Override
    public void write(FriendlyByteBuf buf) {
        // 无字段
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void registerServerReceiver() {
        ServerPlayNetworking.registerGlobalReceiver(TYPE, OpenMoonlightBoxPayload::handle);
    }

    private static void handle(OpenMoonlightBoxPayload payload, ServerPlayer sender, PacketSender responseSender) {
        MinecraftServer server = sender.server;
        server.execute(() -> apply(sender));
    }

    private static void apply(ServerPlayer player) {
        // 已经有别的容器开着（箱子、熔炉…）就不抢，避免把对方的界面顶掉。
        if (player.containerMenu != player.inventoryMenu) {
            BottleCapMod.LOGGER.debug("[box] 忽略开盒请求：玩家已有容器打开");
            return;
        }
        ItemStack box = held(player);
        if (box == null) {
            BottleCapMod.LOGGER.info("[box] 拒绝开盒请求：{} 手上没有月光宝盒", player.getName().getString());
            return;
        }
        MoonlightBoxOpener.open(player, box);
        BottleCapMod.LOGGER.info("[box] {} 打开月光宝盒：容量 {}，{} 枚",
                player.getName().getString(), MoonlightBoxItem.capacity(box), MoonlightBoxItem.size(box));
    }

    private static ItemStack held(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof MoonlightBoxItem) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof MoonlightBoxItem) {
            return off;
        }
        return null;
    }
}
