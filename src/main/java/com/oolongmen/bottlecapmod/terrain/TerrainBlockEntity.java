package com.oolongmen.bottlecapmod.terrain;

import com.oolongmen.bottlecapmod.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 场地地形方块的实体：一格内的全部零件都存在这里。
 *
 * 碰撞箱是由零件列表算出来的，所以：
 *  - 形状用缓存，零件一改就置空；
 *  - 改完必须 sendBlockUpdated，让客户端拿到新数据和新的碰撞形状（否则客户端预测会对不上）。
 */
public class TerrainBlockEntity extends BlockEntity {

    private static final String TAG_PARTS = "Parts";

    private final List<TerrainPart> parts = new ArrayList<>();
    private VoxelShape cachedShape;

    public TerrainBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.TERRAIN, pos, state);
    }

    public List<TerrainPart> parts() {
        return Collections.unmodifiableList(parts);
    }

    /** 现有零件堆到的最高点，新零件就叠在这上面。 */
    public double topY() {
        double top = 0.0D;
        for (TerrainPart part : parts) {
            top = Math.max(top, part.y() + part.height());
        }
        return top;
    }

    public VoxelShape shape() {
        if (cachedShape == null) {
            VoxelShape shape = Shapes.empty();
            for (TerrainPart part : parts) {
                shape = Shapes.or(shape, Shapes.create(part.localBox()));
            }
            cachedShape = shape;
        }
        return cachedShape;
    }

    public void addPart(TerrainPart part) {
        parts.add(part);
        cachedShape = null;
        setChanged();
        sync();
    }

    /** 把这一格里的零件全部吐成物品（砸掉方块时调用）。 */
    public void dropContents() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (TerrainPart part : parts) {
            TerrainType type = TerrainType.byId(part.type());
            if (type == null) {
                continue;
            }
            net.minecraft.world.Containers.dropItemStack(
                    level,
                    worldPosition.getX() + 0.5D,
                    worldPosition.getY() + 0.5D,
                    worldPosition.getZ() + 0.5D,
                    new net.minecraft.world.item.ItemStack(
                            com.oolongmen.bottlecapmod.ModItems.terrainItem(type)));
        }
    }

    private void sync() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        parts.clear();
        ListTag list = tag.getList(TAG_PARTS, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            TerrainPart part = TerrainPart.fromTag(list.getCompound(i));
            if (TerrainType.byId(part.type()) != null) {
                parts.add(part);
            }
        }
        cachedShape = null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ListTag list = new ListTag();
        for (TerrainPart part : parts) {
            list.add(part.toTag());
        }
        tag.put(TAG_PARTS, list);
    }

    @Override
    public CompoundTag getUpdateTag() {
        return saveWithoutMetadata();
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
