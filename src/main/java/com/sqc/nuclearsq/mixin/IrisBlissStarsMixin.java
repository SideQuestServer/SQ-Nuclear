package com.sqc.nuclearsq.mixin;

import java.nio.file.Path;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.sqc.nuclearsq.client.StarSky;
import com.sqc.nuclearsq.explosion.client.NukeEffects;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.shaderpack.include.IncludeGraph", remap = false)
public abstract class IrisBlissStarsMixin {
    @Inject(method = "readFile", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
    private static void nuclearsq$realStars(Path path, CallbackInfoReturnable<String> cir) {
        String source = cir.getReturnValue(), patched = NukeEffects.blissSource(path, StarSky.blissSource(source));
        if (patched != source) cir.setReturnValue(patched);
    }
}
