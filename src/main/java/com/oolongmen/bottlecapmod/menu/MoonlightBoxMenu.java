package com.oolongmen.bottlecapmod.menu;

import com.oolongmen.bottlecapmod.ModMenus;
import com.oolongmen.bottlecapmod.item.MoonlightBoxItem;
import com.oolongmen.bottlecapmod.item.MoonlightBoxStorage;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * 月光宝盒的箱子式界面：上面 rows×9 格存瓶盖，下面玩家背包 27 + 快捷栏 9。
 *
 * <p>布局与数值完全照抄原版 {@code ChestMenu}（槽位 8 + c*18 / 18 + r*18，
 * 玩家区 103 + r*18 + i，高度 114 + rows*18），所以用原版箱子贴图切片平铺就是像素对齐的。
 *
 * <p>所有"能不能放"的判断都问 {@link MoonlightBoxStorage}，玩家拖拽、shift 转移、
 * 调试命令走的是同一份规则。
 */
public class MoonlightBoxMenu extends AbstractContainerMenu {

    public static final int COLS = MoonlightBoxStorage.COLS;

    private final Container container;
    private final int rows;

    /** 服务端：绑定真实盒子。 */
    public MoonlightBoxMenu(int syncId, Inventory playerInventory, MoonlightBoxStorage storage) {
        super(ModMenus.MOONLIGHT_BOX, syncId);
        this.container = storage;
        this.rows = storage.rows();

        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < COLS; col++) {
                this.addSlot(new BoxSlot(storage, col + row * COLS, 8 + col * 18, 18 + row * 18));
            }
        }
        int offset = (rows - 4) * 18;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < COLS; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 103 + row * 18 + offset));
            }
        }
        for (int col = 0; col < COLS; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 161 + offset));
        }
    }

    /**
     * 客户端：原版 {@code OpenScreen} 包只会给 syncId + 背包，拿不到容量。
     * 但客户端玩家手上就拿着这个盒子，行数直接从手里的栈读，不需要额外网络字段。
     */
    public MoonlightBoxMenu(int syncId, Inventory playerInventory) {
        this(syncId, playerInventory, MoonlightBoxStorage.detached(rowsOf(playerInventory.player)));
    }

    private static int rowsOf(Player player) {
        if (player == null) {
            return 1;
        }
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof MoonlightBoxItem) {
            return Math.max(1, MoonlightBoxItem.capacity(main) / COLS);
        }
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof MoonlightBoxItem) {
            return Math.max(1, MoonlightBoxItem.capacity(off) / COLS);
        }
        return 1;
    }

    public int rows() {
        return rows;
    }

    public int boxSlots() {
        return rows * COLS;
    }

    @Override
    public boolean stillValid(Player player) {
        if (!(container instanceof MoonlightBoxStorage storage)) {
            return false;
        }
        ItemStack box = storage.box();
        if (box.isEmpty()) {
            return false;
        }
        // 盒子必须还在玩家背包里（同一个物品实例）。
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack == box || ItemStack.matches(stack, box)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        boolean fromBox = index < boxSlots();

        boolean moved = fromBox
                ? this.moveItemStackTo(stack, boxSlots(), this.slots.size(), true)
                : this.moveItemStackTo(stack, 0, boxSlots(), false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    /** 上区槽位：只收瓶盖，且受盒子等级限制。 */
    public static class BoxSlot extends Slot {

        private final MoonlightBoxStorage storage;

        public BoxSlot(MoonlightBoxStorage storage, int index, int x, int y) {
            super(storage, index, x, y);
            this.storage = storage;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return storage.mayPlaceAt(this.getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }
}
