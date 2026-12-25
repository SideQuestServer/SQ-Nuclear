package com.sqc.nuclearsq.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.sqc.nuclearsq.exo.client.ExoSuit;
import com.sqc.nuclearsq.weapon.client.ToolClient;
import com.sqc.nuclearsq.weapon.client.WeaponClient;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void nuclearsq$tool(LivingEntity e, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (e instanceof Player p && ToolClient.takesOver(p)) ((PlayerModel<?>) (Object) this).attackTime = 0;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void nuclearsq$weapon(LivingEntity e, float swing, float amount, float age, float yaw, float pitch, CallbackInfo ci) {
        if (!(e instanceof Player p)) return;
        ExoSuit.animate((PlayerModel<?>) (Object) this, p, age);
        WeaponClient.animate((PlayerModel<?>) (Object) this, p, age - p.tickCount);
        ExoSuit.settle((PlayerModel<?>) (Object) this, p, age - p.tickCount);
    }
}
