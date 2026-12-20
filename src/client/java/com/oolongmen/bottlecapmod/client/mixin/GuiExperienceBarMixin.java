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
 * 蓄力时把经验条的位置画成蓄力进度条。
 *
 * 生存模式走 {@code renderExperienceBar} 这条（原位替换，顶掉绿色经验）；
 * 创造 / 旁观模式原版根本不调 {@code renderExperienceBar}（{@code gameMode.hasExperience()} 为假），
 * 所以另在 {@code render} 末尾补一次，位置与经验条一致，两种模式都不会缺。
 */
@Mixin(Gui.class)
public abstract class GuiExperienceBarMixin {

    @Inject(method = "renderExperienceBar", at = @At("HEAD"), cancellable = true)
    private void bottlecapmod$renderChargeBar(GuiGraphics graphics, int x, CallbackInfo ci) {
        if (!BottleCapClientCharge.isCharging()) {
            return;
        }
        draw(graphics, x);
        ci.cancel();
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void bottlecapmod$renderChargeBarAnyMode(GuiGraphics graphics, float partialTick,
                                                    CallbackInfo ci) {
        if (!BottleCapClientCharge.isCharging()) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        // 生存模式已经由上面那条在经验条处画过，这里只管创造 / 旁观
        if (client.gameMode == null || client.gameMode.hasExperience()) {
            return;
        }
        draw(graphics, client.getWindow().getGuiScaledWidth() / 2 - 91);
    }

    private static void draw(GuiGraphics graphics, int x) {
        Minecraft client = Minecraft.getInstance();
        int y = client.getWindow().getGuiScaledHeight() - 29;
        int width = 182;
        float power = BottleCapClientCharge.power();

        graphics.fill(x, y, x + width, y + 5, 0x90000000);
        int filled = Math.round(width * power);
        graphics.fill(x, y, x + filled, y + 5, 0xFFE8B44C);

        String label = Math.round(power * 100.0F) + "%";
        int textX = x + width / 2 - client.font.width(label) / 2;
        graphics.drawString(client.font, label, textX, y - 9, 0xFFFFE1A0, true);
    }
}
