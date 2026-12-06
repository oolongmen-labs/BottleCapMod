package com.oolongmen.bottlecapmod.terrain;

import com.oolongmen.bottlecapmod.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * 场地地形的放置判定，课本/练习册/笔袋和月光宝盒共用这一份，规则完全一致。
 *
 * 放置规则（全部在服务端判定）：
 *  1. 点在已有的场地地形上、且没有潜行 → 合并进同一个方块，堆在现有零件顶上；
 *  2. 其余情况 → 在点击面相邻的格子新建一个方块；
 *  3. 位置取自点击点在该格内的局部坐标（水平方向按点击点居中，再夹进格内）；
 *  4. 合并后的碰撞箱一旦超过 1×1×1 → 判定失败，提示"没有足够的空间"；
 *  5. 目标位置与已有实体相交 → 同样判定失败；
 *  6. 朝向取玩家水平朝向，物体的"正面"指向玩家面朝的方向。
 *
 * data 非空时（月光宝盒）整份物品数据跟着零件存下去，拆方块时原样还原。
 */
public final class TerrainPlacer {

    private static final double EPS = 1.0E-6D;

    private TerrainPlacer() {
    }

    public static InteractionResult place(UseOnContext context, TerrainType type, CompoundTag data,
                                          SoundEvent sound) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }

        BlockPos clicked = context.getClickedPos();
        boolean onTerrain = level.getBlockState(clicked).is(ModBlocks.TERRAIN);
        boolean merge = onTerrain && !player.isShiftKeyDown();

        BlockPos cell = merge ? clicked : clicked.relative(context.getClickedFace());
        TerrainBlockEntity existing = null;

        if (merge) {
            if (!(level.getBlockEntity(cell) instanceof TerrainBlockEntity be)) {
                return fail(player, "bottlecapmod.terrain.blocked");
            }
            existing = be;
        } else {
            BlockState target = level.getBlockState(cell);
            if (!target.canBeReplaced()) {
                return fail(player, "bottlecapmod.terrain.blocked");
            }
            // 只能放在"有地面"的位置上，避免浮在半空
            BlockPos below = cell.below();
            BlockState belowState = level.getBlockState(below);
            boolean supported = belowState.getBlock() instanceof TerrainBlock
                    || belowState.isFaceSturdy(level, below, Direction.UP);
            if (!supported) {
                return fail(player, "bottlecapmod.terrain.no_space");
            }
        }

        // 朝向：玩家面朝哪边，物品的正面就朝哪边；东西向时 X/Z 尺寸互换
        Direction facing = player.getDirection();
        int yaw = facing.get2DDataValue();
        boolean swapped = yaw == 1 || yaw == 3;
        double extentX = swapped ? type.depth() : type.width();
        double extentZ = swapped ? type.width() : type.depth();
        double height = type.height();

        if (extentX > 1.0D + EPS || extentZ > 1.0D + EPS || height > 1.0D + EPS) {
            return fail(player, "bottlecapmod.terrain.no_space");
        }

        // 竖直方向：合并时叠在现有零件顶上，新建时贴格底
        double baseY = merge ? existing.topY() : 0.0D;
        if (baseY + height > 1.0D + EPS) {
            return fail(player, "bottlecapmod.terrain.no_space");
        }

        // 水平方向：以点击点为中心，再夹进格内（夹紧保证不会越格）
        Vec3 hit = context.getClickLocation();
        double localX = hit.x - cell.getX();
        double localZ = hit.z - cell.getZ();
        double minX = clamp(localX - extentX / 2.0D, 0.0D, 1.0D - extentX);
        double minZ = clamp(localZ - extentZ / 2.0D, 0.0D, 1.0D - extentZ);

        TerrainPart part = new TerrainPart(type.id(), minX, baseY, minZ,
                type.width(), type.height(), type.depth(), yaw, data);

        // 最终复核：叠完之后的总包围盒必须完整留在这一格里
        if (!part.fitsInsideCell()) {
            return fail(player, "bottlecapmod.terrain.no_space");
        }

        // 目标区域内不能有其它实体（放置者本人不算）
        AABB worldBox = part.localBox().move(cell.getX(), cell.getY(), cell.getZ());
        List<Entity> blockers = level.getEntities((Entity) null, worldBox,
                entity -> entity != player && !entity.isSpectator());
        if (!blockers.isEmpty()) {
            return fail(player, "bottlecapmod.terrain.no_space");
        }

        if (merge) {
            existing.addPart(part);
        } else {
            level.setBlock(cell, ModBlocks.TERRAIN.defaultBlockState(), 3);
            if (level.getBlockEntity(cell) instanceof TerrainBlockEntity created) {
                created.addPart(part);
            }
        }

        if (!player.getAbilities().instabuild) {
            player.getItemInHand(context.getHand()).shrink(1);
        }
        level.playSound(null, cell, sound, SoundSource.BLOCKS, 0.7F, 1.1F);
        return InteractionResult.SUCCESS;
    }

    private static InteractionResult fail(Player player, String messageKey) {
        com.oolongmen.bottlecapmod.BottleCapMod.LOGGER.info("[terrain] place rejected: {}", messageKey);
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && serverPlayer.connection != null) {
            player.displayClientMessage(Component.translatable(messageKey).withStyle(ChatFormatting.RED), true);
        }
        player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.8F, 1.0F);
        return InteractionResult.FAIL;
    }

    private static double clamp(double value, double min, double max) {
        if (max < min) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
