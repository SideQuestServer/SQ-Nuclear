package com.sqc.nuclearsq.weapon.client;

import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.weapon.ThrownWeapon;
import com.sqc.nuclearsq.weapon.WeaponItem;
import com.sqc.nuclearsq.weapon.WeaponParts;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class ThrownWeaponRenderer extends EntityRenderer<ThrownWeapon> {
    private static final float SIZE = WeaponPose.SCALE / 16;

    ThrownWeaponRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public void render(ThrownWeapon e, float yaw, float partial, PoseStack ps, MultiBufferSource buf, int light) {
        if (e.shown().isEmpty()) return;
        WeaponParts w = WeaponItem.parts(e.shown());
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(Mth.lerp(partial, e.yRotO, e.getYRot()) - 90));
        ps.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(partial, e.xRotO, e.getXRot()) - 90));
        ps.scale(SIZE, SIZE, SIZE);
        ps.translate(0, -w.handle().length - w.head().height * 0.6f, 0);
        WeaponRenderer.show(w, ps, buf, light, OverlayTexture.NO_OVERLAY, new Quaternionf());
        ps.popPose();
        super.render(e, yaw, partial, ps, buf, light);
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownWeapon e) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
