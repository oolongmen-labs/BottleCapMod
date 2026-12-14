package com.oolongmen.bottlecapmod.client;

import com.oolongmen.bottlecapmod.ModBlockEntities;
import com.oolongmen.bottlecapmod.ModMenus;
import net.minecraft.client.gui.screens.MenuScreens;
import com.oolongmen.bottlecapmod.ModEntities;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.world.InteractionResult;

public class BottleCapModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.BOTTLE_CAP, BottleCapEntityRenderer::new);
		BlockEntityRendererRegistry.register(ModBlockEntities.TERRAIN, TerrainBlockEntityRenderer::new);
		MenuScreens.register(ModMenus.MOONLIGHT_BOX, MoonlightBoxScreen::new);
		MoonlightBoxClientKeys.register();
		BottleCapClientCharge.register();
		LangCheck.register();

		// 手里拿着瓶盖右键方块 = 这一次点击是"放置"，不能被蓄力计时器同时当成"弹射"。
		// 事件只在客户端注册，服务端行为不变；返回 PASS 表示不干预原版流程。
		UseBlockCallback.EVENT.register((player, level, hand, hitResult) -> {
			if (player.getItemInHand(hand).getItem() instanceof BottleCapItem) {
				BottleCapClientCharge.suppressCurrentPress();
			}
			return InteractionResult.PASS;
		});
	}
}
