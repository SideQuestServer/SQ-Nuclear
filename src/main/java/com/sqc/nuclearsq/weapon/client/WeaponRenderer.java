package com.sqc.nuclearsq.weapon.client;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.weapon.Head;
import com.sqc.nuclearsq.weapon.WeaponItem;
import com.sqc.nuclearsq.weapon.WeaponParts;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

public final class WeaponRenderer extends BlockEntityWithoutLevelRenderer {
    static boolean worn;

    WeaponRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext ctx, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        boolean hand = ctx == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || ctx == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (hand && worn) return;
        WeaponParts w = WeaponItem.parts(stack);
        ps.pushPose();
        ps.translate(0.5f, 0.5f, 0.5f);
        if (hand || ctx.firstPerson()) {
            float g = (w.handle().handLow + w.handle().handHigh) / 2, s = 0.6f / 16;
            ps.translate(0, ctx.firstPerson() ? 0 : -0.1f, 0);
            if (!ctx.firstPerson()) ps.mulPose(new Quaternionf().rotationX(-Mth.HALF_PI * 0.05f));
            ps.scale(s, s, s);
            ps.translate(0, -g, 0);
            show(w, ps, buf, light, overlay, new Quaternionf());
        } else {
            boolean gui = ctx == ItemDisplayContext.GUI;
            fit(w, ps, buf, light, overlay, gui ? 1.12f : 0.9f, new Quaternionf().rotationZ(-0.785f).rotateY(gui ? 0.45f : 0));
        }
        ps.popPose();
    }

    static void fit(WeaponParts w, PoseStack ps, MultiBufferSource buf, int light, int overlay, float size, Quaternionf turn) {
        boolean chain = w.head() == Head.CHAIN;
        float top = w.handle().length + (chain ? WeaponMesh.RING : w.head().height), length = top + 2;
        Vector3f mid = turn.transform(new Vector3f(0, top / 2 - 1, 0));
        if (chain) {
            Vector3f tip = turn.transform(new Vector3f(0, top, 0)), end = turn.transform(new Vector3f(0, -2, 0));
            float low = Math.min(end.y, tip.y - WeaponMesh.below(w)), wide = Math.max(tip.x + 5, end.x + 2) - Math.min(tip.x - 5, end.x - 2);
            mid.set((Math.max(tip.x + 5, end.x + 2) + Math.min(tip.x - 5, end.x - 2)) / 2, (tip.y + low) / 2, (tip.z + end.z) / 2);
            length = Math.max(wide, tip.y - low) * 1.25f;
        }
        float s = size / Math.max(26, length);
        ps.scale(s, s, s);
        ps.translate(-mid.x, -mid.y, -mid.z);
        ps.mulPose(turn);
        show(w, ps, buf, light, overlay, turn);
    }

    static void show(WeaponParts w, PoseStack ps, MultiBufferSource buf, int light, int overlay, Quaternionf turn) {
        WeaponMesh.rigid(w, ps, buf, light, overlay, Util.getMillis() % 1000000 / 1000f);
        if (w.head() == Head.CHAIN) WeaponMesh.hanging(w, ps, buf, light, overlay, new Quaternionf(turn).invert().transform(new Vector3f(0.02f, -1, 0)).normalize());
    }
}
