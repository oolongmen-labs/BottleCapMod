package com.oolongmen.bottlecapmod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.oolongmen.bottlecapmod.BottleCapMod;
import com.oolongmen.bottlecapmod.terrain.TerrainBlockEntity;
import com.oolongmen.bottlecapmod.terrain.TerrainPart;
import com.oolongmen.bottlecapmod.terrain.TerrainType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * 场地地形的渲染：方块本体不可见，每个零件画成一个带贴图的立方体。
 *
 * 不走方块模型系统（模型不随数据变化，一个 state 只能有一个模型），
 * 直接在 BER 里按零件的格内坐标手绘 6 个面。
 *
 * 月光宝盒是个例外：它没有固定的"方块贴图"，顶面用该等级盒子的物品贴图（已经画好的 16×16 图标），
 * 四个侧面和底面用一张共用的明暗贴图，再乘上该等级的主色 —— 23 个等级共用一张侧面图，不用画 23 套。
 */
public class TerrainBlockEntityRenderer implements BlockEntityRenderer<TerrainBlockEntity> {

    /** 侧面贴图：只画明暗和边缘，颜色由顶点色乘上去。 */
    private static final ResourceLocation BOX_SIDE_TEXTURE = BottleCapMod.id("block/moonlight_box_side");

    /** 各等级盒子的主色，取自对应物品贴图的平均色，保证顶面与侧面是同一套配色。 */
    private static final Map<String, Integer> TIER_COLORS = new HashMap<>();

    static {
        TIER_COLORS.put("plastic", 0xBBBBBB);
        TIER_COLORS.put("cork", 0x9A7852);
        TIER_COLORS.put("gold", 0xC6AA45);
        TIER_COLORS.put("aluminum", 0xB4B7BB);
        TIER_COLORS.put("tin", 0xA8ADB0);
        TIER_COLORS.put("zinc", 0x949CA4);
        TIER_COLORS.put("copper", 0xB86B49);
        TIER_COLORS.put("silver", 0xBCBFC3);
        TIER_COLORS.put("resin", 0xAA6C2F);
        TIER_COLORS.put("lapis", 0x3959B4);
        TIER_COLORS.put("lead", 0x6D7581);
        TIER_COLORS.put("brass", 0xB49047);
        TIER_COLORS.put("amethyst", 0x9067B8);
        TIER_COLORS.put("bronze", 0xAA7846);
        TIER_COLORS.put("iron", 0xB4B4B4);
        TIER_COLORS.put("nickel", 0xAAAE9C);
        TIER_COLORS.put("obsidian", 0x39304C);
        TIER_COLORS.put("emerald", 0x34A65E);
        TIER_COLORS.put("glorynight", 0x7B6CC3);
        TIER_COLORS.put("uranium", 0x6FB86F);
        TIER_COLORS.put("steel", 0x858E97);
        TIER_COLORS.put("diamond", 0x56BBBB);
        TIER_COLORS.put("netherite", 0x5F524E);
    }

