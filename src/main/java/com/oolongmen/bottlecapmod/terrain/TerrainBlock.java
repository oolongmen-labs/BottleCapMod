package com.oolongmen.bottlecapmod.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.entity.player.Player;

import java.util.List;

/**
 * 场地地形方块。
 *
 * 它自己没有任何固定形状：形状完全由 {@link TerrainBlockEntity} 里的零件算出来，
 * 所以 getShape / getCollisionShape 都要走实体数据。
 *
 * 方块本体不渲染（BaseEntityBlock 默认 RenderShape.INVISIBLE），由客户端 BER 画零件。
 */
public class TerrainBlock extends BaseEntityBlock {

    public TerrainBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    public static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.WOOD)
                .sound(SoundType.WOOD)
                .strength(0.6F)
                .noOcclusion()
                // 声明形状依赖世界数据（BlockEntity），必须开，否则部分缓存路径会拿到错的形状
                .dynamicShape();
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TerrainBlockEntity(pos, state);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeAt(level, pos);
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeAt(level, pos);
    }

    private static VoxelShape shapeAt(BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof TerrainBlockEntity be) {
            return be.shape();
        }
        return Shapes.empty();
    }

    /** 方块本体不直接掉东西，零件在 playerDestroy 里单独吐出去。 */
    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return List.of();
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
                              BlockEntity blockEntity, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        if (!level.isClientSide && blockEntity instanceof TerrainBlockEntity terrain) {
            terrain.dropContents();
        }
    }
}
