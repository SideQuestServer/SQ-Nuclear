package com.sqc.nuclearsq.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.sqc.nuclearsq.weapon.ToolCombat;

import net.minecraft.world.entity.player.Player;

@Mixin(Player.class)
public abstract class PlayerAttackMixin {
    @Inject(method = "getAttackStrengthScale", at = @At("HEAD"), cancellable = true)
    private void nuclearsq$full(float adjust, CallbackInfoReturnable<Float> cir) {
        if (ToolCombat.timed((Player) (Object) this)) cir.setReturnValue(1f);
    }
}
