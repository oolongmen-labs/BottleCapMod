package com.oolongmen.bottlecapmod.client;

import com.oolongmen.bottlecapmod.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class BottleCapModClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		EntityRendererRegistry.register(ModEntities.BOTTLE_CAP, BottleCapEntityRenderer::new);
		BottleCapClientCharge.register();
	}
}
