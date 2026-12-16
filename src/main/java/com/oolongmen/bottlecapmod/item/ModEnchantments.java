package com.oolongmen.bottlecapmod.item;

import com.oolongmen.bottlecapmod.BottleCapMod;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.enchantment.Enchantment;

/** 自定义魔咒注册。 */
public final class ModEnchantments {

    private ModEnchantments() {
    }

    public static Enchantment EVERLASTING;

    public static void register() {
        EVERLASTING = Registry.register(BuiltInRegistries.ENCHANTMENT,
                BottleCapMod.id("everlasting"), new EverlastingEnchantment());
    }
}
