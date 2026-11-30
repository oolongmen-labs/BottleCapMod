package com.oolongmen.bottlecapmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * 瓶盖实体的渲染：一枚矮圆柱（八棱柱近似），直径 0.5 格、高 0.25 格 —— 正好是直径的一半，
 * 所以从侧面看有厚度，不再是一张纸。
 *
 * 之前是把物品贴图当平面四边形画（ItemRenderer + 0.5 缩放），平放时还凑合，
 * 一旦飞行自转就露馅。现在自己铺几何：
 *
 *   顶面 / 底面 —— 该瓶盖的物品贴图，UV 按位置映射，看上去就是圆盖的正反两面；
 *   侧面       —— 同一张贴图里横穿圆盘中部的一条横带，所以侧面色调跟着材质走，
 *                 不必为 23 种材质各画一套侧面图。
 *
 * 贴图从方块图集里取（1.19.3 之后物品贴图与方块贴图合并进同一个图集）。
 */
public class BottleCapEntityRenderer extends EntityRenderer<BottleCapEntity> {

    /** 棱数：8 条边在 0.5 格的尺寸下已经看不出棱角。 */
    private static final int SIDES = 8;
    /** 底面半径（格）。 */
    private static final float RADIUS = 0.25F;
    /** 高度（格）：等于半径，也就是直径的一半。 */
    private static final float HEIGHT = RADIUS;
    /** 贴图里圆盘的 1 像素边距（23 张瓶盖贴图的 alpha 包围盒都是 1..15）。 */
    private static final float UV_MARGIN = 1.0F / 16.0F;
    /** 侧面取样用的横向条带（贴图行区间，单位像素）。 */
    private static final float BAND_FROM = 6.0F;
    private static final float BAND_TO = 10.0F;

    private final Map<ResourceLocation, TextureAtlasSprite> sprites = new HashMap<>();

    public BottleCapEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(BottleCapEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        ItemStack stack = entity.getStack();
        if (stack.isEmpty()) {
            return;
        }
        TextureAtlasSprite sprite = spriteFor(stack);
        if (sprite == null) {
            return;
        }

        poseStack.pushPose();
        if (entity.isPlaced()) {
            // 平躺在地上，抬起 0.01 避免和地面 z-fighting
            poseStack.translate(0.0D, 0.01D, 0.0D);
        } else {
            // 飞行中：绕自身中心自转 + 固定倾角，一眼能看出是立体的
            poseStack.translate(0.0D, 0.18D + HEIGHT * 0.5D, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partialTick) * 22.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(35.0F));
            poseStack.translate(0.0D, -HEIGHT * 0.5D, 0.0D);
        }

