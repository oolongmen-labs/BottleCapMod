package com.oolongmen.bottlecapmod.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import com.oolongmen.bottlecapmod.item.MoonlightBoxStorage;
import com.oolongmen.bottlecapmod.menu.MoonlightBoxMenu;
import com.oolongmen.bottlecapmod.menu.MoonlightBoxOpener;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 服务端调试命令，统一挂在 {@code /bottlecap} 下，宝盒相关的都在 {@code /bottlecap box}。
 *
 * <p>每一条都调玩家 GUI 用的同一份代码：
 * <ul>
 *   <li>{@code open}    → {@link MoonlightBoxOpener#open}（等同于客户端按 E 之后服务端做的事）</li>
 *   <li>{@code dump}    → {@link MoonlightBoxStorage} 的读视图</li>
 *   <li>{@code put}     → {@link MoonlightBoxMenu#quickMoveStack}（等同于玩家 shift 点击）</li>
 *   <li>{@code take}    → {@link MoonlightBoxStorage#extractOne}（等同于玩家把物品拖出槽位）</li>
 *   <li>{@code moveall} → 同样走 {@code quickMoveStack}，但方向反过来</li>
 * </ul>
 */
public final class BoxCommand {

    private BoxCommand() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("bottlecap")
                        .then(Commands.literal("box")
                                .then(Commands.literal("open").executes(BoxCommand::open))
                                .then(Commands.literal("dump").executes(BoxCommand::dump))
                                .then(Commands.literal("put")
                                        .then(Commands.argument("count", IntegerArgumentType.integer(1, 63))
                                                .executes(BoxCommand::put)))
                                .then(Commands.literal("take")
                                        .then(Commands.argument("slot", IntegerArgumentType.integer(0, 62))
                                                .executes(BoxCommand::take)
                                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 63))
                                                        .executes(BoxCommand::take))))
                                .then(Commands.literal("moveall").executes(BoxCommand::moveAll)))));
    }

    // ---------------------------------------------------------------- 子命令

    private static int open(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack box = heldBox(player);
        if (box == null) {
            ctx.getSource().sendFailure(Component.literal("手上没有月光宝盒 / No moonlight box in hand"));
            return 0;
        }
        MoonlightBoxOpener.open(player, box);
        ctx.getSource().sendSuccess(() -> Component.literal("已为 " + player.getName().getString()
                + " 打开月光宝盒界面（容量 " + MoonlightBoxItem.capacity(box)
                + "，行数 " + (MoonlightBoxItem.capacity(box) / MoonlightBoxStorage.COLS) + "） / "
                + "Opened moonlight box for " + player.getName().getString()
                + " (capacity " + MoonlightBoxItem.capacity(box)
                + ", " + (MoonlightBoxItem.capacity(box) / MoonlightBoxStorage.COLS) + " rows)"), false);
        return 1;
    }

    private static int dump(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack box = heldBox(player);
        if (box == null) {
            ctx.getSource().sendFailure(Component.literal("手上没有月光宝盒 / No moonlight box in hand"));
            return 0;
        }
        MoonlightBoxStorage storage = new MoonlightBoxStorage(box);
        ctx.getSource().sendSuccess(() -> Component.literal("容量 " + storage.getContainerSize()
                + " / " + storage.rows() + " 行，已存 " + storage.count() + " 枚 / "
                + "Capacity " + storage.getContainerSize()
                + ", " + storage.rows() + " rows, " + storage.count() + " stored"), false);
        for (int i = 0; i < storage.getContainerSize(); i++) {
            ItemStack stack = storage.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            int slot = i;
            ctx.getSource().sendSuccess(() -> Component.literal("  [" + slot + "] " + stack.getHoverName().getString()), false);
        }
        return storage.count();
    }

    /** 等同于玩家在背包里 shift 点击瓶盖 —— 走菜单的转移逻辑。 */
    private static int put(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack box = heldBox(player);
        if (box == null) {
            ctx.getSource().sendFailure(Component.literal("手上没有月光宝盒 / No moonlight box in hand"));
            return 0;
        }
        int want = IntegerArgumentType.getInteger(ctx, "count");
        MoonlightBoxStorage storage = new MoonlightBoxStorage(box);
        MoonlightBoxMenu menu = new MoonlightBoxMenu(0, player.getInventory(), storage);

        int moved = 0;
        for (int i = menu.slots.size() - 1; i >= menu.boxSlots() && moved < want; i--) {
            int before = storage.count();
            menu.quickMoveStack(player, i);
            moved += storage.count() - before;
        }
        int total = moved;
        ctx.getSource().sendSuccess(() -> Component.literal("存入 " + total + " 枚，当前 "
                + storage.count() + "/" + storage.getContainerSize()
                + " / Stored " + total + ", now "
                + storage.count() + "/" + storage.getContainerSize()), false);
        return moved;
    }

    /** 等同于玩家从槽位里把物品拖出来。 */
    private static int take(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack box = heldBox(player);
        if (box == null) {
            ctx.getSource().sendFailure(Component.literal("手上没有月光宝盒 / No moonlight box in hand"));
            return 0;
        }
        int slot = IntegerArgumentType.getInteger(ctx, "slot");
        int count = hasArg(ctx, "count") ? IntegerArgumentType.getInteger(ctx, "count") : 1;
        MoonlightBoxStorage storage = new MoonlightBoxStorage(box);
        int taken = 0;
        for (int i = 0; i < count; i++) {
            ItemStack stack = storage.extractOne(slot);
            if (stack.isEmpty()) {
                break;
            }
            player.getInventory().placeItemBackInInventory(stack);
            taken++;
        }
        int got = taken;
        if (got == 0) {
            ctx.getSource().sendFailure(Component.literal("槽位 " + slot + " 是空的 / Slot " + slot + " is empty"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("取出 " + got + " 枚，当前 "
                + storage.count() + "/" + storage.getContainerSize()
                + " / Took " + got + ", now "
                + storage.count() + "/" + storage.getContainerSize()), false);
        return taken;
    }

    private static int moveAll(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ItemStack box = heldBox(player);
        if (box == null) {
            ctx.getSource().sendFailure(Component.literal("手上没有月光宝盒 / No moonlight box in hand"));
            return 0;
        }
        MoonlightBoxStorage storage = new MoonlightBoxStorage(box);
        MoonlightBoxMenu menu = new MoonlightBoxMenu(0, player.getInventory(), storage);
        int before = storage.count();
        for (int i = 0; i < menu.boxSlots(); i++) {
            menu.quickMoveStack(player, i);
        }
        int moved = before - storage.count();
        ctx.getSource().sendSuccess(() -> Component.literal("倒出 " + moved + " 枚，盒子剩 "
                + storage.count() + "/" + storage.getContainerSize()
                + " / Emptied " + moved + ", box now "
                + storage.count() + "/" + storage.getContainerSize()), false);
        return moved;
    }

    // ---------------------------------------------------------------- 工具

    private static boolean hasArg(CommandContext<CommandSourceStack> ctx, String name) {
        try {
            ctx.getArgument(name, Integer.class);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static ItemStack heldBox(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof MoonlightBoxItem) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof MoonlightBoxItem) {
            return off;
        }
        return null;
    }
}
