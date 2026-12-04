package com.sqc.nuclearsq.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

@Mixin(ClientLevel.class)
public abstract class ClientLevelCameraMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void nuclearsq$cameraBlockChanged(BlockPos pos, BlockState oldState, BlockState newState, int flags, CallbackInfo ci) {
        com.sqc.nuclearsq.camera.client.CameraFeeds.blockChanged(pos);
    }
}
