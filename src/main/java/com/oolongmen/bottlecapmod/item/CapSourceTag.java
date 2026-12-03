package com.oolongmen.bottlecapmod.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 瓶盖的"原料产地"记录：写在 ItemStack 的 NBT 里，代表这一枚具体瓶盖
 * 是用哪个模组提供的原料压出来的。
 *
 * <p>为什么必须写进物品而不是查标签：一个通用标签（如 c:tin_ingots）可能被好几个模组
 * 同时填充，"这个标签归谁"没有唯一答案。物品是单例的 registry entry，本身记不住
 * 自己从哪来，所以要靠每一枚自己的 NBT 承载。
 *
 * <p>存的是命名空间（thermal），不是显示名（Thermal Expansion）：命名空间是注册名的一部分，
 * 永久稳定；显示名会随模组元数据、语言变化，不适合落盘。
 */
public final class CapSourceTag {

    /** NBT 键：原料所属模组的命名空间。 */
    public static final String KEY = "SourceMod";

    private CapSourceTag() {
    }

    /** 给一枚瓶盖打上来源；namespace 为 null / 空串时不做任何事。 */
    public static void write(ItemStack stack, @Nullable String namespace) {
        if (stack.isEmpty() || namespace == null || namespace.isEmpty()) {
            return;
        }
        stack.getOrCreateTag().putString(KEY, namespace);
    }

    /** 读这枚瓶盖记录的来源命名空间；没有记录时返回 null。 */
    @Nullable
    public static String read(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(KEY, CompoundTag.TAG_STRING)) {
            return null;
        }
        String value = tag.getString(KEY);
        return value.isEmpty() ? null : value;
    }

    public static boolean has(ItemStack stack) {
        return read(stack) != null;
    }

    /**
     * 一件原料物品的所属模组命名空间，例如 {@code thermal:tin_ingot -> thermal}。
     * 压制台入料时用它写来源；自检也走同一段逻辑。
     */
    @Nullable
    public static String namespaceOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? null : id.getNamespace();
    }
}
