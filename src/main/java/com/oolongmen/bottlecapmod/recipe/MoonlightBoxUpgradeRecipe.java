package com.oolongmen.bottlecapmod.recipe;

import com.oolongmen.bottlecapmod.BottleCapConfig;
import com.oolongmen.bottlecapmod.ModRecipes;
import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * 月光宝盒扩容配方：盒子 + 对应等级的锭 -> 容量 +step 的同一个盒子。
 *
 * 为什么必须自定义配方：原版配方的输出是固定 ItemStack，带不了输入物品的 NBT
 * （盒子里的瓶盖和现有容量都在 NBT 里）。这里在 assemble 里把输入盒子的 NBT 整个拷过来，
 * 再把 Capacity 加上 config 里的 capacity_step，才能"扩容但内容不丢"。
 *
 * 容量已到上限（默认 63）时直接不匹配，所以工作台上摆不出来，也扩不过上限。
 */
public class MoonlightBoxUpgradeRecipe implements CraftingRecipe {

    private final ResourceLocation id;
    private final ResourceLocation boxId;
    private final Ingredient ingredient;

    public MoonlightBoxUpgradeRecipe(ResourceLocation id, ResourceLocation boxId, Ingredient ingredient) {
        this.id = id;
        this.boxId = boxId;
        this.ingredient = ingredient;
    }

    public ResourceLocation boxId() {
        return boxId;
    }

    public Ingredient ingredient() {
        return ingredient;
    }

    public Item boxItem() {
        return BuiltInRegistries.ITEM.get(boxId);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        Item box = boxItem();
        if (box == null) {
            return false;
        }

        ItemStack boxStack = ItemStack.EMPTY;
        ItemStack materialStack = ItemStack.EMPTY;

        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.is(box) && boxStack.isEmpty()) {
                boxStack = stack;
                continue;
            }
            if (ingredient.test(stack) && materialStack.isEmpty()) {
                materialStack = stack;
                continue;
            }
            return false;
        }

        if (boxStack.isEmpty() || materialStack.isEmpty()) {
            return false;
        }
        return MoonlightBoxItem.capacity(boxStack) < BottleCapConfig.boxMaxCapacity();
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registries) {
        ItemStack boxStack = findBox(container);
        if (boxStack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = boxStack.copyWithCount(1);
        MoonlightBoxItem.setCapacity(result,
                MoonlightBoxItem.capacity(boxStack) + BottleCapConfig.boxCapacityStep());
        return result;
    }

    private ItemStack findBox(CraftingContainer container) {
        Item box = boxItem();
        if (box == null) {
            return ItemStack.EMPTY;
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty() && stack.is(box)) {
                return stack;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    /** 配方书预览用：没有输入数据，只能给一个默认容量的空盒子。 */
    @Override
    public ItemStack getResultItem(RegistryAccess registries) {
        Item box = boxItem();
        if (box == null) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(box);
        MoonlightBoxItem.setCapacity(stack, BottleCapConfig.boxDefaultCapacity());
        return stack;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        Item box = boxItem();
        if (box != null) {
            list.add(Ingredient.of(box));
        }
        list.add(ingredient);
        return list;
    }

    @Override
    public boolean isSpecial() {
        // 结果依赖输入 NBT，交给配方书推断形状只会出错，干脆不显示
        return true;
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.MISC;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MOONLIGHT_BOX_UPGRADE_SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.MOONLIGHT_BOX_UPGRADE_TYPE;
    }
}
