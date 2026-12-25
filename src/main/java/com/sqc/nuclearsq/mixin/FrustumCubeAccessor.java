package com.sqc.nuclearsq.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import net.minecraft.client.renderer.culling.Frustum;

@Mixin(Frustum.class)
public interface FrustumCubeAccessor {
    @Invoker("cubeInFrustum")
    boolean nuclearsq$cube(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
}
