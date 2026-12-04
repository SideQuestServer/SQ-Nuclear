package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.BigPortBlockEntity;
import com.sqc.nuclearsq.registry.BigMachineRegistry;
import com.sqc.nuclearsq.registry.ModDataComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.SimpleFluidContent;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class LegacyBuffer {
    private LegacyBuffer() {}

    private record Job(ServerLevel level, BlockPos pos) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    public static void add(ServerLevel level, BlockPos pos) {
        JOBS.add(new Job(level, pos.immutable()));
    }

    static void tick() {
        int n = JOBS.size();
        while (n-- > 0) {
            Job j = JOBS.poll();
            if (j.level().isLoaded(j.pos())) convert(j.level(), j.pos());
        }
    }

    static void clear() {
        JOBS.clear();
    }

    public static boolean convert(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BigMachineBlockEntity be) || be.machine() != BigMachine.STORAGE_TANK_SMALL) return false;
        Block shell = BigMachineRegistry.SHELLS.get(BigMachine.STORAGE_TANK_SMALL).get();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
            if (level.getBlockState(p).is(shell)) return false;
        }
        FluidTank t = be.tank("fluid_in");
        FluidStack fluid = t == null ? FluidStack.EMPTY : t.getFluid().copy();
        List<BlockPos> area = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) area.add(p.immutable());
        KitMarks.forget(level, pos, area);
        for (BlockPos p : area) {
            if (level.getBlockEntity(p) instanceof BigPortBlockEntity port && pos.equals(port.controllerPos())) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        ItemStack stack = new ItemStack(KitRegistry.KITS.get(BigMachine.STORAGE_TANK_SMALL.id).get());
        if (!fluid.isEmpty()) stack.set(ModDataComponents.STORED_FLUID.get(), SimpleFluidContent.copyOf(fluid));
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity box) {
            box.setItem(0, stack);
            box.setChanged();
        } else {
            Block.popResource(level, pos, stack);
        }
        return true;
    }
}
