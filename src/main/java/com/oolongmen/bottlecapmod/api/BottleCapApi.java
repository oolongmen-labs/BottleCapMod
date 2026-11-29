package com.oolongmen.bottlecapmod.api;

import com.oolongmen.bottlecapmod.BottleCapConfig;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.item.MoonlightBoxTier;
import net.minecraft.world.item.ItemStack;

/**
 * 供其它模组调用的小型 API，只做只读查询，不引入任何运行期副作用。
 *
 * 等级口径与 {@link MoonlightBoxTier} 一致：0 = 塑料瓶盖，1 = 软木塞 …… 8 = 树脂瓶盖，
 * 数值越大越强。不是瓶盖的物品一律返回 -1。
 */
public final class BottleCapApi {

    private BottleCapApi() {
    }

    public static boolean isBottleCap(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() instanceof BottleCapItem;
    }

    /** 瓶盖等级（0 基）；不是瓶盖返回 -1。 */
    public static int levelOf(ItemStack stack) {
        if (!isBottleCap(stack)) {
            return -1;
        }
        BottleCapItem cap = (BottleCapItem) stack.getItem();
        return MoonlightBoxTier.indexOf(cap.material());
    }

    /** 当前配置允许政府交易的最高瓶盖等级（默认 8，见 config/bottlecapmod.json）。 */
    public static int maxGovernmentTradeLevel() {
        return BottleCapConfig.tradeMaxCapLevel();
    }

    /** 这枚物品是否可以进入政府售卖白名单：是瓶盖且等级 ≤ 配置上限。 */
    public static boolean isGovernmentTradeable(ItemStack stack) {
        int level = levelOf(stack);
        return level >= 0 && level <= maxGovernmentTradeLevel();
    }
}
