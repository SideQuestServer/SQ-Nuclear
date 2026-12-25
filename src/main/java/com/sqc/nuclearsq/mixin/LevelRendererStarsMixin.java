package com.sqc.nuclearsq.mixin;

import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.client.StarSky;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.resources.ResourceLocation;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererStarsMixin {
    @WrapOperation(method = "renderSky", require = 0, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getStarBrightness(F)F"))
    private float nuclearsq$realStars(ClientLevel level, float partialTick, Operation<Float> original, @Local(argsOnly = true, ordinal = 0) Matrix4f view,
            @Local(argsOnly = true, ordinal = 1) Matrix4f projection, @Local(argsOnly = true) Runnable setupFog, @Local PoseStack pose) {
        return StarSky.render(level, partialTick, view, pose.last().pose(), projection, setupFog) ? 0.0f : original.call(level, partialTick);
    }

    @ModifyArg(method = "renderSky", require = 0, index = 1, at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;setShaderTexture(ILnet/minecraft/resources/ResourceLocation;)V"))
    private ResourceLocation nuclearsq$realMoon(ResourceLocation texture) {
        return StarSky.moon(texture);
    }
}
