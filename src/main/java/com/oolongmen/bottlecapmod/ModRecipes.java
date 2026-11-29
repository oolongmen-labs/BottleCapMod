package com.oolongmen.bottlecapmod;

import com.oolongmen.bottlecapmod.recipe.MoonlightBoxUpgradeRecipe;
import com.oolongmen.bottlecapmod.recipe.MoonlightBoxUpgradeSerializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * 自定义配方类型注册。
 *
 * 只有扩容配方需要自定义（要搬运 NBT）；其余配方仍是原版 JSON。
 * 注册必须早于配方加载，所以放在 ModInitializer 的最前面执行。
 */
public final class ModRecipes {

    public static final RecipeType<MoonlightBoxUpgradeRecipe> MOONLIGHT_BOX_UPGRADE_TYPE =
            Registry.register(BuiltInRegistries.RECIPE_TYPE,
                    BottleCapMod.id("moonlight_box_upgrade"),
                    new RecipeType<MoonlightBoxUpgradeRecipe>() {
                        @Override
                        public String toString() {
                            return "bottlecapmod:moonlight_box_upgrade";
                        }
                    });

    public static final RecipeSerializer<MoonlightBoxUpgradeRecipe> MOONLIGHT_BOX_UPGRADE_SERIALIZER =
            Registry.register(BuiltInRegistries.RECIPE_SERIALIZER,
                    BottleCapMod.id("moonlight_box_upgrade"),
                    new MoonlightBoxUpgradeSerializer());

    private ModRecipes() {
    }

    public static void register() {
        // 静态字段已完成注册
    }
}
