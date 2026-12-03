package com.oolongmen.bottlecapmod.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.oolongmen.bottlecapmod.item.BottleCapItem;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import com.oolongmen.bottlecapmod.item.CapSourceTag;
import com.oolongmen.bottlecapmod.item.CapTagSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * {@code /bottlecap cap} 子树：瓶盖自身状态的诊断入口。
 *
 * <p>和玩家看到的物品名走同一段读取逻辑（{@link CapSourceTag} + {@link CapTagSource}
 * + {@link BottleCapItem#getName}），所以这里打印出来的显示名就是玩家在背包里看到的那个。
 */
public final class CapCommand {

    private CapCommand() {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("cap")
                .then(Commands.literal("info").executes(CapCommand::info));
    }

    /** 打印手持瓶盖：材质、标签、NBT 记录、最终显示名。 */
    private static int info(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof BottleCapItem capItem)) {
            ctx.getSource().sendFailure(Component.literal(
                    "主手不是瓶盖 / Main hand is not a bottle cap"));
            return 0;
        }

        CapMaterial material = capItem.material();
        String tag = material.tag() == null ? "none" : material.tag();
        String raw = CapSourceTag.read(stack);
        String resolved = raw != null
                ? CapTagSource.displayName(raw)
                : CapTagSource.sourceMod(material);

        ctx.getSource().sendSuccess(() -> Component.literal(
                "材质 " + material.key() + "，标签 " + tag + "，NBT 来源 "
                        + (raw == null ? "无" : raw) + "，解析 " + (resolved == null ? "无" : resolved)
                        + " / material " + material.key() + ", tag " + tag + ", source "
                        + (raw == null ? "none" : raw) + ", resolved "
                        + (resolved == null ? "none" : resolved)), false);
        ctx.getSource().sendSuccess(() -> Component.literal(
                "显示名 " + stack.getHoverName().getString()
                        + " / shown name " + stack.getHoverName().getString()), false);
        return 1;
    }
}
