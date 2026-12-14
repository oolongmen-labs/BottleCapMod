package com.oolongmen.bottlecapmod.api;

import com.oolongmen.bottlecapmod.BottleCapConfig;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.item.MoonlightBoxTier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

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

    /**
     * 给某个方块设定摩擦倍率（覆盖配置表）：1.0 = 正常方块，0.1 = 空气级别滑，2.0 = 粘液块。
     * 只在本进程内生效，重载世界不会丢失，重启后需要模组自己重新注册。
     * 传非法 id 会被忽略；倍率夹在 0.01～10。
     */
    public static void setBlockFriction(ResourceLocation blockId, double multiplier) {
        if (blockId == null) {
            return;
        }
        com.oolongmen.bottlecapmod.physics.CapFriction.setOverride(blockId, multiplier);
    }

    /** 查询某个方块当前生效的摩擦倍率（含 API 覆盖与配置表）。 */
    public static double blockFriction(BlockState state) {
        return com.oolongmen.bottlecapmod.physics.CapFriction.multiplierOf(state);
    }

    /** 这枚物品是否可以进入政府售卖白名单：是瓶盖且等级 ≤ 配置上限。 */
    public static boolean isGovernmentTradeable(ItemStack stack) {
        int level = levelOf(stack);
        return level >= 0 && level <= maxGovernmentTradeLevel();
    }
}
