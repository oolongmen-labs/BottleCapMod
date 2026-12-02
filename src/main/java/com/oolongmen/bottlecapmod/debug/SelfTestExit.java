package com.oolongmen.bottlecapmod.debug;

import com.oolongmen.bottlecapmod.BottleCapMod;
import net.minecraft.server.MinecraftServer;

/**
 * 自检跑完自动关服。
 *
 * <p>关服原因：自检是无人值守的，如果不自己退出，只能靠外部 {@code timeout} 杀进程；
 * 而 Gradle 9 在 {@code --no-daemon} 且带 jvmargs 时会 fork 一个单次守护进程，
 * 客户端被 SIGTERM 后守护进程还活着、继续占着 journal/jars/modules 的锁，
 * 下一次构建就会卡在「Timeout waiting to lock journal cache」上报失败。
 *
 * <p>想自检完继续进服手动看效果，加 {@code -Dbottlecap.selftest.keepalive=true}。
 */
public final class SelfTestExit {

    private SelfTestExit() {
    }

    public static void schedule(MinecraftServer server) {
        if (Boolean.getBoolean("bottlecap.selftest.keepalive")) {
            BottleCapMod.LOGGER.info("[selftest] keepalive=true，自检结束后不关服");
            return;
        }
        BottleCapMod.LOGGER.info("[selftest] 自检结束，关闭服务器（keepalive=true 可保留）");
        server.execute(() -> server.halt(false));
    }
}
