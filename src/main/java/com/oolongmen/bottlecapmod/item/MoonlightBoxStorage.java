package com.oolongmen.bottlecapmod.item;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 月光宝盒的容器视图：把物品 NBT 读成 capacity 个槽位，改动立刻写回同一个 ItemStack。
 *
 * <p>这是唯一一份"盒子怎么存东西"的实现。玩家拖拽（{@code Slot} → {@link Container}）、
 * shift 转移（{@code AbstractContainerMenu#quickMoveStack} 走 {@code Slot.mayPlace}）、
 * 以及 {@code /bottlecap box} 调试命令，全部落在这一层，规则不会出现两套。
 *
 * <p>槽位是<b>定位</b>的：容量 27 就有 27 个格子，物品停在哪格就是哪格。
 * 旧存档里的紧凑列表（3 枚 = 列表长度 3）读进来正好占前 3 格，向后兼容。
 */
public class MoonlightBoxStorage implements Container {

    /** 一行 9 格。 */
    public static final int COLS = 9;

    private final ItemStack box;
    private final int size;
    private final NonNullList<ItemStack> items;

    /** 服务端：从盒子的物品 NBT 建视图。 */
    public MoonlightBoxStorage(ItemStack box) {
        this(box, MoonlightBoxItem.capacity(box));
    }

    private MoonlightBoxStorage(ItemStack box, int size) {
        this.box = box;
        this.size = Math.max(COLS, size);
        this.items = NonNullList.withSize(this.size, ItemStack.EMPTY);
        if (writable()) {
            load();
        }
    }

    /** 客户端：只按行数建空壳，内容由服务端的槽位同步包填进来。 */
    public static MoonlightBoxStorage detached(int rows) {
        return new MoonlightBoxStorage(ItemStack.EMPTY, Math.max(1, rows) * COLS);
    }

    public ItemStack box() {
        return box;
    }

    public int rows() {
        return Math.max(1, (size + COLS - 1) / COLS);
    }

    /** 有真实物品栈才算可写；客户端空壳不写。 */
    private boolean writable() {
        return !box.isEmpty();
    }

    private void load() {
        ListTag list = MoonlightBoxItem.items(box);
        for (int i = 0; i < Math.min(list.size(), size); i++) {
            ItemStack stack = ItemStack.of(list.getCompound(i));
            items.set(i, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        }
    }

    // ---------------------------------------------------------------- 规则

    /** 这枚东西能不能进盒子：瓶盖 + 等级范围内 + 还有空位。 */
    public boolean accepts(ItemStack candidate) {
        int slot = firstEmpty();
        return slot >= 0 && mayPlaceAt(slot, candidate);
    }

    /** 指定槽位能不能放这枚东西（拖拽、shift、命令共用；不看是否已满）。 */
    public boolean mayPlaceAt(int slot, ItemStack candidate) {
        if (slot < 0 || slot >= size) {
            return false;
        }
        if (candidate.isEmpty() || !(candidate.getItem() instanceof BottleCapItem cap)) {
            return false;
        }
        if (box.getItem() instanceof MoonlightBoxItem item) {
            return item.tier().canStore(cap.material());
        }
        // 客户端空壳不做等级判断；服务端容器一定带真实盒子，会再校验一次。
        return true;
    }

    public int firstEmpty() {
        for (int i = 0; i < size; i++) {
            if (items.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public int lastFilled() {
        for (int i = size - 1; i >= 0; i--) {
            if (!items.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    public int count() {
        int n = 0;
        for (int i = 0; i < size; i++) {
            if (!items.get(i).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    /** 塞一枚到第一个空位，返回落到的槽；满或不合规返回 -1。 */
    public int insertOne(ItemStack candidate) {
        if (!accepts(candidate)) {
            return -1;
        }
        int slot = firstEmpty();
        if (slot < 0) {
            return -1;
        }
        items.set(slot, candidate.copyWithCount(1));
        setChanged();
        return slot;
    }

    /** 从指定槽取一枚。 */
    public ItemStack extractOne(int slot) {
        if (slot < 0 || slot >= size) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = items.get(slot);
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        items.set(slot, ItemStack.EMPTY);
        setChanged();
        return stack.copyWithCount(1);
    }

    /** 取最靠后的一枚（对应旧的"后进先出"）。 */
    public ItemStack extractLast() {
        int slot = lastFilled();
        return slot < 0 ? ItemStack.EMPTY : extractOne(slot);
    }

    // ---------------------------------------------------------------- Container

    @Override
    public int getContainerSize() {
        return size;
    }

    @Override
    public boolean isEmpty() {
        return count() == 0;
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot >= 0 && slot < size ? items.get(slot) : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        if (slot < 0 || slot >= size || amount <= 0) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = items.get(slot);
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int take = Math.min(amount, stack.getCount());
        ItemStack result = stack.split(take);
        if (stack.isEmpty()) {
            items.set(slot, ItemStack.EMPTY);
        }
        setChanged();
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        if (slot < 0 || slot >= size) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = items.get(slot);
        items.set(slot, ItemStack.EMPTY);
        return stack;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= size) {
            return;
        }
        items.set(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        setChanged();
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public void setChanged() {
        flush();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void startOpen(Player player) {
    }

    @Override
    public void stopOpen(Player player) {
        flush();
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < size; i++) {
            items.set(i, ItemStack.EMPTY);
        }
        setChanged();
    }

    /** 把 63 个槽位写回物品 NBT（全空则去掉 Items 标签）。 */
    public void flush() {        if (!writable()) {
            return;
        }
        MoonlightBoxItem.writeSlots(box, items);
    }
}
