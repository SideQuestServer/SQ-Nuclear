package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.multiblock.Waterlog;
import com.sqc.nuclearsq.registry.ModDataComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;

public final class KitRefund {
    private KitRefund() {}

    private static final Map<String, String> SWAP = Map.of(
            BigMachine.CNC_MILL.id, BigMachine.OIL_DERRICK.id,
            BigMachine.SOLDER_MACHINE.id, BigMachine.DISTILLATION_COLUMN.id);

    private record Job(ServerLevel level, ChunkPos pos, boolean fresh) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    private static List<ItemStack> caught;

    static void onJoin(EntityJoinLevelEvent e) {
        if (caught != null && !e.loadedFromDisk() && e.getEntity() instanceof ItemEntity item) {
            caught.add(item.getItem().copy());
            e.setCanceled(true);
        }
    }

    public static List<ItemStack> keep(Runnable work) {
        List<ItemStack> outer = caught, got = new ArrayList<>();
        caught = got;
        try {
            work.run();
        } finally {
            caught = outer;
        }
        if (outer != null) outer.addAll(got);
        return got;
    }

    public static void dismantle(ServerLevel level, MachineKits.Placement pl, ItemStack kit, Runnable before, Runnable after) {
        BlockPos pos = pl.anchor();
        int fe = MachineKits.storedEnergy(level, pos);
        if (fe > 0) kit.set(ModDataComponents.STORED_ENERGY.get(), fe);
        List<ItemStack> all = new ArrayList<>(List.of(kit));
        all.addAll(keep(() -> {
            before.run();
            MachineKits.dismantle(level, pl, false);
            after.run();
        }));
        crate(level, pos, null, all);
    }

    public static void crate(ServerLevel level, BlockPos near, @Nullable BlockPos first, List<ItemStack> stacks) {
        ArrayDeque<ItemStack> left = new ArrayDeque<>();
        for (ItemStack s : stacks) if (!s.isEmpty()) left.add(s);
        BlockPos at = first;
        while (!left.isEmpty()) {
            if (at == null) at = spot(level, near);
            if (at == null || !level.setBlock(at, Waterlog.at(Blocks.CHEST.defaultBlockState(), level, at), Block.UPDATE_ALL)
                    || !(level.getBlockEntity(at) instanceof ChestBlockEntity box)) {
                while (!left.isEmpty()) Block.popResource(level, near, left.poll());
                return;
            }
            for (int i = 0; i < box.getContainerSize() && !left.isEmpty(); i++) box.setItem(i, left.poll());
            box.setChanged();
            at = null;
        }
    }

    static void onLoad(ChunkEvent.Load e) {
        if (!(e.getLevel() instanceof ServerLevel sl) || !(e.getChunk() instanceof LevelChunk ch) || ch.hasData(KitMarks.REFUNDED)) return;
        JOBS.add(new Job(sl, ch.getPos(), e.isNewChunk()));
    }

    static void tick() {
        int n = JOBS.size();
        while (n-- > 0) {
            Job j = JOBS.poll();
            LevelChunk ch = j.level().getChunkSource().getChunkNow(j.pos().x, j.pos().z);
            if (ch == null || ch.hasData(KitMarks.REFUNDED)) continue;
            ch.setData(KitMarks.REFUNDED, true);
            ch.setUnsaved(true);
            if (j.fresh()) continue;
            for (BlockPos p : new ArrayList<>(ch.getBlockEntitiesPos())) refund(j.level(), p);
        }
    }

    public static boolean refund(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity chest)) return false;
        ItemStack first = chest.getItem(0);
        if (!(first.getItem() instanceof MachineKitItem)) return false;
        String to = null;
        for (var e : SWAP.entrySet()) {
            var kit = KitRegistry.KITS.get(e.getKey());
            if (kit != null && first.is(kit.get())) to = e.getValue();
        }
        var give = to == null ? null : KitRegistry.KITS.get(to);
        if (give == null) return false;
        ItemStack stack = new ItemStack(give.get(), first.getCount());
        BlockPos at = spot(level, pos);
        if (at != null && level.setBlock(at, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL)
                && level.getBlockEntity(at) instanceof ChestBlockEntity box) {
            box.setItem(0, stack);
            box.setChanged();
        } else {
            Block.popResource(level, pos.above(), stack);
        }
        return true;
    }

    @Nullable
    public static BlockPos spot(ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos p = pos.relative(d);
            if (level.isLoaded(p) && MachineKits.free(level, p) && !KitMarks.marked(level, p)) return p;
        }
        BlockPos p = pos.above();
        while (!level.isOutsideBuildHeight(p) && (!MachineKits.free(level, p) || KitMarks.marked(level, p))) p = p.above();
        return level.isOutsideBuildHeight(p) ? null : p;
    }

    static void clear() {
        JOBS.clear();
    }
}
