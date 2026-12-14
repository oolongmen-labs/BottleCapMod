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
 *
 * <p>反馈全部走 {@link Component#translatable}，文案在 lang 文件里。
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
            ctx.getSource().sendFailure(Component.translatable("bottlecapmod.command.not_cap"));
            return 0;
        }

        CapMaterial material = capItem.material();
        String tag = material.tag() == null ? "none" : material.tag();
        String raw = CapSourceTag.read(stack);
        String resolved = raw != null
                ? CapTagSource.displayName(raw)
                : CapTagSource.sourceMod(material);

        Component rawText = raw == null
                ? Component.translatable("bottlecapmod.command.none")
                : Component.literal(raw);
        Component resolvedText = resolved == null
                ? Component.translatable("bottlecapmod.command.none")
                : Component.literal(resolved);

        ctx.getSource().sendSuccess(() -> Component.translatable("bottlecapmod.command.cap_info",
                Component.literal(material.key()), Component.literal(tag), rawText, resolvedText), false);
        ctx.getSource().sendSuccess(() -> Component.translatable("bottlecapmod.command.cap_name",
                stack.getHoverName()), false);
        return 1;
    }
}