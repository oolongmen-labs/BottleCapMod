package com.oolongmen.bottlecapmod.press;

import com.oolongmen.bottlecapmod.BottleCapConfig;
import com.oolongmen.bottlecapmod.ModItems;
import com.oolongmen.bottlecapmod.entity.BottleCapEntity;
import com.oolongmen.bottlecapmod.item.CapMaterial;
import com.oolongmen.bottlecapmod.item.CapSourceTag;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * 瓶盖制作台的方块实体。
 *
 * 两个槽：0 = 模具（装进去就锁死，用尽即消失），1 = 原料（1 份）。
 * 状态机很简单：
 *   pending == 0 且有模具、有原料 → 吃掉 1 份原料，pending = 该材质一份的产出数；
 *   每 craft_ticks 产出一枚（先塞下方容器，塞不进去就在前方摆实体），
 *   每产出一枚按概率磨损模具一档，档位归零时模具消失、停机；
 *   pending 归零后若原料槽还有货，自动开下一批。
 *
 * 模具档次（3/2/1）只存在方块实体里：模具本身永远拿不出来，所以不需要物品 NBT。
 */
public class BottleCapPressBlockEntity extends BlockEntity implements WorldlyContainer {

    public static final int SLOT_MOLD = 0;
    public static final int SLOT_INPUT = 1;

    private static final int[] UP_AND_SIDE_SLOTS = {SLOT_MOLD, SLOT_INPUT};
    private static final int[] NO_SLOTS = {};

    /** 液压动作的节拍；具体值来自配置。 */
    private static final int PULL_INTERVAL = 10;

    private final NonNullList<ItemStack> items = NonNullList.withSize(2, ItemStack.EMPTY);

    /** 当前模具剩余档位：0 = 没有模具。 */
    private int moldTier;
    /** 本批还剩几枚没压出来。 */
    private int pending;
    /** 当前这一枚的进度（tick）。 */
    private int progress;
    /** 从上方容器拉取的节流计数。 */
    private int pullCooldown;
    /** 本批对应的材质，原料吃光后仍要记住压什么。 */
    @Nullable
    private CapMaterial active;
    /** 本批原料的所属模组命名空间；跨 tick、跨存档都跟着批次走。 */
    @Nullable
    private String activeSource;

    public BottleCapPressBlockEntity(BlockPos pos, BlockState state) {
        super(com.oolongmen.bottlecapmod.ModBlockEntities.BOTTLE_CAP_PRESS, pos, state);
    }

    // ---------------------------------------------------------------- 主循环

    public void serverTick() {
        Level level = this.level;
        if (level == null || level.isClientSide) {
            return;
        }

        if (--pullCooldown <= 0) {
            pullCooldown = PULL_INTERVAL;
            pullFromAbove(level);
        }

        if (pending <= 0 && !startBatch()) {
            return;
        }

        progress++;
        if (progress >= BottleCapConfig.pressCraftTicks()) {
            progress = 0;
            craftOne(level);
        }
    }

    /** 从正上方容器里取 1 件能用的东西；不能用就跳过这一格继续找下一格。 */
    private void pullFromAbove(Level level) {
        BlockEntity above = level.getBlockEntity(worldPosition.above());
        if (!(above instanceof Container container)) {
            return;
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (moldTier == 0 && stack.is(ModItems.BOTTLE_CAP_MOLD)) {
                if (installMold(stack)) {
                    stack.shrink(1);
                    container.setChanged();
                    return;
                }
                continue;
            }
            if (tierMoldReady() && items.get(SLOT_INPUT).isEmpty()
                    && CapMaterial.ofInput(stack) != null) {
                if (loadInput(stack)) {
                    stack.shrink(1);
                    container.setChanged();
                    return;
                }
                continue;
            }
            // 模具槽没空 / 原料槽没空 / 不是模具也不是原料：这一格跳过
        }
    }

    private boolean startBatch() {
        if (!tierMoldReady()) {
            return false;
        }
        ItemStack input = items.get(SLOT_INPUT);
        if (input.isEmpty()) {
            return false;
        }
        CapMaterial material = CapMaterial.ofInput(input);
        if (material == null) {
            items.set(SLOT_INPUT, ItemStack.EMPTY);
            setChanged();
            return false;
        }
        this.active = material;
        this.pending = Math.max(1, material.capsPerUnit());
        this.activeSource = CapSourceTag.namespaceOf(input);
        input.shrink(1);
        if (input.isEmpty()) {
            items.set(SLOT_INPUT, ItemStack.EMPTY);
        }
        this.progress = 0;
        setChanged();
        return true;
    }

