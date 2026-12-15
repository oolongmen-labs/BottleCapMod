package com.oolongmen.bottlecapmod.mixin;

import com.oolongmen.bottlecapmod.item.BottleCapItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让原版「忠诚」也能附在瓶盖上。
 *
 * <p>原版忠诚属于 {@code EnchantmentCategory.TRIDENT}，只认三叉戟。这里只放开"忠诚 + 瓶盖"这一种组合，
 * 其它三叉戟魔咒（引雷、激流、穿刺）依旧不能附到瓶盖上。
 * 附魔台、铁砧（附魔书）、/enchant 都会走这个方法，所以三条路都通。
 */
@Mixin(Enchantment.class)
public abstract class LoyaltyEnchantMixin {

    @Inject(method = "canEnchant", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$allowLoyaltyOnCaps(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (((Enchantment) (Object) this) == Enchantments.LOYALTY && stack.getItem() instanceof BottleCapItem) {
            cir.setReturnValue(true);
        }
    }
}
