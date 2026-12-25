package com.sqc.nuclearsq.undead.client;

import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.undead.CorpseBlock;
import com.sqc.nuclearsq.undead.CorpseBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class CorpseRenderer implements BlockEntityRenderer<CorpseBlockEntity> {
    private static final ResourceLocation VERMIN = UndeadModel.id("textures/entity/undead/vermin.png");
    private static final double CLOSE = 16 * 16, NEAR = 32 * 32, MID = 64 * 64;
    private static final float UNIT = 1f / 34, POOL_STEP = 0.0015f;
    private static final float[] MAGGOT_A = cube(-0.55f, -0.4f, -0.4f, 0.55f, 0.4f, 0.4f, 0), MAGGOT_B = cube(-0.5f, -0.35f, -0.35f, 0.5f, 0.35f, 0.35f, 0),
            MAGGOT_HEAD = cube(0.475f, -0.25f, -0.25f, 0.825f, 0.25f, 0.25f, 1), FLY = cube(-0.011f, -0.009f, -0.015f, 0.011f, 0.009f, 0.015f, 2);

    private record Maggot(Matrix4f node, float[] k) {}

    private record Corpse(ResourceLocation texture, float[][] quads, List<Maggot> maggots, List<float[]> ground, float[] pool, float wall, boolean flies) {}

    private static Corpse[] corpses;

    static void clear() {
        corpses = null;
    }

    private static float[] cube(float x, float y, float z, float X, float Y, float Z, int color) {
        float u = (color + 0.5f) / 4, v = 0.5f;
        float[][] f = {{0, -1, 0, X, y, Z, x, y, Z, x, y, z, X, y, z}, {0, 1, 0, X, Y, z, x, Y, z, x, Y, Z, X, Y, Z}, {-1, 0, 0, x, y, z, x, y, Z, x, Y, Z, x, Y, z},
                {0, 0, -1, X, y, z, x, y, z, x, Y, z, X, Y, z}, {1, 0, 0, X, y, Z, X, y, z, X, Y, z, X, Y, Z}, {0, 0, 1, x, y, Z, X, y, Z, X, Y, Z, x, Y, Z}};
        float[] out = new float[6 * UndeadModel.STRIDE];
        int n = 0;
        for (float[] s : f) {
            for (int i = 0; i < 3; i++) out[n++] = s[i];
            for (int j = 0; j < 4; j++) {
                for (int i = 0; i < 3; i++) out[n++] = s[3 + j * 3 + i];
                out[n++] = u;
                out[n++] = v;
            }
        }
        return out;
    }

    private static Corpse[] load() {
        UndeadModel m = UndeadModel.model("corpse");
        List<Corpse> out = new ArrayList<>();
        for (JsonElement e : UndeadModel.json("undead/corpses.json").getAsJsonArray()) {
            JsonObject o = e.getAsJsonObject();
            List<List<float[]>> q = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
            List<Maggot> maggots = new ArrayList<>();
            for (JsonElement ne : o.getAsJsonArray("k")) {
                JsonObject n = ne.getAsJsonObject();
                float[] p = UndeadModel.floats(n.getAsJsonArray("p")), r = UndeadModel.floats(n.getAsJsonArray("q"));
                Matrix4f w = new Matrix4f().translate(p[0], p[1], p[2]).rotate(new Quaternionf(r[0], r[1], r[2], r[3]).normalize());
                for (JsonElement b : n.getAsJsonArray("b")) {
                    int i = b.getAsInt();
                    float[] t = moved(m.boxes[i], w);
                    for (int l = 0; l <= m.boxLevel[i]; l++) q.get(l).add(t);
                }
                for (JsonElement g : n.getAsJsonArray("m")) maggots.add(new Maggot(w, UndeadModel.floats(g.getAsJsonArray())));
            }
            List<float[]> ground = new ArrayList<>();
            for (JsonElement g : o.getAsJsonArray("ground")) ground.add(UndeadModel.floats(g.getAsJsonArray()));
            out.add(new Corpse(UndeadModel.id("textures/entity/undead/corpse_" + out.size() + ".png"), new float[][] {UndeadModel.join(q.get(0)), UndeadModel.join(q.get(1)), UndeadModel.join(q.get(2))},
                    maggots, ground, o.get("pool").isJsonNull() ? null : UndeadModel.floats(o.getAsJsonArray("pool")), o.get("wall").getAsFloat(), o.get("flies").getAsBoolean()));
        }
        return out.toArray(new Corpse[0]);
    }

    private static float[] moved(float[] q, Matrix4f w) {
        float[] t = q.clone();
        var v = new Vector3f();
        for (int i = 0; i < t.length; i += UndeadModel.STRIDE) {
            w.transformDirection(v.set(t[i], t[i + 1], t[i + 2]));
            t[i] = v.x;
            t[i + 1] = v.y;
            t[i + 2] = v.z;
            for (int j = i + 3; j < i + UndeadModel.STRIDE; j += 5) {
                w.transformPosition(v.set(t[j], t[j + 1], t[j + 2]));
                t[j] = v.x;
                t[j + 1] = v.y;
                t[j + 2] = v.z;
            }
        }
        return t;
    }

    @Override
    public AABB getRenderBoundingBox(CorpseBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1, 0, 1);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void render(CorpseBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null || !com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass()
                && !com.sqc.nuclearsq.client.OcclusionCull.visible(be.getLevel(), be.getBlockPos(), getRenderBoundingBox(be))) return;
        if (corpses == null) corpses = load();
        Corpse c = corpses[be.type()];
        double d = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(Vec3.atCenterOf(be.getBlockPos()));
        ps.pushPose();
        ps.translate(0.5, 0, 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(180 - be.getBlockState().getValue(CorpseBlock.FACING).toYRot()));
        if (c.wall != 0) ps.translate(0, 0, 0.5 - c.wall);
        float lift = (Math.floorMod(be.getBlockPos().getX(), 4) + 4 * Math.floorMod(be.getBlockPos().getZ(), 4)) * POOL_STEP;
        if (c.pool != null && d < NEAR) pool(c.pool, lift, ps, buf, light, overlay);
        ps.pushPose();
        UndeadModel.root(ps, UNIT);
        UndeadModel.emit(buf.getBuffer(RenderType.entityCutoutNoCull(c.texture)), ps.last().pose(), c.quads[d < NEAR ? 0 : d < MID ? 1 : 2], -1, light, overlay);
        if (d < CLOSE) {
            float t = ((be.getLevel().getGameTime() + be.getBlockPos().asLong() % 997) % 200000 + pt) / 20f;
            VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(VERMIN));
            Matrix4f base = new Matrix4f(ps.last().pose());
            for (Maggot g : c.maggots) maggot(vc, new Matrix4f(base).mul(g.node), g.k, t, false, light, overlay);
            ps.popPose();
            base.set(ps.last().pose());
            if (c.pool != null) for (float[] k : c.ground) maggot(vc, new Matrix4f(base).translate(c.pool[0], lift, c.pool[1]), k, t, true, light, overlay);
            if (c.flies) for (int i = 0; i < 4; i++) {
                float a = t * (2.1f + i * 0.7f) + i * 1.7f;
                UndeadModel.emit(vc, new Matrix4f(base).translate(Mth.sin(a) * 0.32f + Mth.sin(a * 2.3f) * 0.1f, 0.42f + Mth.sin(a * 1.7f + i) * 0.14f, Mth.cos(a * 1.1f) * 0.3f).rotateY(a), FLY, -1, light, overlay);
            }
        } else ps.popPose();
        ps.popPose();
    }

    private static void pool(float[] p, float lift, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCullZOffset(UndeadModel.id("textures/entity/undead/blood_" + (int) p[4] + ".png")));
        ps.pushPose();
        ps.translate(p[0], 0.008 + lift, p[1]);
        ps.mulPose(Axis.YP.rotation(p[2]));
        Matrix4f m = ps.last().pose();
        float r = 0.85f * p[3];
        for (int i = 0; i < 4; i++) {
            float u = i == 1 || i == 2 ? 1 : 0, v = i > 1 ? 1 : 0;
            vc.addVertex(m, (u * 2 - 1) * r, 0, (v * 2 - 1) * r).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(ps.last(), 0, 1, 0);
        }
        ps.popPose();
    }

    private static void maggot(VertexConsumer vc, Matrix4f at, float[] g, float time, boolean ground, int light, int overlay) {
        float a = g[7], s = g[8], t = time * (0.5f + s * 0.4f) + a, p = (Mth.sin(time * (4 + s * 3) + a) + 1) / 2, h = a + Mth.sin(t * 0.7f) * 1.6f, r = ground ? 0.06f : 1.1f;
        float u = g[5] + Mth.cos(t * 0.5f) * r, v = g[6] + Mth.sin(t * 0.43f) * r, w = Mth.sin(time * 3 + a) * 0.5f;
        if (ground) at.translate(u, 0.013f, v).rotateY(h).scale(UNIT);
        else at.translate(Mth.clamp(u, g[0], g[1]), Mth.clamp(v, g[2], g[3]), g[4]).rotateZ(h);
        UndeadModel.emit(vc, at, MAGGOT_A, -1, light, overlay);
        at.translate(0.75f + p * 0.4f, 0, ground ? 0 : -p * 0.25f);
        if (ground) at.rotateY(w);
        else at.rotateZ(w);
        UndeadModel.emit(vc, at, MAGGOT_B, -1, light, overlay);
        UndeadModel.emit(vc, at, MAGGOT_HEAD, -1, light, overlay);
    }
}
