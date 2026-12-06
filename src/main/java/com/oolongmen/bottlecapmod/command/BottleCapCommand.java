package com.oolongmen.bottlecapmod.command;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.Commands;

/**
 * 模组全部调试命令的唯一根：{@code /bottlecap <分区> <操作>}。
 *
 * <p>各分区自己提供子树，根只在这里拼一次，避免多处 register 同一个 literal 互相冲突。
 */
public final class BottleCapCommand {

    private BottleCapCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("bottlecap")
                        .then(BoxCommand.node())
                        .then(CapCommand.node())));
    }
}
