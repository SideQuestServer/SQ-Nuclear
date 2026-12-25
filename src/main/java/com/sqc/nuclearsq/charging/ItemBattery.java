package com.sqc.nuclearsq.charging;

import com.sqc.nuclearsq.registry.ModDataComponents;

import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.energy.IEnergyStorage;

public record ItemBattery(ItemStack stack, int capacity, int rate) implements IEnergyStorage {
    @Override
    public int receiveEnergy(int max, boolean simulate) {
        int have = getEnergyStored(), n = Math.max(0, Math.min(Math.min(max, rate), capacity - have));
        if (!simulate && n > 0) stack.set(ModDataComponents.STORED_ENERGY.get(), have + n);
        return n;
    }

    @Override
    public int getEnergyStored() {
        return Mth.clamp(stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), capacity), 0, capacity);
    }

    @Override public int extractEnergy(int max, boolean simulate) { return 0; }
    @Override public int getMaxEnergyStored() { return capacity; }
    @Override public boolean canExtract() { return false; }
    @Override public boolean canReceive() { return true; }
}
