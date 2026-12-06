package com.oolongmen.bottlecapmod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import com.oolongmen.bottlecapmod.BottleCapConfig;


import com.oolongmen.bottlecapmod.terrain.TerrainPlacer;
import com.oolongmen.bottlecapmod.terrain.TerrainType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 月光宝盒：一个可以装瓶盖的容器，交互逻辑照抄收纳袋，但只在物品栏界面里生效。
 *
 * 右键方块 = 把它放置成场地地形（useOn），整份 NBT 跟着零件走；
 * 物品栏内的存取只走 GUI 覆写，两者互不干扰。
 *
 * NBT：
 *   Capacity : int     容量（8 起，每级 +8，上限 64），缺省按 8 算
 *   Items    : ListTag 每个元素是一枚瓶盖的 ItemStack 数据（Count 恒为 1）
 *
 * 容量按"枚数"计；瓶盖不可堆叠，一枚正好占一格。
 */
public class MoonlightBoxItem extends Item {

    public static final String TAG_CAPACITY = "Capacity";
    public static final String TAG_ITEMS = "Items";

    // 容量相关的数值全部来自 config/bottlecapmod.json，这里是默认值文档：
    // 初始 9 / 每次扩容 +9 / 上限 63（见 BottleCapConfig#boxDefaultCapacity 等）。

    private final MoonlightBoxTier tier;

    public MoonlightBoxItem(MoonlightBoxTier tier, Item.Properties properties) {
        super(properties);
        this.tier = tier;
    }

    public MoonlightBoxTier tier() {
        return tier;
    }

    // ---------------------------------------------------------------- 放置成地形

    /**
     * 右键方块 = 把这个盒子放到地上，成为一块"场地地形"零件。
     *
     * 盒子的整份 NBT（容量 + 里面的瓶盖）会作为零件的 data 一起存下去，
     * 拆掉地形时原样还原成一枚物品，内容不丢。
     * 物品栏里的存取仍然只走 GUI（overrideStackedOnOther / overrideOtherStackedOnMe），两边不冲突。
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        CompoundTag data = context.getItemInHand().save(new CompoundTag());
        return TerrainPlacer.place(context, TerrainType.MOONLIGHT_BOX, data, SoundEvents.BUNDLE_INSERT);
    }

    // ---------------------------------------------------------------- 数据读写

    /**
     * 盒子的实际容量。存档里的值会先向上对齐到"初始 + N 个扩容步长"，再夹进上限。
     *
     * <p>对齐是为了兼容旧存档：旧版盒子记的是 8 / 16 / 24…，在新设计（9 起、每次 +9）下
     * 会显示成 9 / 18 / 27…，不会出现 16 这种"半档"容量。
     */
    public static int capacity(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        int fallback = BottleCapConfig.boxDefaultCapacity();
        int step = BottleCapConfig.boxCapacityStep();
        int max = BottleCapConfig.boxMaxCapacity();
        int value = tag == null ? 0 : tag.getInt(TAG_CAPACITY);
        if (value <= 0) {
            value = fallback;
        }
        if (step > 0 && value > fallback) {
            int steps = (value - fallback + step - 1) / step;
            value = fallback + steps * step;
        }
        return Math.max(fallback, Math.min(value, max));
    }

