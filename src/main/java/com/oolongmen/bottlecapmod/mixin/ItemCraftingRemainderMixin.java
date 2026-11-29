package com.oolongmen.bottlecapmod.mixin;

import com.oolongmen.bottlecapmod.item.BottleCapMoldItem;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让瓶盖模具在使用后返还自身。
 *
 * 原版这两个方法在 1.20.1 里由 Item.Properties#craftRemainder 提供的最终字段驱动，
 * 且 getCraftingRemainingItem() 是 final，无法通过子类重写实现"返还自己"，
 * 所以在字节码层面对这两个方法做 HEAD 注入。
 */
@Mixin(Item.class)
public abstract class ItemCraftingRemainderMixin {

    @Inject(method = "hasCraftingRemainingItem", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$hasCraftingRemainingItem(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof BottleCapMoldItem) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getCraftingRemainingItem", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$getCraftingRemainingItem(CallbackInfoReturnable<Item> cir) {
        if ((Object) this instanceof BottleCapMoldItem) {
            cir.setReturnValue((Item) (Object) this);
        }
    }
}
