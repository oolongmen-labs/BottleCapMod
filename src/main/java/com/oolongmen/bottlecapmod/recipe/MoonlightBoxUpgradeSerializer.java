package com.oolongmen.bottlecapmod.recipe;

import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

/**
 * 扩容配方的序列化。1.20.1 的 RecipeSerializer 还是 JSON + 网络包那一套，
 * JSON 只需要两样东西：盒子物品 id 与原料（支持 item / tag 两种写法）。
 */
public class MoonlightBoxUpgradeSerializer implements RecipeSerializer<MoonlightBoxUpgradeRecipe> {

    @Override
    public MoonlightBoxUpgradeRecipe fromJson(ResourceLocation recipeId, JsonObject json) {
        ResourceLocation boxId = new ResourceLocation(GsonHelper.getAsString(json, "box"));
        Ingredient ingredient = Ingredient.fromJson(GsonHelper.getAsJsonObject(json, "ingredient"));
        return new MoonlightBoxUpgradeRecipe(recipeId, boxId, ingredient);
    }

    @Override
    public MoonlightBoxUpgradeRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buffer) {
        ResourceLocation boxId = buffer.readResourceLocation();
        Ingredient ingredient = Ingredient.fromNetwork(buffer);
        return new MoonlightBoxUpgradeRecipe(recipeId, boxId, ingredient);
    }

    @Override
    public void toNetwork(FriendlyByteBuf buffer, MoonlightBoxUpgradeRecipe recipe) {
        buffer.writeResourceLocation(recipe.boxId());
        recipe.ingredient().toNetwork(buffer);
    }
}