    private void craftOne(Level level) {
        if (this.active == null) {
            this.pending = 0;
            return;
        }
        Item item = ModItems.capOrNull(this.active);
        if (item == null) {
            // 前置模组没装、这种瓶盖根本没注册：停机，别空转
            this.pending = 0;
            this.active = null;
            this.activeSource = null;
            setChanged();
            return;
        }

        ItemStack cap = new ItemStack(item);
        CapSourceTag.write(cap, this.activeSource);
        if (!pushBelow(level, cap)) {
            placeInFront(level, cap);
        }
        this.pending--;
        wearMold(level);
        setChanged();
    }

    /** 模具磨损：掉档；掉到 0 就消失。 */
    private void wearMold(Level level) {
        if (this.moldTier <= 0) {
            return;
        }
        if (level.random.nextDouble() >= BottleCapConfig.pressMoldWearChance()) {
            return;
        }
        this.moldTier--;
        if (this.moldTier <= 0) {
            this.moldTier = 0;
            items.set(SLOT_MOLD, ItemStack.EMPTY);
            level.playSound(null, worldPosition, SoundEvents.ITEM_BREAK, SoundSource.BLOCKS, 0.8F, 0.9F);
        } else {
            level.playSound(null, worldPosition, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.25F, 1.6F);
        }
    }

    // ---------------------------------------------------------------- 输出

