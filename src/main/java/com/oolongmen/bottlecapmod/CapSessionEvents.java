package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * 玩家会话相关的瓶盖处理。
 *
 * <p>玩家下线时，**他放置的**所有瓶盖一起消失。
 *
 * <p>判断依据是放置者而不是弹射者：别人把你的瓶盖弹飞之后退出游戏，不应该连累你的瓶盖；
 * 你自己退出，那就把你放下的（包括别人正在弹的）一起收走。
 */
public final class CapSessionEvents {

    private CapSessionEvents() {
    }

    public static void register() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            UUID id = handler.getPlayer().getUUID();
            for (ServerLevel level : server.getAllLevels()) {
                for (Entity entity : level.getAllEntities()) {
                    if (entity instanceof BottleCapEntity cap
                            && id.equals(cap.placerUuid())) {
                        cap.discard();
                    }
                }
            }
        });
    }
}
