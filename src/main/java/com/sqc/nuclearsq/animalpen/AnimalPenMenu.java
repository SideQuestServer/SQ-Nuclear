package com.sqc.nuclearsq.animalpen;

import com.sqc.nuclearsq.machine.big.AnimalPen;
import com.sqc.nuclearsq.machine.big.AnimalPenCore;

import net.minecraft.core.BlockPos;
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

public class AnimalPenMenu extends AbstractContainerMenu {
    public static final int DATA = 14;
    public static final int FEED = AnimalPenCore.FEED_SLOTS, OUT = AnimalPenCore.OUT_SLOTS, OWN = FEED + OUT;
    public static final int W = 252, SLOT_Y = 94, FEED_X = 13, OUT_X = 79, INV_Y = 164;
    public static final int INV_X = (W - 9 * 18) / 2 + 1;

    public final BlockPos pos;
    private final boolean server;
    private final ContainerData data;
    private final ContainerLevelAccess access;

    public AnimalPenMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, false, new ItemStackHandler(FEED), new ItemStackHandler(OUT), new SimpleContainerData(DATA), pos);
    }

    public AnimalPenMenu(int id, Inventory inv, BlockPos pos, IItemHandler feed, IItemHandler out, ContainerData data) {
        this(id, inv, true, feed, out, data, pos);
    }

    private AnimalPenMenu(int id, Inventory inv, boolean server, IItemHandler feed, IItemHandler out, ContainerData data, BlockPos pos) {
        super(AnimalPenRegistry.MENU.get(), id);
        this.server = server;
        this.pos = pos;
        this.data = data;
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);
        for (int i = 0; i < FEED; i++) {
            addSlot(new SlotItemHandler(feed, i, FEED_X + (i % 3) * 18, SLOT_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return AnimalPen.isFeed(kind(), stack);
                }
            });
        }
        for (int i = 0; i < OUT; i++) {
            addSlot(new SlotItemHandler(out, i, OUT_X + (i % 9) * 18, SLOT_Y + (i / 9) * 18) {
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

    public AnimalPen.Kind kind() {
        return AnimalPen.Kind.at(data.get(1) - 1);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack st = slot.getItem();
        if (st.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = st.copy();
        if (!(index < OWN ? moveItemStackTo(st, OWN, slots.size(), true) : moveItemStackTo(st, 0, FEED, false))) return ItemStack.EMPTY;
        if (st.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return !server || stillValid(access, player, player.level().getBlockState(pos).getBlock());
    }
}