    /** 塞进正下方容器的任意空格/可叠加格；塞不进去返回 false。 */
    private boolean pushBelow(Level level, ItemStack cap) {
        if (!(level.getBlockEntity(worldPosition.below()) instanceof Container container)) {
            return false;
        }
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (!container.canPlaceItem(i, cap)) {
                continue;
            }
            ItemStack slot = container.getItem(i);
            if (slot.isEmpty()) {
                container.setItem(i, cap.copy());
                container.setChanged();
                return true;
            }
            int limit = Math.min(container.getMaxStackSize(), slot.getMaxStackSize());
            if (ItemStack.isSameItemSameTags(slot, cap) && slot.getCount() < limit) {
                slot.grow(1);
                container.setChanged();
                return true;
            }
        }
        return false;
    }

    /**
     * 在机器正面摆放一枚瓶盖实体。
     * 原点被占就沿垂直于正面方向左右交替偏移，都不行才叠回原点。
     */
    private void placeInFront(Level level, ItemStack cap) {
        BlockState state = getBlockState();
        Direction facing = state.getValue(BottleCapPressBlock.FACING);
        BlockPos frontPos = worldPosition.relative(facing);
        boolean frontFree = level.getBlockState(frontPos).isAir();

        Vec3 origin = frontFree
                ? new Vec3(frontPos.getX() + 0.5D, frontPos.getY() + 0.02D, frontPos.getZ() + 0.5D)
                : new Vec3(worldPosition.getX() + 0.5D, worldPosition.getY() + 1.02D,
                        worldPosition.getZ() + 0.5D);

        Direction side = facing.getClockWise();
        double step = BottleCapConfig.pressOffsetStep();
        List<Vec3> candidates = new ArrayList<>();
        candidates.add(origin);
        for (int i = 1; i <= 3; i++) {
            candidates.add(origin.add(side.getStepX() * step * i, 0.0D, side.getStepZ() * step * i));
            candidates.add(origin.add(-side.getStepX() * step * i, 0.0D, -side.getStepZ() * step * i));
        }

        Vec3 target = origin;
        for (Vec3 candidate : candidates) {
            if (!occupied(level, candidate)) {
                target = candidate;
                break;
            }
        }

        BottleCapEntity entity = BottleCapEntity.create(level, target, cap.copy());
        level.addFreshEntity(entity);
        level.playSound(null, target.x, target.y, target.z,
                SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.2F, 1.4F);
    }

    private static boolean occupied(Level level, Vec3 pos) {
        AABB box = new AABB(pos.x - 0.18D, pos.y - 0.05D, pos.z - 0.18D,
                pos.x + 0.18D, pos.y + 0.30D, pos.z + 0.18D);
        return !level.getEntitiesOfClass(BottleCapEntity.class, box).isEmpty();
    }

    // ---------------------------------------------------------------- 交互

    /** 装模具：只有"没模具且槽位空"才成功。装进去就锁死。 */
    public boolean installMold(ItemStack stack) {
        if (this.moldTier > 0 || !items.get(SLOT_MOLD).isEmpty()) {
            return false;
        }
        if (stack.isEmpty() || !stack.is(ModItems.BOTTLE_CAP_MOLD)) {
            return false;
        }
        items.set(SLOT_MOLD, stack.copyWithCount(1));
        this.moldTier = BottleCapConfig.pressMoldTiers();
        setChanged();
        return true;
    }

    /** 装原料：原料槽必须空，且这个物品真的能压。 */
    public boolean loadInput(ItemStack stack) {
        if (!items.get(SLOT_INPUT).isEmpty()) {
            return false;
        }
        if (CapMaterial.ofInput(stack) == null) {
            return false;
        }
        items.set(SLOT_INPUT, stack.copyWithCount(1));
        setChanged();
        return true;
    }

    public Component statusMessage() {
        if (this.moldTier <= 0) {
            return Component.translatable("bottlecapmod.press.status_no_mold");
        }
        int batchSize = this.active == null ? 0 : this.active.capsPerUnit();
        int done = Math.max(0, batchSize - this.pending);
        ItemStack input = items.get(SLOT_INPUT);
        return Component.translatable("bottlecapmod.press.status",
                Component.translatable("bottlecapmod.press.tier." + this.moldTier),
                done, batchSize,
                input.isEmpty() ? Component.translatable("bottlecapmod.press.empty") : input.getHoverName());
    }

    // ---------------------------------------------------------------- 掉落

    /** 拆方块时把没压完的枚数吐出来；模具按设计一起消失。 */
    public void dropPending(Level level, BlockPos pos) {
        if (this.pending <= 0 || this.active == null) {
            return;
        }
        Item item = ModItems.capOrNull(this.active);
        if (item == null) {
            return;
        }
        int count = this.pending;
        this.pending = 0;
        while (count > 0) {
            int size = Math.min(count, item.getMaxStackSize());
            ItemStack stack = new ItemStack(item, size);
            CapSourceTag.write(stack, this.activeSource);
            double x = pos.getX() + 0.5D;
            double y = pos.getY() + 0.5D;
            double z = pos.getZ() + 0.5D;
            level.addFreshEntity(new ItemEntity(level, x, y, z, stack));
            count -= size;
        }
        setChanged();
    }

    // ---------------------------------------------------------------- 存档

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, this.items);
        tag.putInt("MoldTier", this.moldTier);
        tag.putInt("Pending", this.pending);
        tag.putInt("Progress", this.progress);
        if (this.active != null) {
            tag.putString("Active", this.active.key());
        }
        if (this.activeSource != null) {
            tag.putString("Source", this.activeSource);
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.items.clear();
        ContainerHelper.loadAllItems(tag, this.items);
        this.moldTier = tag.getInt("MoldTier");
        this.pending = tag.getInt("Pending");
        this.progress = tag.getInt("Progress");
        this.active = null;
        this.activeSource = tag.contains("Source") ? tag.getString("Source") : null;
        if (tag.contains("Active")) {
            String key = tag.getString("Active");
            for (CapMaterial material : CapMaterial.values()) {
                if (material.key().equals(key)) {
                    this.active = material;
                    break;
                }
            }
        }
    }

    // ---------------------------------------------------------------- 容器

    private boolean tierMoldReady() {
        return this.moldTier > 0;
    }

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    public boolean isEmpty() {
        return this.items.get(SLOT_MOLD).isEmpty() && this.items.get(SLOT_INPUT).isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return this.items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(this.items, slot, amount);
        if (!result.isEmpty()) {
            setChanged();
        }
        return result;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        return ContainerHelper.takeItem(this.items, slot);
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        this.items.set(slot, stack);
        if (stack.getCount() > getMaxStackSize()) {
            stack.setCount(getMaxStackSize());
        }
        setChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this, player);
    }

    @Override
    public void clearContent() {
        this.items.clear();
        this.moldTier = 0;
        this.pending = 0;
        this.progress = 0;
        this.active = null;
        setChanged();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot == SLOT_MOLD) {
            return this.moldTier == 0 && stack.is(ModItems.BOTTLE_CAP_MOLD);
        }
        if (slot == SLOT_INPUT) {
            return CapMaterial.ofInput(stack) != null;
        }
        return false;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction) {
        return direction != Direction.DOWN && canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction) {
        // 任何面都不许抽：半成品和原料都不能被漏斗拿走
        return false;
    }

    @Override
    public int[] getSlotsForFace(Direction direction) {
        return direction == Direction.DOWN ? NO_SLOTS : UP_AND_SIDE_SLOTS;
    }
}
