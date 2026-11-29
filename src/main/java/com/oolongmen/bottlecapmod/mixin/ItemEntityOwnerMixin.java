package com.oolongmen.bottlecapmod.mixin;

import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 让被打下来的瓶盖掉落物只认主人。
 *
 * 原版 ItemEntity 没有"按玩家限制拾取"的结构，所以在 playerTouch 上做 HEAD 拦截：
 * 物品 NBT 里带 BottleCapOwner 且不是这个玩家，就直接取消拾取。
 * 主人自己拾到时顺手把标记清掉，避免这枚瓶盖再次掉落后还锁着上一个主人。
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityOwnerMixin {

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$ownerOnlyPickup(Player player, CallbackInfo ci) {
        ItemStack stack = ((ItemEntity) (Object) this).getItem();
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.hasUUID(BottleCapEntity.OWNER_TAG)) {
            return;
        }
        if (!tag.getUUID(BottleCapEntity.OWNER_TAG).equals(player.getUUID())) {
            ci.cancel();
            return;
        }
        tag.remove(BottleCapEntity.OWNER_TAG);
    }
}
