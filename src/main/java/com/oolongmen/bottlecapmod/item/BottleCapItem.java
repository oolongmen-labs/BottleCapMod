package com.oolongmen.bottlecapmod.item;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 瓶盖物品。耐久由 {@link CapMaterial#durability()} 决定，带耐久的物品自动不可堆叠。
 *
 * 右键方块 = 把自己放下去变成一个可弹射的实体；
 * 放下去之后按住右键蓄力、松手弹射，由 {@link com.oolongmen.bottlecapmod.net.BottleCapThrowPayload} 驱动。
 */
public class BottleCapItem extends Item {

    private final CapMaterial material;

    public BottleCapItem(CapMaterial material) {
        super(new Item.Properties().durability(material.durability()));
        this.material = material;
    }

    public CapMaterial material() {
        return material;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockPos target = context.getClickedPos().relative(context.getClickedFace());
        Vec3 spawnPos = new Vec3(
                target.getX() + 0.5D,
                target.getY() + 0.02D,
                target.getZ() + 0.5D);

        BottleCapEntity cap = BottleCapEntity.create(level, spawnPos, context.getItemInHand().copy());
        level.addFreshEntity(cap);

        context.getItemInHand().shrink(1);
        level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.NEUTRAL, 0.5F, 1.2F);
        return InteractionResult.SUCCESS;
    }
}
