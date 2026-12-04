package com.sqc.nuclearsq.camera;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.data.DataNet;
import com.sqc.nuclearsq.data.DataSource;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

public class MonitorBlockEntity extends BlockEntity {
    public static final int BUFFER = 20000, FE_PER_BLOCK = 10, SCALES = 3;

    private final CameraEnergy energy = new CameraEnergy(BUFFER, 2000, this::setChanged);
    private final IEnergyStorage access = new IEnergyStorage() {
        private CameraEnergy target() {
            MonitorBlockEntity o = origin();
            return o != null ? o.energy : energy;
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return target().receiveEnergy(amount, simulate);
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return target().getEnergyStored();
        }

        @Override
        public int getMaxEnergyStored() {
            return target().getMaxEnergyStored();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    };
    @Nullable
    private BlockPos camera;
    private boolean powered;
    private int scale;
    @Nullable
    private MonitorBlock.Screen screen;
    private long screenAt = Long.MIN_VALUE;

    public MonitorBlockEntity(BlockPos pos, BlockState state) {
        super(CameraRegistry.MONITOR_BE.get(), pos, state);
    }

    public IEnergyStorage energyAccess() {
        return access;
    }

    public CameraEnergy energy() {
        return energy;
    }

    @Nullable
    public BlockPos camera() {
        return camera;
    }

    public boolean powered() {
        return powered;
    }

    public int scale() {
        return scale;
    }

    public void cycleScale() {
        scale = (scale + 1) % SCALES;
        sync();
    }

    @Nullable
    public MonitorBlock.Screen screen() {
        if (level == null) return null;
        long now = level.getGameTime();
        if (screen == null || now - screenAt >= 10 || now < screenAt) {
            screen = MonitorBlock.screen(level, worldPosition);
            screenAt = now;
        }
        return screen;
    }

    @Nullable
    public MonitorBlockEntity origin() {
        MonitorBlock.Screen s = screen();
        if (s == null || level == null) return null;
        if (s.origin().equals(worldPosition)) return this;
        return level.getBlockEntity(s.origin()) instanceof MonitorBlockEntity m ? m : null;
    }

    public boolean isOrigin() {
        MonitorBlock.Screen s = screen();
        return s != null && s.origin().equals(worldPosition);
    }

    void serverTick() {
        if (!isOrigin()) {
            if (powered) {
                powered = false;
                sync();
            }
            return;
        }
        MonitorBlock.Screen s = screen();
        int cost = FE_PER_BLOCK * (s == null ? 1 : s.width() * s.height());
        boolean on = energy.use(cost);
        if (on != powered) {
            powered = on;
            sync();
        }
    }

    public List<CameraDataSource> cameras() {
        List<CameraDataSource> out = new ArrayList<>();
        MonitorBlock.Screen s = screen();
        if (level == null || s == null) return out;
        for (DataSource d : DataNet.scan(level, s.cells())) if (d instanceof CameraDataSource c) out.add(c);
        return out;
    }

    public int channel() {
        if (camera == null) return 0;
        List<CameraDataSource> cams = cameras();
        for (int i = 0; i < cams.size(); i++) if (cams.get(i).pos().equals(camera)) return i + 1;
        return 0;
    }

    public void select(@Nullable BlockPos target) {
        if (target != null) {
            boolean ok = false;
            for (CameraDataSource c : cameras()) ok |= c.pos().equals(target);
            if (!ok) return;
        }
        camera = target == null ? null : target.immutable();
        sync();
    }

    public void selectChannel(int channel) {
        List<CameraDataSource> cams = cameras();
        camera = channel < 1 || channel > cams.size() ? null : cams.get(channel - 1).pos().immutable();
        sync();
    }

    public void openFor(ServerPlayer player, MonitorBlock.Screen s) {
        List<CameraOpenPayload.Entry> list = new ArrayList<>();
        int sel = -1;
        for (CameraDataSource c : cameras()) {
            if (c.pos().equals(camera)) sel = list.size();
            list.add(new CameraOpenPayload.Entry(c.pos(), c.camera().label()));
        }
        CameraOpenPayload.send(player, worldPosition, CameraOpenPayload.MONITOR, list, sel);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putInt("energy", energy.getEnergyStored());
        writeView(tag);
    }

    private void writeView(CompoundTag tag) {
        if (camera != null) tag.put("camera", NbtUtils.writeBlockPos(camera));
        tag.putBoolean("powered", powered);
        tag.putInt("scale", scale);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        energy.set(tag.getInt("energy"));
        camera = NbtUtils.readBlockPos(tag, "camera").orElse(null);
        powered = tag.getBoolean("powered");
        scale = Math.floorMod(tag.getInt("scale"), SCALES);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag tag = new CompoundTag();
        writeView(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
