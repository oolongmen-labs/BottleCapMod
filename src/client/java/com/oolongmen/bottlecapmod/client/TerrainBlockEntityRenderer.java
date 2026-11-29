package com.oolongmen.bottlecapmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.oolongmen.bottlecapmod.terrain.TerrainBlockEntity;
import com.oolongmen.bottlecapmod.terrain.TerrainPart;
import com.oolongmen.bottlecapmod.terrain.TerrainType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.EnumMap;
import java.util.Map;

/**
 * 场地地形的渲染：方块本体不可见，每个零件画成一个带贴图的立方体。
 *
 * 不走方块模型系统（模型不随数据变化，一个 state 只能有一个模型），
 * 直接在 BER 里按零件的格内坐标手绘 6 个面。
 */
public class TerrainBlockEntityRenderer implements BlockEntityRenderer<TerrainBlockEntity> {

    private final Map<TerrainType, TextureAtlasSprite> sprites = new EnumMap<>(TerrainType.class);

    public TerrainBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(TerrainBlockEntity entity, float tickDelta, PoseStack poseStack,
                       MultiBufferSource buffers, int packedLight, int packedOverlay) {
        if (entity.parts().isEmpty()) {
            return;
        }

        Level level = entity.getLevel();
        int light = level != null
                ? LevelRenderer.getLightColor(level, entity.getBlockPos())
                : packedLight;

        VertexConsumer consumer = buffers.getBuffer(
                RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS));

        for (TerrainPart part : entity.parts()) {
            TerrainType type = TerrainType.byId(part.type());
            if (type == null) {
                continue;
            }
            TextureAtlasSprite sprite = sprites.computeIfAbsent(type, key ->
                    Minecraft.getInstance()
                            .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                            .apply(key.blockTexture()));
            renderBox(poseStack, consumer, part.localBox(), sprite, light, packedOverlay);
        }
    }

    private static void renderBox(PoseStack poseStack, VertexConsumer consumer, AABB box,
                                  TextureAtlasSprite sprite, int light, int overlay) {
        Matrix4f matrix = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();

        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

        // 顶面 +Y
        face(consumer, matrix, normal, light, overlay, u0, v0, u1, v1, 0, 1, 0,
                x0, y1, z1, x0, y1, z0, x1, y1, z0, x1, y1, z1);
        // 底面 -Y
        face(consumer, matrix, normal, light, overlay, u0, v0, u1, v1, 0, -1, 0,
                x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
        // 北面 -Z
        face(consumer, matrix, normal, light, overlay, u0, v0, u1, v1, 0, 0, -1,
                x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
        // 南面 +Z
        face(consumer, matrix, normal, light, overlay, u0, v0, u1, v1, 0, 0, 1,
                x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        // 西面 -X
        face(consumer, matrix, normal, light, overlay, u0, v0, u1, v1, -1, 0, 0,
                x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        // 东面 +X
        face(consumer, matrix, normal, light, overlay, u0, v0, u1, v1, 1, 0, 0,
                x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
    }

    /** 四个角按顺序给出，UV 固定映射到整张贴图。 */
    private static void face(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                             int light, int overlay, float u0, float v0, float u1, float v1,
                             float nx, float ny, float nz,
                             float ax, float ay, float az,
                             float bx, float by, float bz,
                             float cx, float cy, float cz,
                             float dx, float dy, float dz) {
        vertex(consumer, matrix, normal, ax, ay, az, u0, v0, nx, ny, nz, light, overlay);
        vertex(consumer, matrix, normal, bx, by, bz, u0, v1, nx, ny, nz, light, overlay);
        vertex(consumer, matrix, normal, cx, cy, cz, u1, v1, nx, ny, nz, light, overlay);
        vertex(consumer, matrix, normal, dx, dy, dz, u1, v0, nx, ny, nz, light, overlay);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int light, int overlay) {
        consumer.vertex(matrix, x, y, z)
                .color(255, 255, 255, 255)
                .uv(u, v)
                .overlayCoords(overlay)
                .uv2(light)
                .normal(normal, nx, ny, nz)
                .endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(TerrainBlockEntity entity) {
        return false;
    }

    @Override
    public int getViewDistance() {
        return 64;
    }
}
