package com.oolongmen.bottlecapmod.client;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.net.BottleCapHandThrowPayload;
import com.oolongmen.bottlecapmod.net.BottleCapThrowPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 客户端蓄力计时。
 *
 * 原版没有"按住右键某个实体"的状态，也没有"按住右键空放"的状态，
 * 所以进度只能自己记。两种起点共用同一套计时：
 *
 *   ENTITY —— 准星指着地上一个放置状态的瓶盖，松手弹它；
 *   HAND   —— 准星对着空气、副手拿着瓶盖，松手把手里那枚射出去。
 *
 * 进度是来回摆的三角波（和马的跳跃条一样）：0 → 1 用 20 tick，
 * 1 → 0 再用 20 tick，玩家自己挑时机松手。
 * 蓄力期间按 ← / → 会积累倾斜量，飞行时瓶盖朝倾斜一侧逐渐偏移。
 */
public final class BottleCapClientCharge {

    /** 三角波单程长度（tick）。 */
    private static final int HALF_PERIOD = 20;
    /** 按住一次方向键每 tick 增加的倾斜量。 */
    private static final float TILT_STEP = 0.08F;

    private enum Mode {
        NONE,
        ENTITY,
        HAND
    }

    private static boolean charging;
    /** 这一次按住右键是在放置瓶盖，整段按住都不蓄力（放置冷却）。 */
    private static boolean suppressPress;
    private static int ticks;
    private static Mode mode = Mode.NONE;
    private static int targetId = -1;
    private static float hitY = 0.5F;
    /** 台球式方向：中心 − 点击点，投影到水平面并归一化；0 表示退回视线方向。 */
    private static float dirX;
    private static float dirZ;
    private static float tilt;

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
        // 打开界面就当取消，避免开背包时把瓶盖甩出去
        if (client.screen != null) {
            reset();
            return;
        }

        if (client.options.keyUse.isDown()) {
            // 这一次按下用来放瓶盖：整段按住都不进入蓄力，松手也不会弹出去。
            if (suppressPress) {
                return;
            }
            if (charging) {
                ticks++;
                long window = client.getWindow().getWindow();
                if (InputConstants.isKeyDown(window, InputConstants.KEY_LEFT)) {
                    tilt -= TILT_STEP;
                }
                if (InputConstants.isKeyDown(window, InputConstants.KEY_RIGHT)) {
                    tilt += TILT_STEP;
                }
                tilt = Math.max(-1.0F, Math.min(1.0F, tilt));
            } else {
                begin(client);
            }
            return;
        }

        // 松开鼠标：放置冷却只对"那一次按下"有效，松手即解除。
        suppressPress = false;
        if (!charging) {
            return;
        }

        fire(client);
        reset();
    }

    private static void begin(Minecraft client) {
        if (client.hitResult instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof BottleCapEntity cap) {
            // 带忠诚的瓶盖别人弹不了：连蓄力条都不该搅动
            if (client.player != null && !cap.acceptsLaunchFrom(client.player)) {
                return;
            }
            mode = Mode.ENTITY;
            targetId = cap.getId();
            hitY = relativeY(entityHit, cap);
            double dx = entityHit.getLocation().x - cap.getX();
            double dz = entityHit.getLocation().z - cap.getZ();
            double len = Math.sqrt(dx * dx + dz * dz);
            if (len < 1.0E-4D) {
                // 正好点在中心正上方：高度方向没有水平分量，交给服务端按视线水平方向处理
                dirX = 0.0F;
                dirZ = 0.0F;
            } else {
                // 台球式：从点击点指向中心的水平方向
                dirX = (float) (-dx / len);
                dirZ = (float) (-dz / len);
            }
        } else if (pointsAtAir(client) && offhandCap(client) != null) {
            // 准星指着空气 → 往空中弹射；指着实心方块 → 交给 useOn 放置。
            mode = Mode.HAND;
            targetId = -1;
            hitY = 0.5F;
            dirX = 0.0F;
            dirZ = 0.0F;
        } else {
            return;
        }
        charging = true;
        ticks = 0;
        tilt = 0.0F;
    }

    /**
     * 放置瓶盖时由客户端调用：把这一次按住右键整段作废。
     *
     * 不这么做的话，刚放下的瓶盖正好生成在准星落点上，同一次点击会在下一 tick
     * 被当作"要弹射这个瓶盖"，松手就以最小功率把它射出去。
     */
    public static void suppressCurrentPress() {
        charging = false;
        ticks = 0;
        mode = Mode.NONE;
        targetId = -1;
        dirX = 0.0F;
        dirZ = 0.0F;
        tilt = 0.0F;
        suppressPress = true;
    }

    private static void fire(Minecraft client) {
        float power = power();
        if (mode == Mode.ENTITY) {
            if (targetId != -1
                    && client.level != null
                    && client.level.getEntity(targetId) instanceof BottleCapEntity cap) {
                ClientPlayNetworking.send(new BottleCapThrowPayload(
                        targetId, power, hitY, dirX, dirZ, tilt));
            }
        } else if (mode == Mode.HAND) {
            if (offhandCap(client) != null) {
                ClientPlayNetworking.send(new BottleCapHandThrowPayload(power, tilt));
            }
        }
    }

    /**
     * 准星是不是指着"空气"。
     *
     * 这就是 F3 里 targeted block 那一行：原版的 {@code Minecraft#hitResult}
     * 打到方块时是 BlockHitResult，什么都没打到是 MISS。这里把"打到的方块本身是空气"
     * 也算空气，这样站在草丛、水面前面也能正常往空中弹射。
     * 指向实心方块时返回 false，交给 {@code BottleCapItem#useOn} 去放置。
     */
    private static boolean pointsAtAir(Minecraft client) {
        if (client.hitResult == null || client.hitResult.getType() == HitResult.Type.MISS) {
            return true;
        }
        if (client.hitResult instanceof BlockHitResult blockHit && client.level != null) {
            BlockPos pos = blockHit.getBlockPos();
            return client.level.getBlockState(pos).isAir();
        }
        return false;
    }

    private static BottleCapItem offhandCap(Minecraft client) {
        if (client.player == null) {
            return null;
        }
        return client.player.getOffhandItem().getItem() instanceof BottleCapItem cap ? cap : null;
    }

    /** 按下瞬间命中的点在瓶盖包围盒里的相对高度：点下沿接近 0，点上沿接近 1。 */
    private static float relativeY(EntityHitResult hit, BottleCapEntity cap) {
        AABB box = cap.getBoundingBox();
        double height = box.maxY - box.minY;
        if (height <= 1.0E-4D) {
            return 0.5F;
        }
        double relative = (hit.getLocation().y - box.minY) / height;
        return (float) Math.max(0.0D, Math.min(1.0D, relative));
    }

    private static void reset() {
        charging = false;
        ticks = 0;
        mode = Mode.NONE;
        targetId = -1;
        hitY = 0.5F;
        dirX = 0.0F;
        dirZ = 0.0F;
        tilt = 0.0F;
    }

    public static boolean isCharging() {
        return charging;
    }

    /** 当前倾斜量，-1..1。相机 roll 和弹道偏移都读这个值。 */
    public static float tilt() {
        return charging ? tilt : 0.0F;
    }

    /** 当前进度，0..1。 */
    public static float power() {
        int t = ticks % (HALF_PERIOD * 2);
        return t <= HALF_PERIOD
                ? t / (float) HALF_PERIOD
                : 1.0F - (t - HALF_PERIOD) / (float) HALF_PERIOD;
    }
}
