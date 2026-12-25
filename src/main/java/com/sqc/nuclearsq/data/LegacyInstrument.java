package com.sqc.nuclearsq.data;

import java.util.LinkedHashSet;
import java.util.Set;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class LegacyInstrument {
    private LegacyInstrument() {}

    private record Job(ResourceKey<Level> dim, BlockPos pos) {}

    private static final Set<Job> JOBS = new LinkedHashSet<>();

    static void add(ServerLevel level, BlockPos pos) {
        JOBS.add(new Job(level.dimension(), pos.immutable()));
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post e) {
        if (JOBS.isEmpty()) return;
        Job[] jobs = JOBS.toArray(Job[]::new);
        JOBS.clear();
        for (Job j : jobs) {
            ServerLevel level = e.getServer().getLevel(j.dim());
            if (level != null && level.isLoaded(j.pos())) convert(level, j.pos());
        }
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent e) {
        JOBS.clear();
    }

    public static boolean convert(ServerLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (st.getBlock() instanceof DataMultiBlock) return convertMulti(level, pos, st);
        if (!(st.getBlock() instanceof DataInstrumentLegacyBlock old)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        CompoundTag tag = be == null ? null : be.saveWithoutMetadata(level.registryAccess());
        BlockState now = DataRegistry.VALUE_PANEL.get().defaultBlockState().setValue(DataPanelBlock.FACING, st.getValue(DataPanelBlock.FACING))
                .setValue(DataInstrumentBlock.MODE, old.mode).setValue(ScreenGrid.SINGLE, true);
        level.setBlock(pos, now, Block.UPDATE_ALL);
        if (tag != null && level.getBlockEntity(pos) instanceof DataInstrumentBlockEntity n) {
            n.loadWithComponents(tag, level.registryAccess());
            n.setChanged();
            level.sendBlockUpdated(pos, now, now, Block.UPDATE_CLIENTS);
        }
        return true;
    }

    private static boolean convertMulti(ServerLevel level, BlockPos pos, BlockState st) {
        BlockPos source = null;
        String[] keys = new String[DataMultiBlockEntity.ROWS];
        if (level.getBlockEntity(pos) instanceof DataMultiBlockEntity old) {
            source = old.source();
            for (int i = 0; i < keys.length; i++) keys[i] = old.key(i);
        }
        BlockState now = DataRegistry.WALL_PANEL.get().defaultBlockState().setValue(DataPanelBlock.FACING, st.getValue(DataPanelBlock.FACING))
                .setValue(ScreenGrid.SINGLE, true);
        level.setBlock(pos, now, Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof ControlWallBlockEntity n) {
            n.setOne(source, keys);
            n.refresh();
        }
        return true;
    }
}
