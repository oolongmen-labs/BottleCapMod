package com.oolongmen.bottlecapmod.client.mixin;

import com.oolongmen.bottlecapmod.client.BottleCapClientCharge;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 蓄力时把经验条换成蓄力进度条。
 *
 * 直接顶掉原版 renderExperienceBar 的绘制：位置和尺寸完全一样，
 * 只是把绿色经验换成金色力度，并在条上写百分比，
 * 蓄力结束自动恢复成原版经验条。
 */
@Mixin(Gui.class)
public abstract class GuiExperienceBarMixin {

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$renderChargeBar(GuiGraphics graphics, int x, CallbackInfo ci) {
        if (!BottleCapClientCharge.isCharging()) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        int height = client.getWindow().getGuiScaledHeight();
        int y = height - 29;
        int width = 182;
        float power = BottleCapClientCharge.power();

        graphics.fill(x, y, x + width, y + 5, 0x90000000);
        int filled = Math.round(width * power);
        graphics.fill(x, y, x + filled, y + 5, 0xFFE8B44C);

        String label = Math.round(power * 100.0F) + "%";
        int textX = x + width / 2 - client.font.width(label) / 2;
        graphics.drawString(client.font, label, textX, y - 9, 0xFFFFE1A0, true);

        ci.cancel();
    }
}
