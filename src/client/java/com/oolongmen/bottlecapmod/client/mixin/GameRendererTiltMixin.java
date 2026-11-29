package com.oolongmen.bottlecapmod.client.mixin;

import com.oolongmen.bottlecapmod.client.BottleCapClientCharge;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 蓄力时把整个画面绕视线方向滚一点，做出"人往一侧歪"的手感。
 *
 * 注入点选在 renderLevel 调用 bobView 之后 —— 此时相机旋转已经叠好、
 * 世界还没开始画，在这一步绕 Z 轴补一个 roll 最省事，也不用碰相机本身。
 * 只在客户端生效，别人看到你的镜头仍然是正的。
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererTiltMixin {

    @Inject(method = "renderLevel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V",
                    shift = At.Shift.AFTER,
                    ordinal = 0))
    private void bottlecapmod$tiltView(float partialTicks, long finishTimeNanos,
                                       PoseStack poseStack, CallbackInfo ci) {
        float tilt = BottleCapClientCharge.tilt();
        if (tilt != 0.0F) {
            poseStack.mulPose(Axis.ZP.rotationDegrees(tilt * 12.0F));
        }
    }
}
