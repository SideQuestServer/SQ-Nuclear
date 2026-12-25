package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.radiation.RadiationManager;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class RbmkInsertBlockEntity extends BlockEntity {
    private RbmkInsert insert;
    private int ticks;

    public RbmkInsertBlockEntity(BlockPos pos, BlockState state) {
        super(ReactorRegistry.RBMK_INSERT_BE.get(), pos, state);
        insert = RbmkInsert.fresh(state.getValue(RbmkInsertBlock.KIND));
    }

    public RbmkInsert insert() {
        return insert;
    }

    public void set(RbmkInsert ins) {
        insert = ins;
        setChanged();
    }

    void serverTick() {
        if (++ticks % 20 != 0 || !insert.hot() || !(level instanceof ServerLevel sl)) return;
        RadiationManager.emit(sl, worldPosition, insert.broken() ? 0.4 : 0.15);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("insert", insert.save());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        if (tag.contains("insert")) insert = RbmkInsert.load(tag.getCompound("insert"));
    }
}
