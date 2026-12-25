package com.sqc.nuclearsq.machine;

import com.sqc.nuclearsq.registry.TestSourceRegistry;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public class CreativeConsumerBlockEntity extends BlockEntity {
    private static final int WINDOW = 20;

    private long energySum, energyRate;
    private Map<Fluid, Long> fluidSum = new LinkedHashMap<>(), fluidRate = Map.of();
    private int ticks;

    public CreativeConsumerBlockEntity(BlockPos pos, BlockState state) {
        super(TestSourceRegistry.CONSUMER_BE.get(), pos, state);
    }

    private boolean isEnergy() {
        return getBlockState().getBlock() instanceof CreativeConsumerBlock b && b.energy();
    }

    public long energyRate() {
        return energyRate;
    }

    public long fluidRate(Fluid f) {
        return fluidRate.getOrDefault(f, 0L);
    }

    void serverTick() {
        boolean e = isEnergy();
        for (Direction d : Direction.values()) {
            BlockPos n = worldPosition.relative(d);
            if (level.getBlockEntity(n) instanceof ConduitBlockEntity) continue;
            if (e) {
                IEnergyStorage s = level.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite());
                if (s != null && s.canExtract()) energySum += s.extractEnergy(Integer.MAX_VALUE, false);
            } else {
                IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, n, d.getOpposite());
                if (h != null) count(h.drain(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE));
            }
        }
        if (++ticks < WINDOW) return;
        ticks = 0;
        energyRate = energySum / WINDOW;
        energySum = 0;
        fluidSum.replaceAll((f, v) -> Math.ceilDiv(v, WINDOW));
        fluidRate = fluidSum;
        fluidSum = new LinkedHashMap<>();
    }

    private void count(FluidStack s) {
        if (!s.isEmpty()) fluidSum.merge(s.getFluid(), (long) s.getAmount(), Long::sum);
    }

    public List<Component> report() {
        if (isEnergy()) {
            return List.of(energyRate > 0 ? Component.translatable("message.nuclearsq.creative_consumer.energy", String.format("%,d", energyRate))
                    : Component.translatable("message.nuclearsq.creative_consumer.idle"));
        }
        if (fluidRate.isEmpty()) return List.of(Component.translatable("message.nuclearsq.creative_consumer.idle"));
        return fluidRate.entrySet().stream().<Component>map(f -> Component.translatable("message.nuclearsq.creative_consumer.fluid",
                new FluidStack(f.getKey(), 1).getHoverName(), String.format("%,d", f.getValue()))).toList();
    }

    public final IEnergyStorage energy = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int max, boolean simulate) {
            int n = Math.max(0, max);
            if (!simulate) energySum += n;
            return n;
        }

        @Override public int extractEnergy(int max, boolean simulate) { return 0; }
        @Override public int getEnergyStored() { return 0; }
        @Override public int getMaxEnergyStored() { return Integer.MAX_VALUE; }
        @Override public boolean canExtract() { return false; }
        @Override public boolean canReceive() { return true; }
    };

    public final IFluidHandler tank = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int t) { return FluidStack.EMPTY; }
        @Override public int getTankCapacity(int t) { return Integer.MAX_VALUE; }
        @Override public boolean isFluidValid(int t, FluidStack s) { return true; }

        @Override
        public int fill(FluidStack s, FluidAction a) {
            if (a.execute()) count(s);
            return s.getAmount();
        }

        @Override public FluidStack drain(FluidStack s, FluidAction a) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int max, FluidAction a) { return FluidStack.EMPTY; }
    };
}
