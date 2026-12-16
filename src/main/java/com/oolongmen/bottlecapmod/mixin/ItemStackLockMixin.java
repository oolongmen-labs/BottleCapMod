package com.oolongmen.bottlecapmod.mixin;

import com.google.common.collect.ImmutableMultimap;
import com.google.common.collect.Multimap;
import com.oolongmen.bottlecapmod.enchant.Everlasting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 锁定状态下的物品"完全不能用"：
 * 属性加成为空（剑变空手、盔甲不加护甲）、挖掘速度按手算、右键使用与放置失效、拉弓/使用中断。
 * 另外耐久条画成灰色、说明里补一行提示。
 */
@Mixin(ItemStack.class)
public abstract class ItemStackLockMixin {

    @Inject(method = "getAttributeModifiers", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$noAttributes(EquipmentSlot slot, CallbackInfoReturnable<Multimap<Attribute, AttributeModifier>> cir) {
        if (!Everlasting.EXTERNAL_IMPLEMENTATION && Everlasting.isLocked((ItemStack) (Object) this)) {
            cir.setReturnValue(ImmutableMultimap.of());
        }
    }

    @Inject(method = "getDestroySpeed", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$handSpeed(BlockState state, CallbackInfoReturnable<Float> cir) {
        if (!Everlasting.EXTERNAL_IMPLEMENTATION && Everlasting.isLocked((ItemStack) (Object) this)) {
            cir.setReturnValue(1.0F);
        }
    }

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$noUse(Level level, Player player, InteractionHand hand,
                                    CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        if (!Everlasting.EXTERNAL_IMPLEMENTATION && Everlasting.isLocked((ItemStack) (Object) this)) {
            cir.setReturnValue(InteractionResultHolder.pass((ItemStack) (Object) this));
        }
    }

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$noPlace(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (!Everlasting.EXTERNAL_IMPLEMENTATION && Everlasting.isLocked((ItemStack) (Object) this)) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }

    @Inject(method = "releaseUsing", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$noRelease(Level level, LivingEntity entity, int timeLeft, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (!Everlasting.EXTERNAL_IMPLEMENTATION && Everlasting.isLocked((ItemStack) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "getBarColor", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$greyBar(CallbackInfoReturnable<Integer> cir) {
        if (!Everlasting.EXTERNAL_IMPLEMENTATION && Everlasting.isLocked((ItemStack) (Object) this)) {
            cir.setReturnValue(0x555555);
        }
    }

    @Inject(method = "getTooltipLines", at = @At("RETURN"))
    private void bottlecapmod$tooltip(Player player, TooltipFlag flag, CallbackInfoReturnable<List<Component>> cir) {
        if (!Everlasting.EXTERNAL_IMPLEMENTATION && Everlasting.isLocked((ItemStack) (Object) this)) {
            cir.getReturnValue().add(Component.translatable("bottlecapmod.tooltip.everlasting_locked")
                    .withStyle(net.minecraft.ChatFormatting.GRAY));
        }
    }
}
