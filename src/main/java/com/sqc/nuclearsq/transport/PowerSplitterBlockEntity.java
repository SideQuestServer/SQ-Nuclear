package com.sqc.nuclearsq.transport;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.transport.PowerSplitterBlock.Mode;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

public class PowerSplitterBlockEntity extends BlockEntity {
    public static final int MAX_LIMIT = TransportTier.HARDENED.cableRate;
    public static final int DATA = 22;
    private static final Direction[] ORDER = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN};

    private int stored, limit = MAX_LIMIT, inTick, lastMoved;
    private boolean ordered;
    private final int[] sideMoved = new int[6];
    private final IEnergyStorage input = new Side(true), output = new Side(false);

    public PowerSplitterBlockEntity(BlockPos pos, BlockState state) {
        super(TransportRegistry.POWER_SPLITTER_BE.get(), pos, state);
    }

    public int stored() { return stored; }
    public int limit() { return limit; }
    public int lastMoved() { return lastMoved; }
    public int sideMoved(Direction d) { return sideMoved[d.get3DDataValue()]; }

    public void setLimit(int v) {
        limit = Math.max(0, Math.min(MAX_LIMIT, v));
        setChanged();
    }

    public void setOrdered(boolean v) {
        ordered = v;
        setChanged();
    }

    @Nullable
    public IEnergyStorage energySide(@Nullable Direction side) {
        if (side == null) return null;
        return switch (PowerSplitterBlock.mode(getBlockState(), side)) {
            case IN -> input;
            case OUT -> output;
            case OFF -> null;
        };
    }

    private final class Side implements IEnergyStorage {
        private final boolean in;

        Side(boolean in) { this.in = in; }

        @Override
        public int receiveEnergy(int max, boolean simulate) {
            if (!in) return 0;
            int n = Math.max(0, Math.min(max, Math.min(limit - stored, limit - inTick)));
            if (!simulate && n > 0) {
                stored += n;
                inTick += n;
                setChanged();
            }
            return n;
        }

        @Override public int extractEnergy(int max, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return stored; }
        @Override public int getMaxEnergyStored() { return Math.max(limit, stored); }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return in && limit > 0; }
    }

    public void serverTick() {
        java.util.Arrays.fill(sideMoved, 0);
        int budget = Math.max(0, Math.min(limit, stored - inTick));
        int moved = 0;
        if (budget > 0) {
            List<Direction> outs = new ArrayList<>();
            List<IEnergyStorage> targets = new ArrayList<>();
            for (Direction d : ORDER) {
                if (PowerSplitterBlock.mode(getBlockState(), d) != Mode.OUT) continue;
                IEnergyStorage t = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(d), d.getOpposite());
                if (t == null || !t.canReceive()) continue;
                outs.add(d);
                targets.add(t);
            }
            if (!ordered && targets.size() > 1) {
                int share = budget / targets.size(), extra = budget % targets.size();
                for (int i = 0; i < targets.size(); i++) moved += give(outs.get(i), targets.get(i), share + (i < extra ? 1 : 0));
            }
            for (int i = 0; i < targets.size() && moved < budget; i++) moved += give(outs.get(i), targets.get(i), budget - moved);
            stored -= moved;
            if (moved > 0) setChanged();
        }
        lastMoved = moved;
        inTick = 0;
    }

    private int give(Direction d, IEnergyStorage t, int amount) {
        if (amount <= 0) return 0;
        int n = Math.max(0, Math.min(amount, t.receiveEnergy(amount, false)));
        sideMoved[d.get3DDataValue()] += n;
        return n;
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                if (i >= 10) {
                    int v = sideMoved[(i - 10) / 2];
                    return i % 2 == 0 ? DeviceMenu.lo(v) : DeviceMenu.hi(v);
                }
                return switch (i) {
                    case 0 -> DeviceMenu.lo(limit);
                    case 1 -> DeviceMenu.hi(limit);
                    case 2 -> DeviceMenu.lo(stored);
                    case 3 -> DeviceMenu.hi(stored);
                    case 4 -> DeviceMenu.lo(lastMoved);
                    case 5 -> DeviceMenu.hi(lastMoved);
                    case 6 -> ordered ? 1 : 0;
                    case 7 -> {
                        int m = 0;
                        for (Direction d : Direction.values()) m |= PowerSplitterBlock.mode(getBlockState(), d).ordinal() << (2 * d.get3DDataValue());
                        yield m;
                    }
                    default -> 0;
                };
            }

            @Override public void set(int i, int v) { }
            @Override public int getCount() { return DATA; }
        };
    }

    public void openTerminal(ServerPlayer sp) {
        DeviceMenu.open(sp, worldPosition, DeviceMenu.POWER_SPLITTER, menuData(), Component.translatable("block.nuclearsq.power_splitter_sqc"));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putInt("Stored", stored);
        tag.putInt("Limit", limit);
        tag.putBoolean("Ordered", ordered);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        limit = tag.contains("Limit") ? Math.max(0, Math.min(MAX_LIMIT, tag.getInt("Limit"))) : MAX_LIMIT;
        stored = Math.max(0, Math.min(MAX_LIMIT, tag.getInt("Stored")));
        ordered = tag.getBoolean("Ordered");
    }
}