    public static ListTag items(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag == null) {
            return new ListTag();
        }
        return tag.getList(TAG_ITEMS, Tag.TAG_COMPOUND);
    }

    private static void writeItems(ItemStack stack, ListTag list) {
        CompoundTag tag = stack.getOrCreateTag();
        if (list.isEmpty()) {
            tag.remove(TAG_ITEMS);
        } else {
            tag.put(TAG_ITEMS, list);
        }
    }

    /** 实际装了几枚（跳过空槽，兼容定位存储后的空条目）。 */
    public static int size(ItemStack stack) {
        ListTag list = items(stack);
        int n = 0;
        for (int i = 0; i < list.size(); i++) {
            if (!ItemStack.of(list.getCompound(i)).isEmpty()) {
                n++;
            }
        }
        return n;
    }

    /**
     * 按槽位顺序整体写回。槽位是定位的：空槽写成空 compound，读回时当空气。
     * 全空则直接删掉 Items 标签，不留 63 个空串。
     */
    public static void writeSlots(ItemStack box, List<ItemStack> slots) {
        ListTag list = new ListTag();
        boolean any = false;
        for (ItemStack stack : slots) {
            if (stack == null || stack.isEmpty()) {
                list.add(new CompoundTag());
            } else {
                any = true;
                list.add(stack.copyWithCount(1).save(new CompoundTag()));
            }
        }
        writeItems(box, any ? list : new ListTag());
    }

    public static boolean isFull(ItemStack stack) {
        return size(stack) >= capacity(stack);
    }

    /** 把容量夹到合法范围并写回；扩容配方用。 */
    public static void setCapacity(ItemStack stack, int value) {
        int fallback = BottleCapConfig.boxDefaultCapacity();
        int clamped = Math.max(fallback, Math.min(BottleCapConfig.boxMaxCapacity(), value));
        stack.getOrCreateTag().putInt(TAG_CAPACITY, clamped);
    }

    // ---------------------------------------------------------------- 存取

    /** 这枚瓶盖能不能放进这个盒子：得是瓶盖、没满、且在等级可存范围内。 */
    public boolean canStore(ItemStack box, ItemStack candidate) {
        if (candidate.isEmpty()) {
            return false;
        }
        if (!(candidate.getItem() instanceof BottleCapItem cap)) {
            return false;
        }
        if (isFull(box)) {
            return false;
        }
        return tier.canStore(cap.material());
    }

    /** 放入一枚（只放一枚，调用方负责从原栈里扣）。落到第一个空槽。 */
    public boolean insertOne(ItemStack box, ItemStack candidate) {
        return new MoonlightBoxStorage(box).insertOne(candidate) >= 0;
    }

    /** 取出一枚（最靠后的非空槽），空盒返回 EMPTY。 */
    public ItemStack removeOne(ItemStack box) {
        return new MoonlightBoxStorage(box).extractLast();
    }

    // ---------------------------------------------------------------- 物品栏交互

    /**
     * 手上的盒子（光标）右键点到别的格子：
     * 空格子 -> 掏一枚出来放到格子里；有瓶盖的格子 -> 把那一枚吸进盒子。
     */
    @Override
    public boolean overrideStackedOnOther(ItemStack stack, Slot slot, ClickAction action, Player player) {
        if (stack.getCount() != 1 || action != ClickAction.SECONDARY) {
            return false;
        }
        ItemStack slotStack = slot.getItem();
        if (slotStack.isEmpty()) {
            ItemStack taken = removeOne(stack);
            if (!taken.isEmpty()) {
                playSound(player, SoundEvents.BUNDLE_REMOVE_ONE);
                slot.setByPlayer(taken);
            }
        } else if (canStore(stack, slotStack)) {
            ItemStack one = slot.safeTake(1, 1, player);
            if (!one.isEmpty() && insertOne(stack, one)) {
                playSound(player, SoundEvents.BUNDLE_INSERT);
            } else if (!one.isEmpty()) {
                // 放不进去就还回格子
                slot.setByPlayer(one);
            }
        }
        return true;
    }

    /**
     * 格子里的盒子被光标右键：
     * 光标空 -> 掏一枚到光标；光标拿着瓶盖 -> 存一枚进去。
     */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action,
                                            Player player, SlotAccess access) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player)) {
            return false;
        }
        if (other.isEmpty()) {
            ItemStack taken = removeOne(stack);
            if (!taken.isEmpty()) {
                playSound(player, SoundEvents.BUNDLE_REMOVE_ONE);
                access.set(taken);
            }
        } else if (canStore(stack, other)) {
            if (insertOne(stack, other)) {
                other.shrink(1);
                playSound(player, SoundEvents.BUNDLE_INSERT);
            }
        }
        return true;
    }

    private static void playSound(Player player, SoundEvent event) {
        player.playSound(event, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
    }

    // ---------------------------------------------------------------- 表现

    @Override
    public void onDestroyed(ItemEntity entity) {
        ListTag list = items(entity.getItem());
        if (list.isEmpty()) {
            return;
        }
        Level level = entity.level();
        for (int i = 0; i < list.size(); i++) {
            ItemStack content = ItemStack.of(list.getCompound(i));
            if (content.isEmpty()) {
                continue;
            }
            Containers.dropItemStack(level, entity.getX(), entity.getY(), entity.getZ(), content);
        }
        entity.playSound(SoundEvents.BUNDLE_DROP_CONTENTS, 0.8F,
                0.8F + level.getRandom().nextFloat() * 0.4F);
        writeItems(entity.getItem(), new ListTag());
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return size(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        int capacity = capacity(stack);
        return Math.round(13.0F * size(stack) / capacity);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xC9A0FF;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        int size = size(stack);
        int capacity = capacity(stack);
        tooltip.add(Component.translatable("bottlecapmod.moonlight_box.capacity", size, capacity)
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("bottlecapmod.moonlight_box.store_range",
                        tier.topStorable().materialNameKey())
                .withStyle(ChatFormatting.DARK_GRAY));

        if (size == 0) {
            return;
        }
        // 按种类汇总，避免 64 行刷屏
        Map<String, Integer> counts = new LinkedHashMap<>();
        ListTag list = items(stack);
        for (int i = 0; i < list.size(); i++) {
            ItemStack content = ItemStack.of(list.getCompound(i));
            if (content.isEmpty()) {
                continue;
            }
            String name = content.getHoverName().getString();
            counts.merge(name, content.getCount(), Integer::sum);
        }
        List<Component> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            lines.add(Component.literal(entry.getKey() + " ×" + entry.getValue()));
        }
        if (!lines.isEmpty()) {
            tooltip.add(Component.empty());
            tooltip.addAll(lines);
        }
    }

    /** 供别处（如后续的放置功能）统一取出内容用。 */
    public List<ItemStack> contents(ItemStack stack) {
        List<ItemStack> result = new ArrayList<>();
        ListTag list = items(stack);
        for (int i = 0; i < list.size(); i++) {
            ItemStack content = ItemStack.of(list.getCompound(i));
            if (!content.isEmpty()) {
                result.add(content);
            }
        }
        return result;
    }
}
