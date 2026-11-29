package com.oolongmen.bottlecapmod.terrain;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.AABB;

/**
 * 场地地形里的一个“零件”：同一种地形被放到某个格子里的某处，占一块精确的碰撞箱。
 *
 * 坐标全部是格内局部坐标（0.0 ~ 1.0），这样方块挪动/结构方块复制时不用换算。
 *
 * yaw 记录“正面朝向”，用 {@link net.minecraft.core.Direction#get2DDataValue()} 的编号：
 * 0 = 南(+Z)、1 = 西(-X)、2 = 北(-Z)、3 = 东(+X)。
 * 东西朝向时物体的 X/Z 尺寸互换，所以 localBox() 里会交换 width 与 depth。
 */
public record TerrainPart(
        String type,
        double x,
        double y,
        double z,
        double width,
        double height,
        double depth,
        int yaw
) {

    /** 朝向东西时，物品横过来了：X 方向上占的是原来的 depth。 */
    public boolean swapsAxes() {
        return yaw == 1 || yaw == 3;
    }

    public double extentX() {
        return swapsAxes() ? depth : width;
    }

    public double extentZ() {
        return swapsAxes() ? width : depth;
    }

    /** 格内局部碰撞箱。 */
    public AABB localBox() {
        return new AABB(x, y, z, x + extentX(), y + height, z + extentZ());
    }

    /**
     * 这个零件是否完整落在 1×1×1 的格子里。
     *
     * 这条判定非常重要：原版的实体碰撞只会去查“实体扇擦盒覆盖到的方块格”，
     * 零件一旦伸出格，站在伸出部分上的实体会直接掉下去。
     */
    public boolean fitsInsideCell() {
        AABB box = localBox();
        return box.minX >= 0.0D && box.minY >= 0.0D && box.minZ >= 0.0D
                && box.maxX <= 1.0D + 1.0E-6
                && box.maxY <= 1.0D + 1.0E-6
                && box.maxZ <= 1.0D + 1.0E-6;
    }

    public CompoundTag toTag() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Type", type);
        tag.putDouble("X", x);
        tag.putDouble("Y", y);
        tag.putDouble("Z", z);
        tag.putDouble("W", width);
        tag.putDouble("H", height);
        tag.putDouble("D", depth);
        tag.putInt("Yaw", yaw);
        return tag;
    }

    public static TerrainPart fromTag(CompoundTag tag) {
        return new TerrainPart(
                tag.getString("Type"),
                tag.getDouble("X"),
                tag.getDouble("Y"),
                tag.getDouble("Z"),
                tag.getDouble("W"),
                tag.getDouble("H"),
                tag.getDouble("D"),
                tag.getInt("Yaw"));
    }
}
