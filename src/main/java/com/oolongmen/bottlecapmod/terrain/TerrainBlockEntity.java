package com.oolongmen.bottlecapmod.terrain;

import com.oolongmen.bottlecapmod.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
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
    /** 由零件实时算出的特殊点镜像（只写不读，方便调试/命令查看）。 */
    private static final String TAG_BOX_ANCHORS = "BoxAnchors";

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

    /**
     * 把这一格里的零件全部吐成物品（砸掉方块时调用）。
     *
     * 带 data 的零件（月光宝盒）直接把整份物品数据还原成物品，容量和里面的瓶盖一起回来；
     * 其余零件按种类还原成对应的地形物品。
     */
    public void dropContents() {
        if (level == null || level.isClientSide) {
            return;
        }
        for (TerrainPart part : parts) {
            ItemStack drop = partStack(part);
            if (drop.isEmpty()) {
                continue;
            }
            net.minecraft.world.Containers.dropItemStack(
                    level,
                    worldPosition.getX() + 0.5D,
                    worldPosition.getY() + 0.5D,
                    worldPosition.getZ() + 0.5D,
                    drop);
        }
    }

    /** 一个零件还原成的物品；无法还原返回 EMPTY。 */
    private static ItemStack partStack(TerrainPart part) {
        if (part.data() != null) {
            ItemStack stack = ItemStack.of(part.data().copy());
            if (!stack.isEmpty()) {
                return stack;
            }
        }
        TerrainType type = TerrainType.byId(part.type());
        if (type == null || !type.hasItem()) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(com.oolongmen.bottlecapmod.ModItems.terrainItem(type));
    }

    /**
     * 这一格里的全部特殊点。目前只有月光宝盒：一条 {@link BoxAnchor#KIND_BOX_EXISTS}，
     * 指向盒子顶端中心（格内局部坐标）。由零件实时算，零件变了自然跟着变。
     */
    public List<BoxAnchor> boxAnchors() {
        List<BoxAnchor> anchors = new ArrayList<>();
        String boxType = TerrainType.MOONLIGHT_BOX.id();
        for (int i = 0; i < parts.size(); i++) {
            TerrainPart part = parts.get(i);
            if (!boxType.equals(part.type())) {
                continue;
            }
            anchors.add(new BoxAnchor(BoxAnchor.KIND_BOX_EXISTS, i, tierOf(part.data()),
                    part.topCenterX(), part.topCenterY(), part.topCenterZ(), part.yaw()));
        }
        return anchors;
    }

    /** 外部查询用：某个方块位置的格子里的全部特殊点。 */
    public static List<BoxAnchor> boxAnchors(BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof TerrainBlockEntity be) {
            return be.boxAnchors();
        }
        return List.of();
    }

    /** 盒子零件的等级（物品 ID 去掉 moonlight_box_ 前缀）；取不到返回空串。 */
    private static String tierOf(CompoundTag data) {
        if (data == null) {
            return "";
        }
        ItemStack stack = ItemStack.of(data.copy());
        if (stack.isEmpty()) {
            return "";
        }
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        String prefix = "moonlight_box_";
        return path.startsWith(prefix) ? path.substring(prefix.length()) : path;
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

        // 特殊点镜像：写盘/同步时顺手算一份，读档仍以 Parts 为准（避免两处数据打架）
        ListTag anchors = new ListTag();
        for (BoxAnchor anchor : boxAnchors()) {
            anchors.add(anchor.toTag());
        }
        if (!anchors.isEmpty()) {
            tag.put(TAG_BOX_ANCHORS, anchors);
        }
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
