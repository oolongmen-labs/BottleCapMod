package com.oolongmen.bottlecapmod.net;

import com.oolongmen.bottlecapmod.ModEntities;
import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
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
import net.minecraft.world.phys.Vec3;

/**
 * 客户端 → 服务端的"副手对空弹射"包。
 *
 * 场景：副手拿着瓶盖、准星对着空气，按住右键蓄力后松手，
 * 把手里这枚直接发射出去（不是放到地上再弹）。
 *
 * 服务端在这里做真正的生成与消耗：扣副手 1 枚、生成一个 FLYING 实体、
 * 继承那枚瓶盖的耐久值。主手持剑时按武器弹射处理。
 */
public record BottleCapHandThrowPayload(float power, float tilt) implements FabricPacket {

    public static final ResourceLocation ID =
            new ResourceLocation("bottlecapmod", "throw_from_hand");

    public static final PacketType<BottleCapHandThrowPayload> TYPE =
            PacketType.create(ID, BottleCapHandThrowPayload::read);

    public static BottleCapHandThrowPayload read(FriendlyByteBuf buf) {
        return new BottleCapHandThrowPayload(buf.readFloat(), buf.readFloat());
    }

    @Override
    public void write(FriendlyByteBuf buf) {
        buf.writeFloat(this.power);
        buf.writeFloat(this.tilt);
    }

    @Override
    public PacketType<?> getType() {
        return TYPE;
    }

    public static void registerServerReceiver() {
        ServerPlayNetworking.registerGlobalReceiver(TYPE, BottleCapHandThrowPayload::handle);
    }

    private static void handle(BottleCapHandThrowPayload payload, ServerPlayer sender, PacketSender responseSender) {
        MinecraftServer server = sender.server;
        server.execute(() -> apply(server, sender, payload));
    }

    private static void apply(MinecraftServer server, ServerPlayer sender, BottleCapHandThrowPayload payload) {
        if (!(sender.level() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer player = server.getPlayerList().getPlayer(sender.getUUID());
        if (player == null || !player.isAlive()) {
            return;
        }
        if (payload.power() < 0.0F || payload.power() > 1.0F) {
            return;
        }

        ItemStack offhand = player.getOffhandItem();
        if (!(offhand.getItem() instanceof BottleCapItem)) {
            return;
        }

        ItemStack toThrow = offhand.copyWithCount(1);

        BottleCapEntity cap = new BottleCapEntity(ModEntities.BOTTLE_CAP, level);
        cap.setStack(toThrow);
        Vec3 spawn = player.getEyePosition().add(player.getViewVector(1.0F).scale(0.35D));
        cap.setPos(spawn);
        cap.setPlacer(player.getUUID());// 手里扔出去的也算他放的，之后只有他能打成掉落物

        // 「永存」锁定的瓶盖仍然可以弹，但不能当武器弹
        boolean weaponThrow = (player.getMainHandItem().is(ItemTags.SWORDS) || offhand.is(ItemTags.SWORDS))
                && com.oolongmen.bottlecapmod.enchant.Everlasting.allowsWeaponThrow(toThrow);

        // 空中弹射没有点击高度，按包围盒中线处理，不给额外抬升
        cap.setSwordBonus(BottleCapEntity.swordBonusOf(player));
        cap.launch(player, payload.power(), weaponThrow, 0.5F,
                Math.max(-1.0F, Math.min(1.0F, payload.tilt())));

        player.getOffhandItem().shrink(1);
        level.addFreshEntity(cap);
    }
}
