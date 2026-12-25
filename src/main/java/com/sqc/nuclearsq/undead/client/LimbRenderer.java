package com.sqc.nuclearsq.undead.client;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.undead.SeveredLimb;
import com.sqc.nuclearsq.undead.UndeadBody;
import com.sqc.nuclearsq.undead.UndeadType;
import com.sqc.nuclearsq.undead.client.UndeadModel.Rig;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

final class LimbRenderer extends EntityRenderer<SeveredLimb> {
    private static final int FRAME = 39;
    private static final String[] CHAIN = {"arm", "low", "hand", "fin0", "fin0t", "fin1", "fin1t", "fin2", "fin2t"};
    private static float[][] crawl, rest, grip;

    LimbRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 0.2f;
    }

    static void clear() {
        crawl = null;
    }

    private static float[][] frames(JsonObject all, String name) {
        JsonArray f = all.getAsJsonObject(name).getAsJsonArray("f");
        float[][] out = new float[f.size()][];
        for (int i = 0; i < out.length; i++) out[i] = UndeadModel.floats(f.get(i).getAsJsonArray());
        return out;
    }

    private static float[] sample(float[][] f, float u) {
        float x = Mth.clamp(u, 0, 1) * (f.length - 1);
        int a = Math.min(f.length - 2, (int) x);
        float t = x - a;
        float[] out = new float[FRAME];
        for (int i = 0; i < 3; i++) out[i] = Mth.lerp(t, f[a][i], f[a + 1][i]);
        for (int i = 3; i < FRAME; i += 4) {
            Quaternionf p = new Quaternionf(f[a][i], f[a][i + 1], f[a][i + 2], f[a][i + 3]).nlerp(new Quaternionf(f[a + 1][i], f[a + 1][i + 1], f[a + 1][i + 2], f[a + 1][i + 3]), t);
            out[i] = p.x;
            out[i + 1] = p.y;
            out[i + 2] = p.z;
            out[i + 3] = p.w;
        }
        return out;
    }

    private static String rig(UndeadType t) {
        return switch (t) {
            case HALVED, TREE_LURKER, BURROWER, HEADLESS, MUTILATED, BROKEN -> "pack";
            default -> t.id;
        };
    }

    @Override
    public ResourceLocation getTextureLocation(SeveredLimb e) {
        return UndeadModel.id("textures/entity/undead/" + e.kind().id + "_" + e.variant() + ".png");
    }

    @Override
    public void render(SeveredLimb e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        super.render(e, yaw, pt, ps, buf, light);
        Rig rig = Rig.of(e.kind().id, rig(e.kind()));
        UndeadModel m = rig.model;
        int limb = e.limb(), root = m.node(UndeadRenderer.LIMBS[limb]);
        if (root < 0) return;
        if (crawl == null) {
            JsonObject all = UndeadModel.json("undead/arm.json").getAsJsonObject();
            rest = frames(all, "steht");
            grip = frames(all, "fest");
            crawl = frames(all, "lauf");
        }
        float[] pose = new float[(m.names.length + 1) * UndeadModel.TRS];
        rig.clip(e.variant(), rig.clip(e.variant(), "steht") == null ? "geht" : "steht").sample(0, pose);
        float t = (e.tickCount + pt) / 20f, fall = Mth.sqrt(Math.max(0, 1 - Math.max(0, SeveredLimb.LIFE - e.tickCount - pt) / 20f));
        boolean arm = e.arm() && e.landed;
        ps.pushPose();
        ps.translate(0, -0.25 * fall, 0);
        ps.mulPose(Axis.YP.rotationDegrees(-(arm ? Mth.rotLerp(pt, e.yBodyRotO, e.yBodyRot) : e.yBodyRot)));
        Matrix4f at = new Matrix4f(ps.last().pose());
        float[] frame = null;
        if (arm) {
            float phase = Mth.lerp(pt, e.phaseO, e.phase), u = phase - Mth.floor(phase);
            boolean moves = e.phase - e.phaseO > 0.02f;
            frame = e.host() != null ? sample(grip, t / 0.8f % 1) : moves ? sample(crawl, u) : sample(rest, t / 1.795f % 1);
            float z = frame[2] - (moves && e.host() == null ? 0.3f * u : 0);
            if (limb == UndeadBody.ARM_R) mirror(frame);
            at.translate(frame[0], frame[1], z).rotate(new Quaternionf(frame[3], frame[4], frame[5], frame[6])).scale(m.scale);
            String side = limb == UndeadBody.ARM_L ? "_l" : "_r";
            for (int i = 1; i < CHAIN.length; i++) {
                int n = m.node(CHAIN[i] + side);
                if (n >= 0) System.arraycopy(frame, 3 + i * 4, pose, (n + 1) * UndeadModel.TRS + 3, 4);
            }
        } else {
            boolean head = limb == UndeadBody.HEAD;
            float spin = e.landed ? 0 : t * 7;
            at.translate(0, head ? 0.12f : 0.09f, head ? 0 : -0.3f).rotateX(spin + (head ? 0 : -1.5f)).rotateZ(head ? 1.2f : 0.15f).scale(-m.scale, -m.scale, m.scale);
        }
        int overlay = OverlayTexture.pack(OverlayTexture.u(0), OverlayTexture.v(e.hurtTime > 0));
        Matrix4f[] world = new Matrix4f[m.names.length];
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(e)));
        int lod = entityRenderDispatcher.distanceToSqr(e) < 32 * 32 ? 0 : 1;
        for (int i = root; i < world.length; i++) {
            int p = m.parent[i];
            if (i == root) world[i] = at;
            else if (p >= root && world[p] != null && !rig.hidden[e.variant()][i]) {
                int o = (i + 1) * UndeadModel.TRS;
                world[i] = new Matrix4f(world[p]).translate(pose[o], pose[o + 1], pose[o + 2]).rotate(new Quaternionf(pose[o + 3], pose[o + 4], pose[o + 5], pose[o + 6])).scale(pose[o + 7], pose[o + 8], pose[o + 9]);
            }
            if (world[i] == null) continue;
            UndeadModel.emit(vc, world[i], m.quads[lod][i], -1, light, overlay);
            if (!m.overlaid || e.kind() == UndeadType.RADIANT) UndeadModel.emit(vc, world[i], m.glow[lod][i], -1, m.overlaid ? net.minecraft.client.renderer.LightTexture.FULL_BRIGHT : light, overlay);
        }
        UndeadRenderer.stump(buf.getBuffer(RenderType.entityCutoutNoCull(UndeadRenderer.STUMP)), at, limb, light, overlay);
        ps.popPose();
    }

    private static void mirror(float[] f) {
        f[0] = -f[0];
        for (int i = 3; i < FRAME; i += 4) {
            f[i + 1] = -f[i + 1];
            f[i + 2] = -f[i + 2];
        }
    }
}
