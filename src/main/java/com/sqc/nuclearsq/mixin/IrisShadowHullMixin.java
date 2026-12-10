package com.sqc.nuclearsq.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.world.level.block.entity.BlockEntity;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shadows.ShadowRenderer", remap = false)
public abstract class IrisShadowHullMixin {
    @Shadow(remap = false)
    private static List<BlockEntity> visibleBlockEntities;

    @Inject(method = "renderBlockEntities", at = @At("HEAD"), require = 0, remap = false)
    private void nuclearsq$hullShadow(CallbackInfoReturnable<Integer> cir) {
        if (visibleBlockEntities != null) com.sqc.nuclearsq.machine.big.client.BigMachineRenderer.addHullCasters(visibleBlockEntities);
    }
}
