package com.sqc.nuclearsq.crane;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class CraneRailEnergy implements IEnergyStorage {
    private final Level level;
    private final BlockPos pos;
    private final Direction.Axis axis;

    public CraneRailEnergy(Level level, BlockPos pos, Direction.Axis axis) {
        this.level = level;
        this.pos = pos.immutable();
        this.axis = axis;
    }

    @Nullable
    private IEnergyStorage target() {
        CraneEndBlockEntity c = CraneRailBlock.findCrane(level, pos, axis);
        return c == null ? null : c.energyAccess();
    }

    @Override
    public int receiveEnergy(int max, boolean simulate) {
        IEnergyStorage e = target();
        return e == null ? 0 : e.receiveEnergy(max, simulate);
    }

    @Override
    public int extractEnergy(int max, boolean simulate) {
        return 0;
    }

    @Override
    public int getEnergyStored() {
        IEnergyStorage e = target();
        return e == null ? 0 : e.getEnergyStored();
    }

    @Override
    public int getMaxEnergyStored() {
        return CraneEndBlockEntity.BUFFER;
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public boolean canReceive() {
        return true;
    }
}
