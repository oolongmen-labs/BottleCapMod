package com.oolongmen.bottlecapmod.item;

import com.oolongmen.bottlecapmod.BottleCapMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.Enchantment;

/**
 * 自定义魔咒注册。
 *
 * <p><b>「永存」是与钢云纪元：生存共享的魔咒</b>，注册名固定为 {@code bottlecapmod:everlasting}。
 * 两条约定：
 * <ul>
 *   <li>两个模组同时安装时由 <b>钢云纪元：生存</b> 注册，本模组完全不注册——这里先看模组表，
 *       不看加载顺序，所以无论谁先初始化都稳定。</li>
 *   <li>只装本模组时由这里注册。id 相同，物品上的魔咒在装了钢云之后仍然能被识别，不会失效。</li>
 * </ul>
 */
public final class ModEnchantments {

    /** 「永存」的注册名；钢云纪元：生存用同一个 id。 */
    public static final ResourceLocation EVERLASTING_ID = BottleCapMod.id("everlasting");

    /** 负责提供「永存」的外部模组 id。 */
    public static final String PROVIDER_MOD_ID = "steelcloud-survival";

    private ModEnchantments() {
    }

    /** 缓存实例；只写非 null 值，注册时机晚了也能在下次调用时补上。 */
    public static Enchantment EVERLASTING;

    /** 「永存」是否由钢云纪元：生存负责注册（存在时它优先）。 */
    public static boolean providedExternally() {
        return FabricLoader.getInstance().isModLoaded(PROVIDER_MOD_ID);
    }

    public static void register() {
        if (providedExternally()) {
            BottleCapMod.LOGGER.info("Enchantment {} is provided by {}, skipping registration",
                    EVERLASTING_ID, PROVIDER_MOD_ID);
            return;
        }
        EVERLASTING = Registry.register(BuiltInRegistries.ENCHANTMENT, EVERLASTING_ID, new EverlastingEnchantment());
    }

    /**
     * 取「永存」实例：本模组注册的，或者钢云纪元：生存注册的那个。
     *
     * @return 已注册实例；两个模组都没注册时为 {@code null}
     */
    public static Enchantment everlasting() {
        if (EVERLASTING == null) {
            EVERLASTING = BuiltInRegistries.ENCHANTMENT.get(EVERLASTING_ID);
        }
        return EVERLASTING;
    }
}