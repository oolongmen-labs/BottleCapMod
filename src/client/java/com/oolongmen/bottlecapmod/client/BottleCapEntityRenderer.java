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
 * 瓶盖实体的渲染：一个长方体，长 0.2 格、宽 0.2 格、高 0.1 格（高 = 长的一半）。
 *
 * 之前是直径 0.5、高 0.25 的八棱柱；现在整体缩到一半，并且把八棱柱换成真正的六面体，
 * 飞行自转时能看到清楚的棱边。
 *
 *   顶面 / 底面 —— 该瓶盖的物品贴图，UV 按位置映射，看上去就是盖的正反两面；
 *   四个侧面   —— 同一张贴图里横穿中部的一条横带，所以侧面色调跟着材质走，
 *                 不必为 23 种材质各画一套侧面图。
 *
 * 贴图从方块图集里取（1.19.3 之后物品贴图与方块贴图合并进同一个图集）。
 */
public class BottleCapEntityRenderer extends EntityRenderer<BottleCapEntity> {

    /** 长（X 向）的一半，格。 */
    private static final float HALF_LENGTH = 0.1F;
    /** 宽（Z 向）的一半，格。 */
    private static final float HALF_WIDTH = 0.1F;
    /** 高（Y 向），格：等于长的一半。 */
    private static final float HEIGHT = 0.1F;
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
        if (!entity.isInMotion()) {
            // 静止（速度为零）：平躺在地上，抬起 0.01 避免和地面 z-fighting
            poseStack.translate(0.0D, 0.01D, 0.0D);
        } else {
            // 有速度：绕自身中心自转 + 固定倾角，一眼能看出是立体的
            poseStack.translate(0.0D, 0.18D + HEIGHT * 0.5D, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees((entity.tickCount + partialTick) * 22.0F));
            poseStack.mulPose(Axis.XP.rotationDegrees(35.0F));
            poseStack.translate(0.0D, -HEIGHT * 0.5D, 0.0D);
        }

        VertexConsumer consumer = buffer.getBuffer(
                RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));
        cuboid(consumer, poseStack.last().pose(), poseStack.last().normal(), sprite, packedLight);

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

    /** 画长方体：上下两个面 + 四个侧面，共 6 个四边形。 */
    private static void cuboid(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                               TextureAtlasSprite sprite, int light) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float uSpan = (u1 - u0) * (1.0F - 2.0F * UV_MARGIN);
        float vSpan = (v1 - v0) * (1.0F - 2.0F * UV_MARGIN);
        float uBase = u0 + (u1 - u0) * UV_MARGIN;
        float vBase = v0 + (v1 - v0) * UV_MARGIN;

        float x0 = -HALF_LENGTH;
        float x1 = HALF_LENGTH;
        float z0 = -HALF_WIDTH;
        float z1 = HALF_WIDTH;

        // ---- 底面：压暗
        quad(consumer, matrix, normal, light, 0.55F, 0.0F, -1.0F, 0.0F,
                x0, 0.0F, z0, uOf(x0, uBase, uSpan), vOf(z0, vBase, vSpan),
                x1, 0.0F, z0, uOf(x1, uBase, uSpan), vOf(z0, vBase, vSpan),
                x1, 0.0F, z1, uOf(x1, uBase, uSpan), vOf(z1, vBase, vSpan),
                x0, 0.0F, z1, uOf(x0, uBase, uSpan), vOf(z1, vBase, vSpan));

        // ---- 顶面：盖的图案
        quad(consumer, matrix, normal, light, 1.0F, 0.0F, 1.0F, 0.0F,
                x0, HEIGHT, z1, uOf(x0, uBase, uSpan), vOf(z1, vBase, vSpan),
                x1, HEIGHT, z1, uOf(x1, uBase, uSpan), vOf(z1, vBase, vSpan),
                x1, HEIGHT, z0, uOf(x1, uBase, uSpan), vOf(z0, vBase, vSpan),
                x0, HEIGHT, z0, uOf(x0, uBase, uSpan), vOf(z0, vBase, vSpan));

        // ---- 四个侧面：贴图中间一条横带，颜色按朝向分档
        float bandV0 = v0 + (v1 - v0) * (BAND_FROM / 16.0F);
        float bandV1 = v0 + (v1 - v0) * (BAND_TO / 16.0F);

        // 北面（-Z）
        side(consumer, matrix, normal, light, 0.92F,
                x1, z0, x0, z0, 0.0F, -1.0F, bandV1, bandV0);
        // 南面（+Z）
        side(consumer, matrix, normal, light, 0.92F,
                x0, z1, x1, z1, 0.0F, 1.0F, bandV1, bandV0);
        // 西面（-X）
        side(consumer, matrix, normal, light, 0.86F,
                x0, z0, x0, z1, -1.0F, 0.0F, bandV1, bandV0);
        // 东面（+X）
        side(consumer, matrix, normal, light, 0.86F,
                x1, z1, x1, z0, 1.0F, 0.0F, bandV1, bandV0);
    }

    /** 一个竖直侧面：两条竖边 (ax,az)→(bx,bz)，从 y=0 到 y=HEIGHT。 */
    private static void side(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal, int light,
                             float shade, float ax, float az, float bx, float bz,
                             float nx, float nz, float vTop, float vBottom) {
        vertex(consumer, matrix, normal, ax, 0.0F, az, 0.0F, vTop, nx, 0.0F, nz, light, shade);
        vertex(consumer, matrix, normal, bx, 0.0F, bz, 1.0F, vTop, nx, 0.0F, nz, light, shade);
        vertex(consumer, matrix, normal, bx, HEIGHT, bz, 1.0F, vBottom, nx, 0.0F, nz, light, shade);
        vertex(consumer, matrix, normal, ax, HEIGHT, az, 0.0F, vBottom, nx, 0.0F, nz, light, shade);
    }

    private static float uOf(float x, float uBase, float uSpan) {
        return uBase + uSpan * (x + HALF_LENGTH) / (2.0F * HALF_LENGTH);
    }

    private static float vOf(float z, float vBase, float vSpan) {
        return vBase + vSpan * (z + HALF_WIDTH) / (2.0F * HALF_WIDTH);
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                             int light, float shade, float nX, float nY, float nZ,
                             float ax, float ay, float az, float au, float av,
                             float bx, float by, float bz, float bu, float bv,
                             float cx, float cy, float cz, float cu, float cv,
                             float dx, float dy, float dz, float du, float dv) {
        vertex(consumer, matrix, normal, ax, ay, az, au, av, nX, nY, nZ, light, shade);
        vertex(consumer, matrix, normal, bx, by, bz, bu, bv, nX, nY, nZ, light, shade);
        vertex(consumer, matrix, normal, cx, cy, cz, cu, cv, nX, nY, nZ, light, shade);
        vertex(consumer, matrix, normal, dx, dy, dz, du, dv, nX, nY, nZ, light, shade);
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
