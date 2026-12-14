package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.UUID;

/**
 * 玩家会话相关的瓶盖处理。
 *
 * <p>玩家下线时，他弹出去、还在飞的瓶盖一起消失——否则他退了服，瓶盖还在世界里穿墙乱撞、
 * 甚至替他打人。已经落地静止的瓶盖不受影响（那是他放下的东西，不是飞行物）。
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
                            && id.equals(cap.launcherUuid())
                            && cap.isInMotion()) {
                        cap.discard();
                    }
                }
            }
        });
    }
}
