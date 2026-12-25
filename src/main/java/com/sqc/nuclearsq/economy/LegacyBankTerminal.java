package com.sqc.nuclearsq.economy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.MapCodec;
import com.sqc.nuclearsq.apps.AppRegistry;
import com.sqc.nuclearsq.kit.KitRefund;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class LegacyBankTerminal extends BaseEntityBlock {
    public static final MapCodec<LegacyBankTerminal> CODEC = simpleCodec(LegacyBankTerminal::new);

    private record Job(ServerLevel level, BlockPos pos) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    public LegacyBankTerminal(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Entity(pos, state);
    }

    static void listen() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> JOBS.clear());
    }

    private static void tick() {
        int n = JOBS.size();
        while (n-- > 0) {
            Job j = JOBS.poll();
            if (j.level().isLoaded(j.pos())) convert(j.level(), j.pos());
        }
    }

    public static boolean convert(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof Entity be)) return false;
        List<ItemStack> all = new ArrayList<>();
        all.add(new ItemStack(level.getBlockState(pos).is(EconomyRegistry.LEGACY_TERMINAL_PANEL.get()) ? AppRegistry.LOGIN_MONITOR.get() : AppRegistry.LOGIN_BLOCK.get()));
        for (ItemStack s : be.items) if (!s.isEmpty()) all.add(s.copy());
        be.items.clear();
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        KitRefund.crate(level, pos, pos, all);
        return true;
    }

    public static final class Entity extends BlockEntity {
        public static final int SLOTS = 18;

        private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

        public Entity(BlockPos pos, BlockState state) {
            super(EconomyRegistry.LEGACY_TERMINAL_BE.get(), pos, state);
        }

        public NonNullList<ItemStack> items() {
            return items;
        }

        @Override
        public void onLoad() {
            super.onLoad();
            if (level instanceof ServerLevel sl) JOBS.add(new Job(sl, worldPosition.immutable()));
        }

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            ContainerHelper.saveAllItems(tag, items, registries);
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            items.clear();
            ContainerHelper.loadAllItems(tag, items, registries);
        }
    }
}
