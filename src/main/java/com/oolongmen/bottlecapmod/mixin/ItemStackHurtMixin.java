package com.oolongmen.bottlecapmod.mixin;

import com.oolongmen.bottlecapmod.enchant.Everlasting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 「永存」：这一下本来会把物品耐久打光时，拦下来，把耐久钉在 1 点并锁定。
 *
 * <p>挂在 {@link ItemStack#hurt} 的返回处：原版返回 true 表示"已损坏、调用方该把它删掉了"，
 * 我们改成 false 并把耐久钉住，调用方就不会销毁物品。
 */
@Mixin(ItemStack.class)
public abstract class ItemStackHurtMixin {

    @Inject(method = "hurt", at = @At("RETURN"), cancellable = true)
    private void bottlecapmod$everlastingStopBreak(int amount, RandomSource random, ServerPlayer player,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (Everlasting.EXTERNAL_IMPLEMENTATION || !cir.getReturnValueZ()) {
            return;
        }
        ItemStack self = (ItemStack) (Object) this;
        if (Everlasting.has(self)) {
            Everlasting.trigger(self);
            cir.setReturnValue(false);
        }
    }
}
