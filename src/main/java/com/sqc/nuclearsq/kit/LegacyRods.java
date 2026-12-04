package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RodShaft;
import com.sqc.nuclearsq.multiblock.Waterlog;
import com.sqc.nuclearsq.reactor.FuelRodBlock;
import com.sqc.nuclearsq.reactor.FuelRodHeadBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class LegacyRods {
    private LegacyRods() {}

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

    public static int convert(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BigMachineBlockEntity be) || be.machine() != BigMachine.CONTROL_ROD_DRIVE) return 0;
        if (!be.isFormed() || be.containmentOnTop() != null) return 0;
        List<ItemStack> items = new ArrayList<>();
        int rods = 0;
        for (RodShaft s : be.shafts()) {
            BlockPos base = be.rodBase(s);
            for (int y = RodShaft.FULL_HEAD_Y; y < be.inletY() + FuelRodHeadBlock.ROD_BLOCKS; y++) {
                BlockPos head = base.above(y);
                if (!level.isLoaded(head) || !(level.getBlockState(head).getBlock() instanceof FuelRodHeadBlock)) continue;
                List<BlockPos> parts = new ArrayList<>();
                parts.add(head);
                for (int i = 1; i <= FuelRodHeadBlock.ROD_BLOCKS && level.getBlockState(head.below(i)).getBlock() instanceof FuelRodBlock; i++) parts.add(head.below(i));
                for (BlockPos p : parts) {
                    BlockState st = level.getBlockState(p);
                    for (ItemStack drop : Block.getDrops(st, level, p, level.getBlockEntity(p))) merge(items, drop);
                }
                for (BlockPos p : parts) level.setBlock(p, Waterlog.leftover(level.getBlockState(p)), Block.UPDATE_ALL);
                rods++;
                break;
            }
        }
        if (rods == 0) return 0;
        be.refillShell();
        store(level, pos, items);
        return rods;
    }

    private static void merge(List<ItemStack> items, ItemStack drop) {
        for (ItemStack have : items) {
            if (drop.isEmpty()) return;
            if (ItemStack.isSameItemSameComponents(have, drop) && have.getCount() < have.getMaxStackSize()) {
                int move = Math.min(drop.getCount(), have.getMaxStackSize() - have.getCount());
                have.grow(move);
                drop.shrink(move);
            }
        }
        if (!drop.isEmpty()) items.add(drop.copy());
    }

    private static void store(ServerLevel level, BlockPos pos, List<ItemStack> items) {
        int i = 0;
        while (i < items.size()) {
            BlockPos at = KitRefund.spot(level, pos);
            if (at == null || !level.setBlock(at, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL)
                    || !(level.getBlockEntity(at) instanceof ChestBlockEntity box)) {
                while (i < items.size()) Block.popResource(level, pos, items.get(i++));
                return;
            }
            for (int slot = 0; slot < box.getContainerSize() && i < items.size(); slot++) box.setItem(slot, items.get(i++));
            box.setChanged();
        }
    }
}
