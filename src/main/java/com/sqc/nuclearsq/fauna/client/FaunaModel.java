package com.sqc.nuclearsq.fauna.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.sqc.nuclearsq.fauna.FaunaLooks;
import com.sqc.nuclearsq.fauna.client.FaunaLibrary.Shape;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Bogged;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.VillagerProfession;

final class FaunaModel<T extends LivingEntity> extends EntityModel<T> {
    static final float UNIT = 1f / 16;
    private static final double FAR = 24;

    final FaunaKind kind;
    final FaunaPose pose = new FaunaPose();
    private final Matrix4f base = new Matrix4f(), at = new Matrix4f();
    boolean far;
    private boolean shorn, dressed;
    private float shade = 1;

    FaunaModel(FaunaKind kind) {
        this.kind = kind;
    }

    Shape shape(T e) {
        return FaunaLibrary.shape(kind.id, FaunaLooks.of(e), e instanceof Sheep s && s.isSheared());
    }

    @Override
    public void setupAnim(T e, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch) {
        float pt = Mth.clamp(age - e.tickCount, 0, 1);
        FaunaMesh.view();
        pose.start(shape(e));
        FaunaAnimator.pose(pose, e, kind, pt, yaw, pitch, riding);
        boolean idle = e instanceof ZombieVillager z && idle(z);
        if (idle || e instanceof ZombieVillager && !e.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) pose.hide("kopfteil");
        pose.finish();
        far = Minecraft.getInstance().getEntityRenderDispatcher().distanceToSqr(e) > com.sqc.nuclearsq.NuclearClientConfig.detailSq(FAR) * e.getScale() * e.getScale();
        shorn = e instanceof Bogged b && b.isSheared() || e instanceof ZombieVillager && (idle || !e.getItemBySlot(EquipmentSlot.CHEST).isEmpty());
        dressed = e instanceof ZombieVillager && e.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
        shade = e instanceof Wolf w && w.isWet() ? w.getWetShade(pt) : 1;
    }

    private static boolean idle(ZombieVillager e) {
        VillagerProfession job = e.getVillagerData().getProfession();
        return job == VillagerProfession.NONE || job == VillagerProfession.NITWIT;
    }

    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, int color) {
        if (shade < 1) color = FastColor.ARGB32.multiply(color, FastColor.ARGB32.colorFromFloat(1, shade, shade, shade));
        draw(ps, vc, FaunaMesh.PLAIN, light, overlay, color);
        if (!shorn) draw(ps, vc, FaunaMesh.MUSHROOM, light, overlay, color);
        if (dressed) draw(ps, vc, FaunaMesh.WOOL, light, overlay, color);
    }

    void draw(PoseStack ps, VertexConsumer vc, int group, int light, int overlay, int color) {
        FaunaMesh m = pose.shape.mesh;
        if (m.filled[group]) draw(ps, vc, far ? m.far[group] : m.near[group], light, overlay, color);
    }

    void draw(PoseStack ps, VertexConsumer vc, float[][] quads, int light, int overlay, int color) {
        base.set(ps.last().pose()).scale(UNIT);
        for (int i = 0; i < quads.length; i++) if (quads[i].length > 0 && !pose.off[i]) FaunaMesh.emit(vc, base.mul(pose.world[i], at), quads[i], color, light, overlay);
    }

    void draw(PoseStack ps, VertexConsumer vc, FaunaMesh extra, int group, int light, int overlay, int color) {
        base.set(ps.last().pose()).scale(UNIT);
        for (int i = 0; i < extra.names.length; i++) {
            if (extra.near[group][i].length > 0) FaunaMesh.emit(vc, base.mul(place(extra, i), at), extra.near[group][i], color, light, overlay);
        }
    }

    private Matrix4f place(FaunaMesh extra, int i) {
        if (i < 0) return new Matrix4f();
        int n = pose.node(extra.names[i]);
        return n >= 0 ? pose.world[n] : new Matrix4f(place(extra, extra.parent[i])).translate(extra.at[i][0], extra.at[i][1], extra.at[i][2]).rotate(extra.turn[i]);
    }

    boolean enter(PoseStack ps, String bone) {
        int n = pose.node(bone);
        if (n < 0) return false;
        ps.scale(UNIT, UNIT, UNIT);
        ps.mulPose(pose.world[n]);
        ps.scale(16, 16, 16);
        return true;
    }
}
