package com.oolongmen.bottlecapmod.client;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import com.oolongmen.bottlecapmod.net.BottleCapThrowPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.EntityHitResult;

/**
 * 客户端蓄力计时。
 *
 * 原版没有"按住右键某个实体"的状态，所以进度只能自己记：
 * 每 tick 看右键是否按住、准星是否指着一个放着的瓶盖，按住就累计，
 * 松手时把 0..1 的力度打包发给服务端。
 *
 * 进度是来回摆的三角波（和马的跳跃条一样）：0 → 1 用 20 tick，
 * 1 → 0 再用 20 tick，玩家自己挑时机松手。
 */
public final class BottleCapClientCharge {

    /** 三角波单程长度（tick）。 */
    private static final int HALF_PERIOD = 20;

    private static boolean charging;
    private static int ticks;
    private static int targetId = -1;

    private BottleCapClientCharge() {
    }

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(BottleCapClientCharge::tick);
    }

    private static void tick(Minecraft client) {
        if (client.player == null || client.level == null) {
            reset();
            return;
        }

        boolean holding = client.options.keyUse.isDown() && client.screen == null;

        if (holding) {
            if (charging) {
                ticks++;
            } else {
                BottleCapEntity target = aimedCap(client);
                if (target != null && target.isPlaced()) {
                    charging = true;
                    ticks = 0;
                    targetId = target.getId();
                }
            }
            return;
        }

        if (!charging) {
            return;
        }

        // 松手：确认目标还在、还是放置状态，再发包
        if (targetId != -1 && client.level.getEntity(targetId) instanceof BottleCapEntity cap && cap.isPlaced()) {
            ClientPlayNetworking.send(new BottleCapThrowPayload(targetId, power()));
        }
        reset();
    }

    private static BottleCapEntity aimedCap(Minecraft client) {
        if (client.hitResult instanceof EntityHitResult hit
                && hit.getEntity() instanceof BottleCapEntity cap) {
            return cap;
        }
        return null;
    }

    private static void reset() {
        charging = false;
        ticks = 0;
        targetId = -1;
    }

    public static boolean isCharging() {
        return charging;
    }

    /** 当前进度，0..1。 */
    public static float power() {
        int t = ticks % (HALF_PERIOD * 2);
        return t <= HALF_PERIOD
                ? t / (float) HALF_PERIOD
                : 1.0F - (t - HALF_PERIOD) / (float) HALF_PERIOD;
    }
}
