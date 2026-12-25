package com.sqc.nuclearsq.extractor;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public abstract class FilterMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176;
    public final BlockPos pos;
    protected final Container filters;
    protected final ContainerData data;
    private final int first, size, invStart;
    private final Block block;

    protected FilterMenu(MenuType<?> type, int id, Inventory inv, BlockPos pos, Container filters, ContainerData data, Block block,
            int filterY, int invY, Container buffer, int bufferY) {
        super(type, id);
        this.pos = pos;
        this.filters = filters;
        this.data = data;
        this.block = block;
        if (buffer != null) {
            int bx = (WIDTH - buffer.getContainerSize() * 18) / 2 + 1;
            for (int i = 0; i < buffer.getContainerSize(); i++) addSlot(new Slot(buffer, i, bx + i * 18, bufferY));
        }
        first = slots.size();
        size = filters.getContainerSize();
        int x0 = (WIDTH - size * 18) / 2 + 1;
        for (int i = 0; i < size; i++) {
            addSlot(new Slot(filters, i, x0 + i * 18, filterY) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player player) {
                    return false;
                }
            });
        }
        invStart = slots.size();
        int px = (WIDTH - 162) / 2 + 1;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, px + c * 18, invY + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, px + c * 18, invY + 58));
        addDataSlots(data);
    }

    public int filterStart() { return first; }
    public int filterCount() { return size; }
    public int invStart() { return invStart; }
    public int value(int i) { return data.get(i); }

    public boolean hasFilter() {
        for (int i = 0; i < size; i++) if (!filters.getItem(i).isEmpty()) return true;
        return false;
    }

    private void setFilter(int slot, ItemStack stack) {
        if (!stack.isEmpty()) for (int i = 0; i < size; i++) if (i != slot && ItemStack.isSameItem(filters.getItem(i), stack)) return;
        filters.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player player) {
        if (slotId >= first && slotId < first + size) {
            if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) setFilter(slotId - first, type == ClickType.QUICK_MOVE ? ItemStack.EMPTY : getCarried());
            return;
        }
        super.clicked(slotId, button, type, player);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != filters && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack st = slot.getItem();
        if (st.isEmpty() || (index >= first && index < first + size)) return ItemStack.EMPTY;
        if (index < first) {
            ItemStack copy = st.copy();
            if (!moveItemStackTo(st, invStart, slots.size(), true)) return ItemStack.EMPTY;
            slot.setChanged();
            return copy;
        }
        if (first > 0) {
            ItemStack copy = st.copy();
            if (moveItemStackTo(st, 0, first, false)) {
                slot.setChanged();
                return copy;
            }
        }
        for (int i = 0; i < size; i++) if (ItemStack.isSameItem(filters.getItem(i), st)) return ItemStack.EMPTY;
        for (int i = 0; i < size; i++) {
            if (filters.getItem(i).isEmpty()) {
                setFilter(i, st);
                break;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).is(block) && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }
}
