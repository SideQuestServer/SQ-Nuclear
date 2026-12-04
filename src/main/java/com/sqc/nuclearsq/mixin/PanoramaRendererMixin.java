package com.sqc.nuclearsq.mixin;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.client.MenuStyle;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.PanoramaRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PanoramaRenderer.class)
public class PanoramaRendererMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void nuclearsq$background(GuiGraphics g, int width, int height, float fade, float partialTick, CallbackInfo ci) {
        if (!NuclearClientConfig.loadingPictures()) return;
        MenuStyle.background(g, width, height);
        ci.cancel();
    }
}
