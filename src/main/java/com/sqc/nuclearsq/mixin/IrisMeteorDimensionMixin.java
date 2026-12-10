package com.sqc.nuclearsq.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.sqc.nuclearsq.portal.PortalMeteor;

import net.minecraft.client.Minecraft;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
public abstract class IrisMeteorDimensionMixin {
    @Unique
    private static Object nuclearsq$end;

    @Inject(method = "getCurrentDimension", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private static void nuclearsq$meteorAsEnd(CallbackInfoReturnable<Object> cir) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().equals(PortalMeteor.DIM)) return;
        try {
            if (nuclearsq$end == null) nuclearsq$end = Class.forName("net.irisshaders.iris.shaderpack.DimensionId").getField("END").get(null);
            cir.setReturnValue(nuclearsq$end);
        } catch (Throwable ignored) {
        }
    }
}
