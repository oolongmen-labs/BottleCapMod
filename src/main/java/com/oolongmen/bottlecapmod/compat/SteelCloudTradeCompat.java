package com.oolongmen.bottlecapmod.compat;

import com.oolongmen.bottlecapmod.BottleCapMod;
import com.oolongmen.bottlecapmod.api.BottleCapApi;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * 与《钢云纪元：社会》的政府售卖白名单对接。
 *
 * 隔壁仓库用的是 Yarn 映射（{@code net.minecraft.item.ItemStack} / {@code net.minecraft.util.Identifier}），
 * 本模组是 mojmap（{@code net.minecraft.world.item.ItemStack}），两套名字无法在编译期互相引用，
 * 所以这里全部走反射，只依赖对方"我们自己写的"类名与方法名（这些不会被映射器重命名）：
 *
 * <pre>
 * SalePolicyService policy = SteelCloudServices.get(SalePolicyService.class);
 * policy.registerSource(new Identifier("bottlecapmod", "bottlecap-trade-whitelist"),
 *                       50, stack -&gt; 是瓶盖 &amp;&amp; 等级 ≤ 配置上限);
 * </pre>
 *
 * 判定器是本模组编译出来的真实类，内部用 {@code instanceof ItemStack} 判断，
 * 生产环境下双方都被 remap 到同一个 intermediary 类，因此能对上。
 *
 * 注册时机：白名单来源在 reload 时不会被清空，所以只需成功注册一次；
 * 由于两边都是 main 入口、加载顺序不确定，初始化时先试一次，失败再挂到 SERVER_STARTING 兜底。
 */
public final class SteelCloudTradeCompat {

    private static final String SOCIETY_MOD_ID = "steelcloud-society";
    private static final String KEY_NAMESPACE = "bottlecapmod";
    private static final String KEY_PATH = "bottlecap-trade-whitelist";
    /** 只用于日志排查，不参与判定（隔壁是并集语义）。 */
    private static final int PRIORITY = 50;

    private static boolean registered;

    private SteelCloudTradeCompat() {
    }

    /** 由 BottleCapMod#onInitialize 调用。 */
    public static void init() {
        if (!FabricLoader.getInstance().isModLoaded(SOCIETY_MOD_ID)) {
            return;
        }
        if (!tryRegister()) {
            // 服务还没注册（隔壁 main 入口可能跑在我们后面），等服务器启动再补一次
            ServerLifecycleEvents.SERVER_STARTING.register(server -> tryRegister());
        }
    }

    private static boolean tryRegister() {
        if (registered) {
            return true;
        }
        try {
            Class<?> servicesClass = Class.forName("com.steelcloud.core.api.SteelCloudServices");
            Class<?> policyType = Class.forName("com.steelcloud.core.api.market.SalePolicyService");

            Object optional = servicesClass.getMethod("find", Class.class).invoke(null, policyType);
            Object policy = optional instanceof Optional<?> o ? o.orElse(null) : null;
            if (policy == null) {
                return false;
            }

            Method registerSource = null;
            Class<?> identifierType = null;
            for (Method method : policyType.getMethods()) {
                if ("registerSource".equals(method.getName()) && method.getParameterCount() == 3) {
                    registerSource = method;
                    identifierType = method.getParameterTypes()[0];
                    break;
                }
            }
            if (registerSource == null || identifierType == null) {
                BottleCapMod.LOGGER.warn("钢云纪元：社会的白名单接口签名变了，跳过对接");
                return false;
            }

            Object key = newIdentifier(identifierType, KEY_NAMESPACE, KEY_PATH);
            if (key == null) {
                BottleCapMod.LOGGER.warn("无法构造 Identifier，跳过政府白名单对接");
                return false;
            }

            registerSource.invoke(policy, key, PRIORITY, new CapTradePredicate());
            registered = true;
            BottleCapMod.LOGGER.info("已向钢云纪元：社会注册政府售卖白名单来源（瓶盖等级 ≤ {}）",
                    BottleCapApi.maxGovernmentTradeLevel());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        } catch (Throwable t) {
            BottleCapMod.LOGGER.warn("政府白名单对接失败：{}", t.toString());
            return false;
        }
    }

    /**
     * 按类型构造 Identifier：优先 (namespace, path) 构造器，其次单个字符串构造器，
     * 最后在静态工厂里找签名匹配的。全程按参数类型匹配，不依赖会被映射改名的字符串。
     */
    private static Object newIdentifier(Class<?> identifierType, String namespace, String path) {
        try {
            return identifierType.getConstructor(String.class, String.class)
                    .newInstance(namespace, path);
        } catch (Throwable ignored) {
            // 继续尝试其它构造方式
        }
        try {
            return identifierType.getConstructor(String.class)
                    .newInstance(namespace + ":" + path);
        } catch (Throwable ignored) {
            // 继续
        }
        for (Method method : identifierType.getMethods()) {
            if (!java.lang.reflect.Modifier.isStatic(method.getModifiers())
                    || !identifierType.equals(method.getReturnType())) {
                continue;
            }
            Class<?>[] params = method.getParameterTypes();
            try {
                if (params.length == 2 && params[0] == String.class && params[1] == String.class) {
                    return method.invoke(null, namespace, path);
                }
                if (params.length == 1 && params[0] == String.class) {
                    return method.invoke(null, namespace + ":" + path);
                }
            } catch (Throwable ignored) {
                // 换下一个候选
            }
        }
        return null;
    }

    /** 交给隔壁的判定器：是瓶盖且等级不超过配置上限。任何异常都当作"不在白名单"。 */
    public static final class CapTradePredicate implements Predicate<Object> {
        @Override
        public boolean test(Object candidate) {
            try {
                if (!(candidate instanceof ItemStack stack)) {
                    return false;
                }
                return BottleCapApi.isGovernmentTradeable(stack);
            } catch (Throwable t) {
                return false;
            }
        }
    }
}
