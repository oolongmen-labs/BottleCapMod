package com.oolongmen.bottlecapmod.net;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import net.fabricmc.fabric.api.networking.v1.FabricPacket;
import net.fabricmc.fabric.api.networking.v1.PacketSender;
import net.fabricmc.fabric.api.networking.v1.PacketType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;

/**
 * 客户端 → 服务端的"蓄力弹射"包。
 *
 * 为什么需要自定义包：原版没有任何"按住右键某个实体"的持续状态。
 * Entity#interact 是一次性调用，Item#use 那套又只能由手持物品驱动，
 * 空手和持剑时根本没有东西能驱动它。所以蓄力只能在客户端本地计时，
 * 松手时把力度发上来，服务端只做校验和执行。
 */
public record BottleCapThrowPayload(int entityId, float power) implements FabricPacket {

    public static final ResourceLocation ID =
            new ResourceLocation("bottlecapmod", "throw_bottle_cap");

    public static final PacketType<BottleCapThrowPayload> TYPE =
            PacketType.create(ID, BottleCapThrowPayload::read);

    public static BottleCapThrowPayload read(FriendlyByteBuf buf) {
        return new BottleCapThrowPayload(buf.readVarInt(), buf.readFloat());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeFloat(this.power);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void registerServerReceiver() {
        ServerPlayNetworking.registerGlobalReceiver(TYPE, BottleCapThrowPayload::handle);
    }

    private static void handle(BottleCapThrowPayload payload, ServerPlayer sender, PacketSender responseSender) {
        MinecraftServer server = sender.server;
        server.execute(() -> apply(server, sender, payload));
    }

    private static void apply(MinecraftServer server, ServerPlayer sender, BottleCapThrowPayload payload) {
        if (!(sender.level() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(sender.getUUID());
        if (player == null) {
            return;
        }
        if (!(level.getEntity(payload.entityId) instanceof BottleCapEntity cap) || !cap.isPlaced()) {
            return;
        }
        if (cap.position().distanceToSqr(player.position()) > 36.0D) {
            // 6 格之外：直接丢弃，防止远距离乱弹
            return;
        }
        if (!(0.0F <= payload.power() && payload.power() <= 1.0F)) {
            return;
        }

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        boolean weaponThrow = main.is(ItemTags.SWORDS) || off.is(ItemTags.SWORDS);

        cap.launch(player, payload.power(), weaponThrow);
    }
}