        VertexConsumer consumer = buffer.getBuffer(
                RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        prism(consumer, poseStack.last().pose(), poseStack.last().normal(), sprite, packedLight);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    /** 物品贴图在图集里的名字：命名空间不变，路径前加 item/。 */
    private TextureAtlasSprite spriteFor(ItemStack stack) {
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        ResourceLocation texture = new ResourceLocation(itemId.getNamespace(), "item/" + itemId.getPath());
        return this.sprites.computeIfAbsent(texture, key -> Minecraft.getInstance()
                .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(key));
    }

    /** 画八棱柱：上下两个扇形 + 8 个侧面。 */
    private static void prism(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                              TextureAtlasSprite sprite, int light) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float uSpan = (u1 - u0) * (1.0F - 2.0F * UV_MARGIN);
        float vSpan = (v1 - v0) * (1.0F - 2.0F * UV_MARGIN);
        float uBase = u0 + (u1 - u0) * UV_MARGIN;
        float vBase = v0 + (v1 - v0) * UV_MARGIN;

        float[] xs = new float[SIDES];
        float[] zs = new float[SIDES];
        float[] nx = new float[SIDES];
        float[] nz = new float[SIDES];
        for (int i = 0; i < SIDES; i++) {
            // 22.5° 起算：8 个平面正对东南西北与四个斜向
            double angle = Math.toRadians(22.5D + i * (360.0D / SIDES));
            xs[i] = (float) (RADIUS * Math.cos(angle));
            zs[i] = (float) (RADIUS * Math.sin(angle));
            nx[i] = (float) Math.cos(angle);
            nz[i] = (float) Math.sin(angle);
        }

        float centerU = uBase + uSpan * 0.5F;
        float centerV = vBase + vSpan * 0.5F;

        // 底面：压暗
        for (int i = 0; i < SIDES; i++) {
            int j = (i + 1) % SIDES;
            triangle(consumer, matrix, normal, light, 0.55F, 0.0F, -1.0F, 0.0F,
                    0.0F, 0.0F, 0.0F, centerU, centerV,
                    xs[j], 0.0F, zs[j], uOf(xs[j], uBase, uSpan), vOf(zs[j], vBase, vSpan),
                    xs[i], 0.0F, zs[i], uOf(xs[i], uBase, uSpan), vOf(zs[i], vBase, vSpan));
        }

        // 顶面：圆盖图案
        for (int i = 0; i < SIDES; i++) {
            int j = (i + 1) % SIDES;
            triangle(consumer, matrix, normal, light, 1.0F, 0.0F, 1.0F, 0.0F,
                    0.0F, HEIGHT, 0.0F, centerU, centerV,
                    xs[i], HEIGHT, zs[i], uOf(xs[i], uBase, uSpan), vOf(zs[i], vBase, vSpan),
                    xs[j], HEIGHT, zs[j], uOf(xs[j], uBase, uSpan), vOf(zs[j], vBase, vSpan));
        }

        // 侧面：贴图中间的一条横带绕一圈，颜色随材质
        float bandV0 = v0 + (v1 - v0) * (BAND_FROM / 16.0F);
        float bandV1 = v0 + (v1 - v0) * (BAND_TO / 16.0F);
        for (int i = 0; i < SIDES; i++) {
            int j = (i + 1) % SIDES;
            float shade = 0.86F + 0.10F * nz[i] + 0.04F * nx[i];
            float ua = u0 + (u1 - u0) * (i / (float) SIDES);
            float ub = u0 + (u1 - u0) * ((i + 1) / (float) SIDES);

            vertex(consumer, matrix, normal, xs[i], 0.0F, zs[i], ua, bandV1,
                    nx[i], 0.0F, nz[i], light, shade);
            vertex(consumer, matrix, normal, xs[j], 0.0F, zs[j], ub, bandV1,
                    nx[i], 0.0F, nz[i], light, shade);
            vertex(consumer, matrix, normal, xs[j], HEIGHT, zs[j], ub, bandV0,
                    nx[i], 0.0F, nz[i], light, shade);
            vertex(consumer, matrix, normal, xs[i], HEIGHT, zs[i], ua, bandV0,
                    nx[i], 0.0F, nz[i], light, shade);
        }
    }

    private static float uOf(float x, float uBase, float uSpan) {
        return uBase + uSpan * (x + RADIUS) / (2.0F * RADIUS);
    }

    private static float vOf(float z, float vBase, float vSpan) {
        return vBase + vSpan * (z + RADIUS) / (2.0F * RADIUS);
    }

    private static void triangle(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                                 int light, float shade, float nX, float nY, float nZ,
                                 float ax, float ay, float az, float au, float av,
                                 float bx, float by, float bz, float bu, float bv,
                                 float cx, float cy, float cz, float cu, float cv) {
        vertex(consumer, matrix, normal, ax, ay, az, au, av, nX, nY, nZ, light, shade);
        vertex(consumer, matrix, normal, bx, by, bz, bu, bv, nX, nY, nZ, light, shade);
        vertex(consumer, matrix, normal, cx, cy, cz, cu, cv, nX, nY, nZ, light, shade);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int light, float shade) {
        consumer.vertex(matrix, x, y, z)
                .color(shade, shade, shade, 1.0F)
                .uv(u, v)
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(light)
                .normal(normal, nx, ny, nz)
                .endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(BottleCapEntity entity) {
        // 没走原版"绑定一张贴图"的路径，几何是自己铺的
        return null;
    }
}
