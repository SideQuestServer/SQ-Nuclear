package com.sqc.nuclearsq.crane;

import java.util.Objects;
import java.util.UUID;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.ScreenGrid;
import com.sqc.nuclearsq.data.DataNet;
import com.sqc.nuclearsq.data.DataSource;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CraneMonitorBlockEntity extends BlockEntity {
    private static final int SCAN_TICKS = 20;
    @Nullable
    private UUID crane;
    private int age;

    public CraneMonitorBlockEntity(BlockPos pos, BlockState state) {
        super(CraneRegistry.MONITOR_BE.get(), pos, state);
        age = Math.floorMod(pos.hashCode(), SCAN_TICKS);
    }

    @Nullable
    public UUID crane() {
        return crane;
    }

    public void serverTick() {
        if (level == null || ++age % SCAN_TICKS != 0) return;
        ScreenGrid.Layout l = CraneMonitorBlock.layout(level, worldPosition);
        UUID found = null;
        if (l.origin().equals(worldPosition)) {
            for (DataSource s : DataNet.scan(level, l.cells())) {
                if (s instanceof CraneDataSource c && c.crane() != null && c.crane().id() != null) {
                    found = c.crane().id();
                    break;
                }
            }
        }
        if (Objects.equals(found, crane)) return;
        crane = found;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (crane != null) tag.putUUID("crane", crane);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        crane = tag.hasUUID("crane") ? tag.getUUID("crane") : null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag tag = new CompoundTag();
        if (crane != null) tag.putUUID("crane", crane);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
