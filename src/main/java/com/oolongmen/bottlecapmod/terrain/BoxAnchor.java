package com.oolongmen.bottlecapmod.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.phys.Vec3;

/**
 * 地形格子里的一个"特殊点"，目前只有月光宝盒的 {@link #KIND_BOX_EXISTS}。
 *
 * 语义：这个格子里存在一个月光宝盒，锚点指向盒子的**顶端中心**（格内局部坐标 0~1）。
 * 之所以做成"列表 + kind"而不是一个布尔标志，是因为：
 *  - 一格可以叠多个盒子，每个盒子各有一条锚点；
 *  - 以后要加别的特殊地形（靶子、球门……）只要多一个 kind，结构不用改。
 *
 * 锚点不单独存盘：它由零件列表实时算出来（TerrainBlockEntity#boxAnchors），
 * 零件删了锚点自然就没了，不存在"标记残留"这种不同步的情况。
 *
 * 坐标是格内局部（方块原点为 0），换算世界坐标用 {@link #worldPos(BlockPos)}。
 */
public record BoxAnchor(String kind, int partIndex, String tier, double x, double y, double z, int yaw) {

    /** 月光宝盒存在的标记。 */
    public static final String KIND_BOX_EXISTS = "box-exists";

    public Vec3 worldPos(BlockPos blockPos) {
        return new Vec3(blockPos.getX() + x, blockPos.getY() + y, blockPos.getZ() + z);
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Kind", kind);
        tag.putInt("Part", partIndex);
        tag.putString("Tier", tier);
        ListTag pos = new ListTag();
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(x));
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(y));
        pos.add(net.minecraft.nbt.DoubleTag.valueOf(z));
        tag.put("Pos", pos);
        tag.putInt("Yaw", yaw);
        return tag;
    }
}
