package com.sqc.nuclearsq.greenhouse;

import com.sqc.nuclearsq.machine.big.GreenhouseCore;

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

public class GreenhouseMenu extends AbstractContainerMenu {
    public static final int DATA = 20;
    public static final int SEEDS = GreenhouseCore.SEED_SLOTS, FERT = GreenhouseCore.FERT_SLOTS, OUT = GreenhouseCore.OUT_SLOTS, MODS = 1, OWN = SEEDS + FERT + OUT + MODS;
    public static final int W = 288, SLOT_Y = 94, SEED_X = 9, FERT_X = 89, OUT_X = 119, MOD_X = 67, MOD_Y = SLOT_Y + 36, INV_Y = 180;
    public static final int INV_X = (W - 9 * 18) / 2 + 1;

    public final BlockPos pos;
    private final boolean server;
    private final ContainerData data;
    private final ContainerLevelAccess access;

    public GreenhouseMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, false, new ItemStackHandler(SEEDS), new ItemStackHandler(FERT), new ItemStackHandler(OUT), new ItemStackHandler(MODS), new SimpleContainerData(DATA), pos);
    }

    public GreenhouseMenu(int id, Inventory inv, BlockPos pos, IItemHandler seeds, IItemHandler fert, IItemHandler out, IItemHandler mods, ContainerData data) {
        this(id, inv, true, seeds, fert, out, mods, data, pos);
    }

    private GreenhouseMenu(int id, Inventory inv, boolean server, IItemHandler seeds, IItemHandler fert, IItemHandler out, IItemHandler mods, ContainerData data, BlockPos pos) {
        super(GreenhouseRegistry.MENU.get(), id);
        this.server = server;
        this.pos = pos;
        this.data = data;
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);
        for (int i = 0; i < SEEDS; i++) {
            addSlot(new SlotItemHandler(seeds, i, SEED_X + (i % 3) * 18, SLOT_Y + (i / 3) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return GreenhouseCore.plantable(stack);
                }
            });
        }
        for (int i = 0; i < FERT; i++) {
            addSlot(new SlotItemHandler(fert, i, FERT_X, SLOT_Y + i * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return GreenhouseCore.isFertilizer(stack);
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
        addSlot(new SlotItemHandler(mods, 0, MOD_X, MOD_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return GreenhouseCore.isModule(stack);
            }
        });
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
        boolean moved;
        if (index < OWN) moved = moveItemStackTo(st, OWN, slots.size(), true);
        else if (GreenhouseCore.isModule(st)) moved = moveItemStackTo(st, OWN - MODS, OWN, false);
        else if (GreenhouseCore.plantable(st)) moved = moveItemStackTo(st, 0, SEEDS, false) || moveItemStackTo(st, SEEDS, SEEDS + FERT, false);
        else moved = moveItemStackTo(st, SEEDS, SEEDS + FERT, false);
        if (!moved) return ItemStack.EMPTY;
        if (st.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return !server || stillValid(access, player, player.level().getBlockState(pos).getBlock());
    }
}
