package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.menu.MoonlightBoxMenu;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

/** 界面类型注册。 */
public final class ModMenus {

    public static final MenuType<MoonlightBoxMenu> MOONLIGHT_BOX = Registry.register(
            BuiltInRegistries.MENU,
            BottleCapMod.id("moonlight_box"),
            new MenuType<>(MoonlightBoxMenu::new, FeatureFlags.VANILLA_SET));

    private ModMenus() {
    }

    public static void register() {
        // 类加载即注册
    }
}
