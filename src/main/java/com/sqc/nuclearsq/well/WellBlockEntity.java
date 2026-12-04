package com.sqc.nuclearsq.well;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public class WellBlockEntity extends BlockEntity {
    public static final int MB_PER_TICK = 50, CAPACITY = 1000;

    private final FluidTank tank = new FluidTank(CAPACITY, s -> s.getFluid() == Fluids.WATER);
    private int delivered;
    private int last;

    private final IFluidHandler output = new IFluidHandler() {
        @Override public int getTanks() { return 1; }
        @Override public FluidStack getFluidInTank(int t) { return tank.getFluid(); }
        @Override public int getTankCapacity(int t) { return CAPACITY; }
        @Override public boolean isFluidValid(int t, FluidStack s) { return false; }
        @Override public int fill(FluidStack s, FluidAction a) { return 0; }
        @Override public FluidStack drain(FluidStack s, FluidAction a) { return s.getFluid() == Fluids.WATER ? drain(s.getAmount(), a) : FluidStack.EMPTY; }
        @Override public FluidStack drain(int max, FluidAction a) {
            FluidStack out = tank.drain(max, a);
            if (a.execute() && !out.isEmpty()) {
                delivered += out.getAmount();
                setChanged();
            }
            return out;
        }
    };

    public WellBlockEntity(BlockPos pos, BlockState state) {
        super(WellRegistry.BLOCK_ENTITY.get(), pos, state);
    }

    public IFluidHandler output() {
        return output;
    }

    public FluidTank tank() {
        return tank;
    }

    public int rate() {
        return last;
    }

    void serverTick() {
        tank.fill(new FluidStack(Fluids.WATER, MB_PER_TICK), IFluidHandler.FluidAction.EXECUTE);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (tank.isEmpty()) break;
            IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, worldPosition.relative(d), d.getOpposite());
            if (h == null) continue;
            int moved = h.fill(tank.getFluid().copy(), IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) output.drain(moved, IFluidHandler.FluidAction.EXECUTE);
        }
        last = delivered;
        delivered = 0;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        tank.readFromNBT(registries, tag.getCompound("tank"));
    }
}
