package com.sqc.nuclearsq.quarry;

import com.sqc.nuclearsq.machine.big.QuarryCore;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class QuarryMenu extends AbstractContainerMenu {
    public static final int DATA = 12, CHIP_SLOTS = QuarryCore.CHIPS.length, OUT_SLOTS = 9, OWN = CHIP_SLOTS + OUT_SLOTS;
    public static final int W = 240, CHIP_X = 9, CHIP_STEP = 22, CHIP_Y = 114, OUT_X = 170, OUT_Y = 52, INV_Y = 146;
    public static final int INV_X = (W - 9 * 18) / 2 + 1;

    public final BlockPos pos;
    private final boolean server;
    private final ContainerData data;
    private final ContainerLevelAccess access;

    private final class ChipSlot extends Slot {
        private final QuarryModule kind;

        ChipSlot(Container c, int i, int x, int y) {
            super(c, i, x, y);
            this.kind = QuarryCore.CHIPS[i];
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return QuarryModuleItem.kindOf(stack) == kind;
        }

        @Override
        public int getMaxStackSize() {
            return Math.max(1, data.get(10));
        }

        @Override
        public int getMaxStackSize(ItemStack stack) {
            return getMaxStackSize();
        }
    }

    public QuarryMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, false, new SimpleContainer(CHIP_SLOTS), new ItemStackHandler(OUT_SLOTS), new SimpleContainerData(DATA), pos);
    }

    public QuarryMenu(int id, Inventory inv, BlockPos pos, Container chips, IItemHandler out, ContainerData data) {
        this(id, inv, true, chips, out, data, pos);
    }

    private QuarryMenu(int id, Inventory inv, boolean server, Container chips, IItemHandler out, ContainerData data, BlockPos pos) {
        super(QuarryRegistry.MENU.get(), id);
        this.server = server;
        this.pos = pos;
        this.data = data;
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);
        for (int i = 0; i < CHIP_SLOTS; i++) addSlot(new ChipSlot(chips, i, CHIP_X + i * CHIP_STEP, CHIP_Y));
        for (int i = 0; i < OUT_SLOTS; i++) {
            addSlot(new SlotItemHandler(out, i, OUT_X + (i % 3) * 18, OUT_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }
            });
        }
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, INV_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 58));
        addDataSlots(data);
    }

    public int data(int i) {
        return data.get(i);
    }

    public int data32(int hi) {
        return (data.get(hi) & 0xFFFF) << 16 | (data.get(hi + 1) & 0xFFFF);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack st = slot.getItem();
        if (st.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = st.copy();
        if (!(index < OWN ? moveItemStackTo(st, OWN, slots.size(), true) : moveItemStackTo(st, 0, CHIP_SLOTS, false))) return ItemStack.EMPTY;
        if (st.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return !server || stillValid(access, player, player.level().getBlockState(pos).getBlock());
    }
}
