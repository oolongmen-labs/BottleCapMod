package com.oolongmen.bottlecapmod.client;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * 瓶盖实体的渲染：直接把物品模型画出来。
 * 放着的时候平躺在地上，飞的时候自转，一眼能看出状态。
 */
public class BottleCapEntityRenderer extends EntityRenderer<BottleCapEntity> {

    private final ItemRenderer itemRenderer;

    public BottleCapEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(BottleCapEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        ItemStack stack = entity.getStack();
        if (stack.isEmpty()) {
            return;
        }

        poseStack.pushPose();
        if (entity.isPlaced()) {
            poseStack.translate(0.0D, 0.03D, 0.0D);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
        } else {
            float spin = (entity.tickCount + partialTick) * 22.0F;
            poseStack.translate(0.0D, 0.18D, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees(spin));
            poseStack.mulPose(Axis.XP.rotationDegrees(35.0F));
        }
        poseStack.scale(0.5F, 0.5F, 0.5F);

        this.itemRenderer.renderStatic(stack, ItemDisplayContext.GROUND, packedLight,
                OverlayTexture.NO_OVERLAY, poseStack, buffer, entity.level(), entity.getId());

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(BottleCapEntity entity) {
        return null;
    }
}
