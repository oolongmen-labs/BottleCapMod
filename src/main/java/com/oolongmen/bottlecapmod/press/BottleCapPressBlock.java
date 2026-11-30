package com.oolongmen.bottlecapmod.press;

import com.oolongmen.bottlecapmod.ModBlockEntities;
import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * 瓶盖制作台。
 *
 * 用法（没有 GUI，全靠右键与漏斗）：
 *  - 手持瓶盖模具右键：装载模具。装入后永远取不出，用完即消失。
 *  - 手持可压原料右键：装入原料（1 份），立即开工。
 *  - 空手右键：ActionBar 报当前状态。
 *  - 上方任意容器 / 漏斗：自动往里补模具和原料，不支持的槽位直接跳过。
 *  - 下方任意容器：成品逐枚塞进去；没有容器就在正前方摆成瓶盖实体。
 */
public class BottleCapPressBlock extends BaseEntityBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public BottleCapPressBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL)
                .sound(SoundType.METAL)
                .strength(2.5F, 6.0F)
                .requiresCorrectToolForDrops();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // 正面朝向玩家，和箱子/熔炉一致
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BottleCapPressBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                 BlockEntityType<T> type) {
        if (level.isClientSide || type != ModBlockEntities.BOTTLE_CAP_PRESS) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof BottleCapPressBlockEntity press) {
                press.serverTick();
            }
        };
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BottleCapPressBlockEntity press)) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (level.isClientSide) {
            // 客户端只负责摆手；真正的判定在服务端
            return InteractionResult.SUCCESS;
        }

        if (press.installMold(held)) {
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            player.displayClientMessage(Component.translatable("bottlecapmod.press.mold_installed"), true);
            return InteractionResult.CONSUME;
        }
        if (held.is(ModItems.BOTTLE_CAP_MOLD)) {
            player.displayClientMessage(Component.translatable("bottlecapmod.press.mold_occupied"), true);
            return InteractionResult.CONSUME;
        }

        if (press.loadInput(held)) {
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            player.displayClientMessage(Component.translatable("bottlecapmod.press.input_loaded"), true);
            return InteractionResult.CONSUME;
        }
        if (!held.isEmpty() && CapMaterial.ofInput(held) != null) {
            player.displayClientMessage(Component.translatable("bottlecapmod.press.input_occupied"), true);
            return InteractionResult.CONSUME;
        }

        if (held.isEmpty()) {
            player.displayClientMessage(press.statusMessage(), true);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state,
                              @Nullable BlockEntity blockEntity, ItemStack tool) {
        super.playerDestroy(level, player, pos, state, blockEntity, tool);
        if (!level.isClientSide && blockEntity instanceof BottleCapPressBlockEntity press) {
            // 半成品不吞：剩下的枚数折算成瓶盖掉出来；模具按设计随方块一起消失
            press.dropPending(level, pos);
        }
    }
}
