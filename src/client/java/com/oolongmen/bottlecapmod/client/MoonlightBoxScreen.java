package com.oolongmen.bottlecapmod.client;

import com.oolongmen.bottlecapmod.menu.MoonlightBoxMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * 月光宝盒界面：视觉上就是一个箱子。
 *
 * <p>原版 {@code generic_54.png} 是 6 行的箱子贴图（176×222）：标题条 0–17、
 * 槽区每行 18px（18–35 可循环）、玩家区 125–222。这里按行数把中间那段重复 N 次，
 * 1 行到 7 行都能拼出正确的边框，不需要为每种容量单独画图。
 */
public class MoonlightBoxScreen extends AbstractContainerScreen<MoonlightBoxMenu> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("textures/gui/container/generic_54.png");

    private static final int TITLE_HEIGHT = 17;
    private static final int ROW_HEIGHT = 18;
    private static final int BOTTOM_U = 125;
    private static final int BOTTOM_HEIGHT = 97;

    public MoonlightBoxScreen(MoonlightBoxMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 114 + menu.rows() * ROW_HEIGHT;
        this.titleLabelY = 6;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = this.leftPos;
        int y = this.topPos;
        graphics.blit(TEXTURE, x, y, 0, 0, this.imageWidth, TITLE_HEIGHT);
        for (int row = 0; row < this.menu.rows(); row++) {
            graphics.blit(TEXTURE, x, y + TITLE_HEIGHT + row * ROW_HEIGHT, 0, 18, this.imageWidth, ROW_HEIGHT);
        }
        graphics.blit(TEXTURE, x, y + TITLE_HEIGHT + this.menu.rows() * ROW_HEIGHT,
                0, BOTTOM_U, this.imageWidth, BOTTOM_HEIGHT);
    }
}