    private final Map<TerrainType, TextureAtlasSprite> sprites = new EnumMap<>(TerrainType.class);
    private final Map<String, TextureAtlasSprite> atlasSprites = new HashMap<>();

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
            if (type == TerrainType.MOONLIGHT_BOX) {
                renderMoonlightBox(poseStack, consumer, part, light, packedOverlay);
                continue;
            }
            TextureAtlasSprite sprite = sprites.computeIfAbsent(type, key ->
                    Minecraft.getInstance()
                            .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                            .apply(key.blockTexture()));
            renderBox(poseStack, consumer, part.localBox(), sprite, light, packedOverlay);
        }
    }

    /**
     * 月光宝盒：顶面用该等级的物品贴图（原色），四侧与底面用共用明暗图 × 等级主色。
     * 侧面按朝向给一点明暗差，让立体感出来。
     */
    private void renderMoonlightBox(PoseStack poseStack, VertexConsumer consumer, TerrainPart part,
                                    int light, int overlay) {
        String tier = tierOf(part);
        // 三级回退：本等级物品图 -> 塑料物品图 -> 共用侧面图。
        TextureAtlasSprite top = pick("item/moonlight_box_" + tier);
        if (top == null) {
            top = pick("item/moonlight_box_plastic");
        }
        TextureAtlasSprite side = pick("block/moonlight_box_side");
        if (top == null) {
            top = side;
        }
        if (side == null) {
            side = top;
        }
        if (top == null || side == null) {
            // 一个都取不到：不整块不画，退回其它地形用的通用盒子渲染，
            // 至少能看到一个实体方块，而不是"右键没反应"。
            renderBox(poseStack, consumer, part.localBox(), genericSprite(), light, overlay);
            return;
        }

        int color = TIER_COLORS.getOrDefault(tier, 0xBBBBBB);
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        AABB box = part.localBox();
        Matrix4f matrix = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

        // 顶面：真正的盒盖图案，不染色
        face(consumer, matrix, normal, light, overlay, top, 255, 255, 255, 0, 1, 0,
                x0, y1, z1, x0, y1, z0, x1, y1, z0, x1, y1, z1);
        // 底面：最深
        face(consumer, matrix, normal, light, overlay, side, scale(r, 0.55f), scale(g, 0.55f), scale(b, 0.55f),
                0, -1, 0, x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
        // 北面 -Z / 南面 +Z：正面光
        face(consumer, matrix, normal, light, overlay, side, scale(r, 0.92f), scale(g, 0.92f), scale(b, 0.92f),
                0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
        face(consumer, matrix, normal, light, overlay, side, scale(r, 0.98f), scale(g, 0.98f), scale(b, 0.98f),
                0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        // 西面 -X / 东面 +X：侧面稍暗
        face(consumer, matrix, normal, light, overlay, side, scale(r, 0.78f), scale(g, 0.78f), scale(b, 0.78f),
                -1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        face(consumer, matrix, normal, light, overlay, side, scale(r, 0.86f), scale(g, 0.86f), scale(b, 0.86f),
                1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
    }

    /** 零件对应的盒子等级 key（物品 ID 去掉 moonlight_box_ 前缀）。 */
    private static String tierOf(TerrainPart part) {
        if (part.data() == null) {
            return "plastic";
        }
        ItemStack stack = ItemStack.of(part.data().copy());
        if (stack.isEmpty()) {
            return "plastic";
        }
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return path.startsWith("moonlight_box_") ? path.substring("moonlight_box_".length()) : "plastic";
    }

    private TextureAtlasSprite atlasSprite(String path) {
        return atlasSprites.computeIfAbsent(path, key -> Minecraft.getInstance()
                .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(BottleCapMod.id(key)));
    }

    /**
     * 取图集贴图，但"缺失贴图"当作没取到。
     * TextureAtlas#apply 找不到时不会返回 null，而是给 missing sprite，
     * 所以不能再用 == null 判断，必须和 missingSprite 比。
     */
    private TextureAtlasSprite pick(String path) {
        TextureAtlasSprite sprite = atlasSprite(path);
        if (sprite == null) {
            return null;
        }
        return sprite.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : sprite;
    }

    /** 最后的兜底贴图：别的地形也在用的课本图；连它都没有就用石头。 */
    private TextureAtlasSprite genericSprite() {
        TextureAtlasSprite sprite = pick("block/terrain_textbook");
        if (sprite != null) {
            return sprite;
        }
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(new ResourceLocation("minecraft", "block/stone"));
    }

    private static int scale(int channel, float factor) {
        return Math.max(0, Math.min(255, (int) (channel * factor)));
    }

    private static void renderBox(PoseStack poseStack, VertexConsumer consumer, AABB box,
                                  TextureAtlasSprite sprite, int light, int overlay) {
        Matrix4f matrix = poseStack.last().pose();
        Matrix3f normal = poseStack.last().normal();

        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

        // 顶面 +Y
        face(consumer, matrix, normal, light, overlay, sprite, 255, 255, 255, 0, 1, 0,
                x0, y1, z1, x0, y1, z0, x1, y1, z0, x1, y1, z1);
        // 底面 -Y
        face(consumer, matrix, normal, light, overlay, sprite, 255, 255, 255, 0, -1, 0,
                x0, y0, z0, x0, y0, z1, x1, y0, z1, x1, y0, z0);
        // 北面 -Z
        face(consumer, matrix, normal, light, overlay, sprite, 255, 255, 255, 0, 0, -1,
                x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
        // 南面 +Z
        face(consumer, matrix, normal, light, overlay, sprite, 255, 255, 255, 0, 0, 1,
                x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
        // 西面 -X
        face(consumer, matrix, normal, light, overlay, sprite, 255, 255, 255, -1, 0, 0,
                x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
        // 东面 +X
        face(consumer, matrix, normal, light, overlay, sprite, 255, 255, 255, 1, 0, 0,
                x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
    }

    /** 四个角按顺序给出，UV 固定映射到整张贴图，颜色逐顶点给定。 */
    private static void face(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                             int light, int overlay, TextureAtlasSprite sprite,
                             int r, int g, int b,
                             float nx, float ny, float nz,
                             float ax, float ay, float az,
                             float bx, float by, float bz,
                             float cx, float cy, float cz,
                             float dx, float dy, float dz) {
        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        vertex(consumer, matrix, normal, ax, ay, az, u0, v0, nx, ny, nz, light, overlay, r, g, b);
        vertex(consumer, matrix, normal, bx, by, bz, u0, v1, nx, ny, nz, light, overlay, r, g, b);
        vertex(consumer, matrix, normal, cx, cy, cz, u1, v1, nx, ny, nz, light, overlay, r, g, b);
        vertex(consumer, matrix, normal, dx, dy, dz, u1, v0, nx, ny, nz, light, overlay, r, g, b);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, Matrix3f normal,
                               float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int light, int overlay,
                               int r, int g, int b) {
        consumer.vertex(matrix, x, y, z)
                .color(r, g, b, 255)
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
