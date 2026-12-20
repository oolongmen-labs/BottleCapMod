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
 * 客户端 → 服务端的"弹射地上瓶盖"包。
 *
 * 为什么需要自定义包：原版没有任何"按住右键某个实体"的持续状态。
 * Entity#interact 是一次性调用，Item#use 那套又只能由手持物品驱动，
 * 空手和持剑时根本没有东西能驱动它。所以蓄力只能在客户端本地计时，
 * 松手时把力度发上来，服务端只做校验和执行。
 *
 * hitY        客户端按下时准星在瓶盖包围盒里的相对高度，决定起飞高度
 * dirX / dirZ 点击点相对瓶盖中心的水平方向（台球式：中心 − 点击点，已归一化），决定飞行方向
 * tilt        蓄力期间按左右方向键积累的倾斜量，决定飞行时的侧向偏移
 */
public record BottleCapThrowPayload(int entityId, float power, float hitY,
                                    float dirX, float dirZ, float tilt) implements FabricPacket {

    public static final ResourceLocation ID =
            new ResourceLocation("bottlecapmod", "throw_bottle_cap");

    public static final PacketType<BottleCapThrowPayload> TYPE =
            PacketType.create(ID, BottleCapThrowPayload::read);

    public static BottleCapThrowPayload read(FriendlyByteBuf buf) {
        return new BottleCapThrowPayload(buf.readVarInt(), buf.readFloat(),
                buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(this.entityId);
        buf.writeFloat(this.power);
        buf.writeFloat(this.hitY);
        buf.writeFloat(this.dirX);
        buf.writeFloat(this.dirZ);
        buf.writeFloat(this.tilt);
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
        // 放置态与飞行态都能弹：飞行中的瓶盖可以被再次击飞（包括迎面飞来的那种）。
        if (!(level.getEntity(payload.entityId()) instanceof BottleCapEntity cap)) {
            return;
        }
        if (cap.position().distanceToSqr(player.position()) > 36.0D) {
            // 6 格之外：直接丢弃，防止远距离乱弹
            return;
        }
        if (!inRange(payload.power()) || !inRange(payload.hitY()) || !inRange(payload.tilt())
                || !inUnit(payload.dirX()) || !inUnit(payload.dirZ())) {
            return;
        }

        // 带忠诚的瓶盖只让放置者弹
        if (!cap.acceptsLaunchFrom(player)) {
            return;
        }

        ItemStack main = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        // 「永存」锁定的瓶盖仍然可以弹，但不能当武器弹（不给伤害）
        boolean weaponThrow = (main.is(ItemTags.SWORDS) || off.is(ItemTags.SWORDS))
                && com.oolongmen.bottlecapmod.enchant.Everlasting.allowsWeaponThrow(cap.getStack());

        cap.setSwordBonus(BottleCapEntity.swordBonusOf(player));
        cap.launchFromClick(player, payload.power(), weaponThrow,
                payload.hitY(), payload.dirX(), payload.dirZ(), payload.tilt());
    }

    private static boolean inRange(float value) {
        return value >= 0.0F && value <= 1.0F;
    }

    /** 方向分量允许 -1..1；服务端会自己归一化，所以不必校验模长。 */
    private static boolean inUnit(float value) {
        return value >= -1.0F && value <= 1.0F;
    }
}
