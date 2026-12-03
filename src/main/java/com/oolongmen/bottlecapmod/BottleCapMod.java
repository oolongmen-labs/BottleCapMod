package com.oolongmen.bottlecapmod;

import net.fabricmc.api.ModInitializer;

import com.oolongmen.bottlecapmod.compat.SteelCloudTradeCompat;
import com.oolongmen.bottlecapmod.loot.ModLootTables;
import com.oolongmen.bottlecapmod.net.BottleCapHandThrowPayload;
import com.oolongmen.bottlecapmod.net.BottleCapThrowPayload;
import net.minecraft.resources.ResourceLocation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BottleCapMod implements ModInitializer {
	public static final String MOD_ID = "bottlecapmod";

	// This logger is used to write text to the console and the log file.
	// It is considered best practice to use your mod id as the logger's name.
	// That way, it's clear which mod wrote info, warnings, and errors.
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		// This code runs as soon as Minecraft is in a mod-load-ready state.
		// However, some things (like resources) may still be uninitialized.
		// Proceed with mild caution.

		// 配置必须最先读：战利品表与配方在下面构建时会读到容量相关数值
		BottleCapConfig.load();

		ModBlocks.register();
		ModBlockEntities.register();
		ModRecipes.register();
		ModItems.register();
		ModEntities.register();
		ModMenus.register();
		BottleCapThrowPayload.registerServerReceiver();
		BottleCapHandThrowPayload.registerServerReceiver();
		com.oolongmen.bottlecapmod.net.OpenMoonlightBoxPayload.registerServerReceiver();
		ModLootTables.register();
		SteelCloudTradeCompat.init();
		com.oolongmen.bottlecapmod.command.BottleCapCommand.register();
		com.oolongmen.bottlecapmod.debug.TerrainSelfTest.register();
		com.oolongmen.bottlecapmod.debug.BoxSelfTest.register();
		com.oolongmen.bottlecapmod.debug.CapSelfTest.register();

		LOGGER.info("BottleCapMod loaded: {} bottle cap types, {} moonlight boxes, {} terrain types registered",
				ModItems.caps().size(), ModItems.boxes().size(),
				com.oolongmen.bottlecapmod.terrain.TerrainType.values().length);
	}

	public static ResourceLocation id(String path) {
		return new ResourceLocation(MOD_ID, path);
	}
}
