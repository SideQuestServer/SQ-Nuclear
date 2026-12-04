package com.sqc.nuclearsq.explosion.wreck;

import com.sqc.nuclearsq.radiation.RadiationManager;
import com.sqc.nuclearsq.registry.BombRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class WreckBlockEntity extends BlockEntity {
    public static final int EMIT_EVERY = 20;
    private double sv = -1;

    public WreckBlockEntity(BlockPos pos, BlockState state) {
        super(BombRegistry.WRECK_BE.get(), pos, state);
    }

    public double sv() {
        if (sv >= 0) return sv;
        return getBlockState().getBlock() instanceof CoriumBlock ? ReactorWreck.CORIUM_SV_H : ReactorWreck.RUBBLE_SV_H;
    }

    public void setSv(double sv) {
        this.sv = Math.max(0, sv);
        setChanged();
    }

    public void serverTick(ServerLevel level) {
        if ((level.getGameTime() + worldPosition.asLong()) % EMIT_EVERY == 0) RadiationManager.emit(level, worldPosition, sv());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (sv >= 0) tag.putDouble("sv", sv);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("sv")) sv = tag.getDouble("sv");
    }
}
