package com.oolongmen.bottlecapmod.item;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ElytraItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;

/**
 * 「永存」：宝藏魔咒，单级，各项数值（稀有度、分类、可附槽位、经验代价）与「经验修补」一致。
 *
 * <p>不能附在鞘翅上，其余任何有耐久、能附魔的物品都可以。
 * 具体生效逻辑见 {@code enchant/Everlasting} 与 {@code mixin/ItemStackLockMixin}。
 */
public class EverlastingEnchantment extends Enchantment {

    public EverlastingEnchantment() {
        super(Rarity.RARE, EnchantmentCategory.BREAKABLE,
                new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND,
                        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET});
    }

    @Override
    public int getMinCost(int level) {
        // 与经验修补一致：25
        return level * 25;
    }

    @Override
    public int getMaxCost(int level) {
        return this.getMinCost(level) + 50;
    }

    @Override
    public int getMaxLevel() {
        return 1;
    }

    @Override
    public boolean isTreasureOnly() {
        return true;
    }

    /**
     * 诅咒魔咒：砂轮不会把它洗掉。
     *
     * <p>否则玩家把物品丢进砂轮就能把「永存」去掉，等于绕过了"耐久耗尽会锁定"的代价。
     */
    @Override
    public boolean isCurse() {
        return true;
    }

    @Override
    public boolean canEnchant(ItemStack stack) {
        if (stack.getItem() instanceof ElytraItem) {
            return false;
        }
        return super.canEnchant(stack);
    }
}
