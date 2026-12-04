package com.sqc.nuclearsq.accelerator;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public class AcceleratorSegmentBlockEntity extends BlockEntity implements GeoBlockEntity {
    public record Ring(String dimension, BlockPos center, int diameter) {}

    @Nullable
    public static volatile Ring clientRing;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private BlockPos center = BlockPos.ZERO;
    private int diameter;
    private int segment;
    private boolean panel;
    private boolean unloading;

    public AcceleratorSegmentBlockEntity(BlockPos pos, BlockState state) {
        super(AcceleratorRegistry.SEGMENT_BE.get(), pos, state);
    }

    public void setup(BlockPos center, int diameter, int segment, boolean panel) {
        this.center = center;
        this.diameter = diameter;
        this.segment = segment;
        this.panel = panel;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public BlockPos center() { return center; }
    public int diameter() { return diameter; }
    public int segment() { return segment; }
    public boolean panel() { return panel; }

    private void noteClient() {
        if (level != null && level.isClientSide && diameter > 0) clientRing = new Ring(level.dimension().location().toString(), center, diameter);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        noteClient();
    }

    @Override
    public void onChunkUnloaded() {
        unloading = true;
        super.onChunkUnloaded();
    }

    @Override
    public void setRemoved() {
        Ring r = clientRing;
        if (!unloading && level != null && level.isClientSide && r != null && r.center().equals(center)) clientRing = null;
        super.setRemoved();
    }

    public double angle() {
        return segment * Math.PI * 2 / 16;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("cx", center.getX());
        tag.putInt("cy", center.getY());
        tag.putInt("cz", center.getZ());
        tag.putInt("diameter", diameter);
        tag.putInt("segment", segment);
        tag.putBoolean("panel", panel);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        center = new BlockPos(tag.getInt("cx"), tag.getInt("cy"), tag.getInt("cz"));
        diameter = tag.getInt("diameter");
        segment = tag.getInt("segment");
        panel = tag.getBoolean("panel");
        noteClient();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
