package com.sqc.nuclearsq.compat.sable.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.sqc.nuclearsq.compat.sable.SableMove;

import dev.ryanhcode.sable.api.SubLevelAssemblyHelper.AssemblyTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

@Pseudo
@Mixin(targets = "dev.ryanhcode.sable.api.SubLevelAssemblyHelper", remap = false)
public abstract class SableMoveMixin {
    @Inject(method = "moveBlocks", at = @At("HEAD"), require = 0, remap = false)
    private static void nuclearsq$begin(ServerLevel level, AssemblyTransform transform, Iterable<BlockPos> blocks, CallbackInfo ci) {
        SableMove.begin(level, blocks, p -> transform.apply(p), transform.getRotation());
    }

    @ModifyArg(method = "moveBlocks", index = 0, require = 0, remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/level/block/entity/BlockEntity;loadWithComponents(Lnet/minecraft/nbt/CompoundTag;Lnet/minecraft/core/HolderLookup$Provider;)V"))
    private static CompoundTag nuclearsq$fix(CompoundTag tag) {
        return SableMove.fix(tag);
    }

    @Inject(method = "moveBlocks", at = @At("RETURN"), require = 0, remap = false)
    private static void nuclearsq$end(ServerLevel level, AssemblyTransform transform, Iterable<BlockPos> blocks, CallbackInfo ci) {
        SableMove.end(transform.getLevel());
    }
}
