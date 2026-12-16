package com.oolongmen.bottlecapmod.item;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * 瓶盖物品。耐久由 {@link CapMaterial#durability()} 决定，带耐久的物品自动不可堆叠。
 *
 * 右键方块 = 把自己放下去变成一个可弹射的实体；
 * 放下去之后按住右键蓄力、松手弹射，由 {@link com.oolongmen.bottlecapmod.net.BottleCapThrowPayload} 驱动。
 * 副手拿着瓶盖对空气右键 = 直接把手里这枚射出去，由 {@link com.oolongmen.bottlecapmod.net.BottleCapHandThrowPayload} 执行。
 */
public class BottleCapItem extends Item {

    private final CapMaterial material;

    public BottleCapItem(CapMaterial material) {
        super(properties(material));
        this.material = material;
    }

    /** 下界合金瓶盖和原版下界合金一样不怕岩浆：掉在地上不会被烧掉。 */
    private static Item.Properties properties(CapMaterial material) {
        Item.Properties properties = new Item.Properties().durability(material.durability());
        return material == CapMaterial.NETHERITE ? properties.fireResistant() : properties;
    }

    /** 附魔台要给得出魔咒，必须有附魔能力值；和普通工具一个量级。 */
    @Override
    public int getEnchantmentValue() {
        return 12;
    }

    /**
     * 可附魔：瓶盖有耐久、单堆叠，和普通工具一样能上附魔台。
     *
     * <p>默认实现就是「单堆叠 + 有耐久」，这里显式写出来是防止以后有人给瓶盖加堆叠属性时悄悄失去附魔能力。
     * 「耐久」「经验修补」属于 {@code BREAKABLE} 类，对任何有耐久的物品都成立，不需要额外放行；
     * 「忠诚」由 {@code LoyaltyEnchantMixin} 单独放开。
     */
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return stack.getMaxStackSize() == 1 && stack.isDamageableItem();
    }

    public CapMaterial material() {
        return material;
    }

    /**
     * 通用标签材质在名字后面补上“这一枚的原材料由谁提供”。
     *
     * <p>来源优先读物品自己的 NBT（压制台入料时写下），这样同一材质的瓶盖
     * 来自不同模组时能分开显示；没有记录的老物品或创造栏物品才回退到
     * “标签第一个条目”的全局近似值。固定原料的材质来源是确定的，不拼后缀。
     */
    @Override
    public Component getName(ItemStack stack) {
        Component base = super.getName(stack);
        if (material.tag() == null) {
            return base;
        }
        String namespace = CapSourceTag.read(stack);
        String source = namespace != null
                ? CapTagSource.displayName(namespace)
                : CapTagSource.sourceMod(material);
        if (source == null || source.isEmpty()) {
            return base;
        }
        return Component.translatable("bottlecapmod.name.source", base, source);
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
        Player player = context.getPlayer();
        if (player != null) {
            cap.setPlacer(player.getUUID());
        }
        level.addFreshEntity(cap);

        context.getItemInHand().shrink(1);
        level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.NEUTRAL, 0.5F, 1.2F);
        return InteractionResult.SUCCESS;
    }

    /**
     * 对空气右键。只认副手：蓄力和发射全部由客户端计时器负责
     * （见 BottleCapClientCharge），这里只是把这次点击吃掉，
     * 免得原版按住右键的重复调用去做别的事。
     */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (hand == InteractionHand.OFF_HAND) {
            return InteractionResultHolder.success(player.getItemInHand(hand));
        }
        return InteractionResultHolder.pass(player.getItemInHand(hand));
    }
}
