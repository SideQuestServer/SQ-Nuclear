package com.sqc.nuclearsq.charging;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.machine.MachineEnergy;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

public class ChargingBays {
    public static final int BAYS = 4, BAY_RATE = 10_000, DATA = 4;
    public static final int OFF = 0, CHARGING = 1, READY = 2;
    private static final int STATE_TICKS = 10;

    private final MachineEnergy energy;
    private final Runnable changed;
    private int rate, state, sinceState;
    private boolean dirty;

    private final ItemStackHandler items = new ItemStackHandler(BAYS) {
        @Override public boolean isItemValid(int slot, ItemStack stack) { return chargeable(stack); }
        @Override public int getSlotLimit(int slot) { return 1; }

        @Override
        protected void onContentsChanged(int slot) {
            dirty = true;
            changed.run();
        }
    };

    private final IItemHandler full = new IItemHandler() {
        @Override public int getSlots() { return BAYS; }
        @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override public int getSlotLimit(int slot) { return 1; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return need(items.getStackInSlot(slot)) > 0 ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
        }
    };

    public ChargingBays(MachineEnergy energy, Runnable changed) {
        this.energy = energy;
        this.changed = changed;
    }

    public static boolean handles(BigMachine m) {
        return m == BigMachine.CHARGING_STATION;
    }

    public static boolean chargeable(ItemStack stack) {
        IEnergyStorage s = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return s != null && s.canReceive();
    }

    private static int need(ItemStack stack) {
        IEnergyStorage s = stack.getCapability(Capabilities.EnergyStorage.ITEM);
        return s == null ? 0 : s.receiveEnergy(BAY_RATE, true);
    }

    @Nullable
    public static BigMachineBlockEntity stationAt(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 0, 1))) {
            if (level.getBlockEntity(p) instanceof BigMachineBlockEntity be && be.bays() != null && be.isFormed()
                    && java.util.Arrays.stream(be.machine().cells).anyMatch(c -> be.machine().structure.world(be.getBlockPos(), be.formedRot(), c[0], c[1], c[2]).equals(pos))) return be;
        }
        return null;
    }

    public ItemStackHandler items() { return items; }
    public IItemHandler full() { return full; }
    public int rate() { return rate; }
    public int state() { return state; }

    public boolean takeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }

    public int used() {
        int n = 0;
        for (int i = 0; i < BAYS; i++) if (!items.getStackInSlot(i).isEmpty()) n++;
        return n;
    }

    public boolean insert(ItemStack held) {
        if (!chargeable(held)) return false;
        for (int i = 0; i < BAYS; i++) {
            if (!items.getStackInSlot(i).isEmpty()) continue;
            items.setStackInSlot(i, held.split(1));
            return true;
        }
        return false;
    }

    public boolean tick() {
        int open = 0, moved = 0;
        for (int i = 0; i < BAYS; i++) if (need(items.getStackInSlot(i)) > 0) open++;
        boolean waiting = open > 0;
        for (int i = 0; i < BAYS && open > 0; i++) {
            int need = need(items.getStackInSlot(i));
            if (need <= 0) continue;
            moved += energy.drain(items.getStackInSlot(i).getCapability(Capabilities.EnergyStorage.ITEM)
                    .receiveEnergy(Math.min(need, Mth.positiveCeilDiv(energy.getEnergyStored(), open)), false));
            open--;
        }
        rate = moved;
        if (moved > 0) changed.run();
        show(moved > 0 ? CHARGING : waiting || energy.getEnergyStored() <= 0 ? OFF : READY);
        return moved > 0 || !waiting && energy.getEnergyStored() > 0;
    }

    public void stop() {
        rate = 0;
        show(OFF);
    }

    private void show(int now) {
        sinceState = now == state ? 0 : sinceState + 1;
        if (sinceState < STATE_TICKS) return;
        sinceState = 0;
        state = now;
        dirty = true;
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                int v = i < 2 ? energy.getEnergyStored() : rate;
                return i % 2 == 0 ? DeviceMenu.lo(v) : DeviceMenu.hi(v);
            }

            @Override public void set(int i, int v) { }
            @Override public int getCount() { return DATA; }
        };
    }

    public CompoundTag save(HolderLookup.Provider reg) {
        CompoundTag tag = items.serializeNBT(reg);
        tag.putInt("state", state);
        return tag;
    }

    public void load(CompoundTag tag, HolderLookup.Provider reg) {
        items.deserializeNBT(reg, tag);
        state = tag.getInt("state");
    }
}
