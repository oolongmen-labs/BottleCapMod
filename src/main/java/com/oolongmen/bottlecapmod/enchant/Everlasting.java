package com.oolongmen.bottlecapmod.enchant;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.enchantment.Enchantment;
import com.oolongmen.bottlecapmod.item.ModEnchantments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * 「永存」的运行时状态：一根 NBT 标记 + 一条"耐久回升到总量 1/3 就解锁"的规则。
 *
 * <p>标记只在"本来这一下会碎掉"时写入（见 {@code ItemStackHurtMixin}）：
 * 触发时把耐久钉到 1 点并锁定，物品在被锁期间完全不能用（属性、挖掘速度、右键、放置、拉弓全失效，
 * 见 {@code ItemStackLockMixin}），直到耐久被修到总量的 1/3 以上。
 */
public final class Everlasting {

    /** 物品 NBT 键：1 = 已触发过、正在等待修复。 */
    public static final String TAG_LOCK = "EverlastingLocked";

    /**
     * 「永存」的锁定逻辑是否由钢云纪元：生存代劳。
     *
     * <p>它存在时魔咒也由它注册，{@code ItemStackHurtMixin} / {@code ItemStackLockMixin} 全部让位，
     * 否则说明行会加两遍、锁定动作会跑两次。
     */
    public static final boolean EXTERNAL_IMPLEMENTATION = ModEnchantments.providedExternally();

    private Everlasting() {
    }

    /** 物品是否带「永存」。 */
    public static boolean has(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Enchantment enchantment = ModEnchantments.everlasting();
        if (enchantment == null) {
            return false;
        }
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, stack) > 0;
    }

    /** 是否处于锁定（不能用）状态；耐久回升到 1/3 时会当场解锁并清掉标记。 */
    public static boolean isLocked(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.getBoolean(TAG_LOCK)) {
            return false;
        }
        int max = stack.getMaxDamage();
        int remaining = max - stack.getDamageValue();
        if (remaining >= unlockAt(max)) {
            tag.remove(TAG_LOCK);
            return false;
        }
        return true;
    }

    /** 解锁阈值：总量的 1/3，向上取整。 */
    public static int unlockAt(int maxDamage) {
        return (maxDamage + 2) / 3;
    }

    /** 耐久刚耗尽时的兜底：钉到 1 点并锁定。 */
    public static void trigger(ItemStack stack) {
        stack.setDamageValue(Math.max(0, stack.getMaxDamage() - 1));
        stack.getOrCreateTag().putBoolean(TAG_LOCK, true);
    }

    /** 锁定的物品不能当武器弹射（但仍可以被普通弹射）。 */
    public static boolean allowsWeaponThrow(ItemStack stack) {
        return !isLocked(stack);
    }
}
