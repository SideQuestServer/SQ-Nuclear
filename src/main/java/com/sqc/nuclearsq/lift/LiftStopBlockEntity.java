package com.sqc.nuclearsq.lift;

import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class LiftStopBlockEntity extends BlockEntity {
    @Nullable
    private UUID drive;

    public LiftStopBlockEntity(BlockPos pos, BlockState state) {
        super(LiftRegistry.STOP_BE.get(), pos, state);
    }

    @Nullable
    public UUID drive() {
        return drive;
    }

    public static void link(ItemStack stack, UUID id) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putUUID("LiftDrive", id));
    }

    @Nullable
    public static UUID linked(ItemStack stack) {
        CompoundTag t = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return t.hasUUID("LiftDrive") ? t.getUUID("LiftDrive") : null;
    }

    public Component attach(@Nullable UUID wanted) {
        LiftDriveBlockEntity be = wanted != null ? LiftDriveBlockEntity.find(wanted) : nearest();
        if (be == null || be.getLevel() != level) return Component.translatable("message.nuclearsq.lift.no_drive");
        Component msg = be.addStop(worldPosition);
        if (be.indexOf(worldPosition) >= 0) {
            drive = be.id();
            setChanged();
        }
        return msg;
    }

    @Nullable
    private LiftDriveBlockEntity nearest() {
        LiftDriveBlockEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LiftDriveBlockEntity be : LiftDriveBlockEntity.LOADED.values()) {
            if (be.getLevel() != level || be.isRemoved()) continue;
            double d = be.getBlockPos().distSqr(worldPosition);
            if (d <= bd) {
                bd = d;
                best = be;
            }
        }
        return best;
    }

    public Component call() {
        if (drive == null) return Component.translatable("message.nuclearsq.lift.unlinked");
        if (LiftDriveBlockEntity.moving(drive)) return Component.translatable("message.nuclearsq.lift.moving");
        LiftDriveBlockEntity be = LiftDriveBlockEntity.find(drive);
        if (be == null) return Component.translatable("message.nuclearsq.lift.drive_missing");
        int idx = be.indexOf(worldPosition);
        if (idx < 0) {
            be.addStop(worldPosition);
            idx = be.indexOf(worldPosition);
        }
        if (idx < 0) return Component.translatable("message.nuclearsq.lift.full", LiftDriveBlockEntity.MAX_STOPS);
        Component msg = be.go(idx);
        return msg == null ? Component.translatable("message.nuclearsq.lift.drive_missing") : msg;
    }

    public boolean cabinHere() {
        if (drive == null) return false;
        LiftDriveBlockEntity be = LiftDriveBlockEntity.find(drive);
        return be != null && !be.busy() && worldPosition.equals(be.locate());
    }

    void detach() {
        if (drive == null) return;
        LiftDriveBlockEntity be = LiftDriveBlockEntity.find(drive);
        if (be != null) be.removeStop(worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        if (drive != null) tag.putUUID("Drive", drive);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        drive = tag.hasUUID("Drive") ? tag.getUUID("Drive") : null;
    }
}
