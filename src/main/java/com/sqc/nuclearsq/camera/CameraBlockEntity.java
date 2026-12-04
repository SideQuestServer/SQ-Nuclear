package com.sqc.nuclearsq.camera;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CameraBlockEntity extends BlockEntity {
    public static final int MAX_NAME = 20;
    public static final int MIN_YAW = -90, MAX_YAW = 90, MIN_PITCH = -80, MAX_PITCH = 40, MIN_FOV = 10, MAX_FOV = 100;

    private String name = "";
    private int yaw, pitch, fov = 70;
    private boolean sweep;

    public CameraBlockEntity(BlockPos pos, BlockState state) {
        super(CameraRegistry.CAMERA_BE.get(), pos, state);
    }

    public String name() {
        return name;
    }

    public String label() {
        return name.isEmpty() ? String.format("CAM %d %d %d", worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()) : name;
    }

    public int yaw() {
        return yaw;
    }

    public int pitch() {
        return pitch;
    }

    public int fov() {
        return fov;
    }

    public boolean sweep() {
        return sweep;
    }

    public boolean powered() {
        return true;
    }

    public void apply(String name, int yaw, int pitch, int fov, boolean sweep) {
        String n = name.strip();
        this.name = n.length() > MAX_NAME ? n.substring(0, MAX_NAME) : n;
        this.yaw = Mth.clamp(yaw, MIN_YAW, MAX_YAW);
        this.pitch = Mth.clamp(pitch, MIN_PITCH, MAX_PITCH);
        this.fov = Mth.clamp(fov, MIN_FOV, MAX_FOV);
        this.sweep = sweep;
        sync();
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        writeView(tag);
    }

    private void writeView(CompoundTag tag) {
        tag.putString("name", name);
        tag.putInt("yaw", yaw);
        tag.putInt("pitch", pitch);
        tag.putInt("fov", fov);
        tag.putBoolean("sweep", sweep);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        name = tag.getString("name");
        yaw = Mth.clamp(tag.getInt("yaw"), MIN_YAW, MAX_YAW);
        pitch = Mth.clamp(tag.getInt("pitch"), MIN_PITCH, MAX_PITCH);
        fov = tag.contains("fov") ? Mth.clamp(tag.getInt("fov"), MIN_FOV, MAX_FOV) : 70;
        sweep = tag.getBoolean("sweep");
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
