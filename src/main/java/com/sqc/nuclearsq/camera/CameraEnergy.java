package com.sqc.nuclearsq.camera;

import net.minecraft.util.Mth;
import net.neoforged.neoforge.energy.EnergyStorage;

public class CameraEnergy extends EnergyStorage {
    private final Runnable changed;

    public CameraEnergy(int capacity, int maxReceive, Runnable changed) {
        super(capacity, maxReceive, 0);
        this.changed = changed;
    }

    @Override
    public int receiveEnergy(int amount, boolean simulate) {
        int r = super.receiveEnergy(amount, simulate);
        if (r > 0 && !simulate) changed.run();
        return r;
    }

    public boolean use(int amount) {
        if (energy < amount) return false;
        energy -= amount;
        changed.run();
        return true;
    }

    public void set(int value) {
        energy = Mth.clamp(value, 0, capacity);
    }
}
