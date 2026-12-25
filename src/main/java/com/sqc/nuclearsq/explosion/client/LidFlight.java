package com.sqc.nuclearsq.explosion.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.explosion.LidFlightJob;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkInsert;
import com.sqc.nuclearsq.machine.big.client.BakedMachines;
import com.sqc.nuclearsq.machine.big.client.RbmkRender;
import com.sqc.nuclearsq.network.LidFlightPayload;
import com.sqc.nuclearsq.registry.BombRegistry;
import com.sqc.nuclearsq.registry.ModParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class LidFlight {
    private LidFlight() {}

    private static final float PLATE_Y = 159f / 16f - 0.01f, TOP = 10f, THICK = 1f, SPIN = 2.2f;
    private static final int RODS = 60;

    private static final class Body {
        final Vec3 start, speed;
        final Vector3f axis;
        final float spin;
        final int kind;
        final RbmkCore.Layout lid;
        final byte[] inserts;
        final int light;
        int age;
        Map<RenderType, ?> mesh;

        Body(Vec3 start, Vec3 speed, float spin, int kind, RbmkCore.Layout lid, byte[] inserts, int light) {
            this.light = light;
            this.start = start;
            this.speed = speed;
            this.axis = new Vector3f((float) speed.z, 0, (float) -speed.x).normalize();
            this.spin = spin;
            this.kind = kind;
            this.lid = lid;
            this.inserts = inserts;
        }

        float radius() { return lid == null ? 0.5f : (float) lid.RADIUS + 1f; }
    }

    private static final List<Body> BODIES = new ArrayList<>();

    public static void launch(LidFlightPayload p) {
        ClientLevel level = Minecraft.getInstance().level;
        RbmkCore.Layout l = RbmkCore.forView(p.inserts().length * 3);
        if (level == null || p.inserts().length < l.N) return;
        int light = LevelRenderer.getLightColor(level, BlockPos.containing(p.at()).above(2));
        BODIES.add(new Body(p.at(), p.speed(), SPIN, 0, l, p.inserts(), light));
        RandomSource r = level.random;
        for (int k = 0, n = Math.min(RODS, NuclearClientConfig.DEBRIS.get()); k < n; k++) {
            int i = r.nextInt(l.N), kind = p.inserts()[i];
            if (kind == RbmkCore.EMPTY) continue;
            double a = r.nextDouble() * Math.PI * 2, v = 0.15 + r.nextDouble() * 0.6;
            BODIES.add(new Body(p.at().add(l.DX[i], 0, l.DZ[i]), new Vec3(Math.cos(a) * v, 1.0 + r.nextDouble() * 1.3, Math.sin(a) * v), 3f + r.nextFloat() * 9f, kind, null, null, light));
        }
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            BODIES.clear();
            return;
        }
        if (mc.isPaused()) return;
        BODIES.removeIf(b -> {
            Vec3 p = LidFlightJob.at(b.start, b.speed, ++b.age);
            if (b.lid != null && b.age % 2 == 0) for (int k = 0; k < 6; k++) {
                double a = level.random.nextDouble() * Math.PI * 2, d = b.radius() * level.random.nextDouble();
                level.addParticle(ModParticles.BLAST_STEAM.get(), true, p.x + Math.cos(a) * d, p.y - 1, p.z + Math.sin(a) * d, 0, -0.05, 0);
            }
            if (b.age > LidFlightJob.MAX_AGE || p.y < level.getMinBuildHeight()) return true;
            if (!LidFlightJob.lands(level, b.speed, p, b.age)) return false;
            hit(level, b, p);
            return true;
        });
    }

    private static void hit(ClientLevel level, Body b, Vec3 p) {
        RandomSource r = level.random;
        var dust = new BlockParticleOption(ParticleTypes.BLOCK, BombRegistry.REACTOR_RUBBLE.get().defaultBlockState());
        for (int k = 0, n = b.lid == null ? 8 : 40 + Math.round(b.radius() * 12); k < n; k++) {
            double a = r.nextDouble() * Math.PI * 2, d = b.radius() * Math.sqrt(r.nextDouble());
            level.addParticle(dust, true, p.x + Math.cos(a) * d, p.y + 0.5, p.z + Math.sin(a) * d, Math.cos(a) * 0.3, 0.4, Math.sin(a) * 0.3);
            if (b.lid != null && k % 2 == 0)
                level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, true, p.x + Math.cos(a) * d, p.y + 0.5, p.z + Math.sin(a) * d, Math.cos(a) * 0.12, 0.04, Math.sin(a) * 0.12);
        }
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || BODIES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float pt = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Body b : BODIES) {
            float t = b.age + pt;
            Vec3 p = LidFlightJob.at(b.start, b.speed, t);
            ps.pushPose();
            ps.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
            ps.mulPose(Axis.of(b.axis).rotationDegrees(b.spin * t));
            if (b.lid == null) {
                ps.translate(-0.5, RbmkInsert.CELLS / 2f - 1, -0.5);
                RbmkRender.insert(b.kind, RbmkInsert.CELLS, ps, buffers, b.light);
            } else {
                if (b.mesh == null) b.mesh = BakedMachines.recordRaw((pose, buf) -> plates(b, pose, buf));
                BakedMachines.replayRaw(b.mesh, ps, buffers);
                inserts(b, ps, buffers);
            }
            ps.popPose();
        }
        buffers.endBatch();
    }

    private static void plates(Body b, PoseStack ps, MultiBufferSource buffers) {
        RbmkCore.Layout l = b.lid;
        String id = "rbmk" + (l == RbmkCore.LARGE ? "_large" : l == RbmkCore.MEDIUM ? "_medium" : "");
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "geo/" + id + ".geo.json"));
        if (model != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/block/" + id + ".png")));
            for (GeoBone bone : model.topLevelBones()) plates(bone, l, ps, vc, b.light);
        }
    }

    private static void inserts(Body b, PoseStack ps, MultiBufferSource buffers) {
        RbmkCore.Layout l = b.lid;
        for (int i = 0; i < l.N; i++) {
            if (b.inserts[i] == RbmkCore.EMPTY) continue;
            ps.pushPose();
            ps.translate(l.DX[i] - 0.5, -14f / 16f, l.DZ[i] - 0.5);
            RbmkRender.insert(b.inserts[i], 2 + (i * 7 + i / 5) % 3, ps, buffers, b.light);
            ps.popPose();
        }
    }

    private static void plates(GeoBone bone, RbmkCore.Layout l, PoseStack ps, VertexConsumer vc, int light) {
        for (GeoCube c : bone.getCubes()) {
            float low = Float.MAX_VALUE;
            for (GeoQuad q : c.quads()) if (q != null) for (GeoVertex v : q.vertices()) low = Math.min(low, v.position().y);
            if (low < PLATE_Y) continue;
            Matrix4f m = new Matrix4f().translate((float) c.pivot().x / 16f, (float) c.pivot().y / 16f, (float) c.pivot().z / 16f)
                    .rotateZ((float) c.rotation().z).rotateY((float) c.rotation().y).rotateX((float) c.rotation().x)
                    .translate((float) -c.pivot().x / 16f, (float) -c.pivot().y / 16f, (float) -c.pivot().z / 16f);
            boolean disc = low < PLATE_Y + 0.02f;
            for (GeoQuad q : c.quads()) if (q != null) plate(q, m, l, ps, vc, light, disc);
        }
        for (GeoBone ch : bone.getChildBones()) plates(ch, l, ps, vc, light);
    }

    private static void plate(GeoQuad q, Matrix4f m, RbmkCore.Layout l, PoseStack ps, VertexConsumer vc, int light, boolean disc) {
        Vector3f n = m.transformDirection(new Vector3f(q.normal()));
        Vector3f[] at = new Vector3f[4];
        for (int i = 0; i < 4; i++) at[i] = m.transformPosition(new Vector3f(q.vertices()[i].position())).sub(0, TOP, l.CENTER_Z + 0.5f);
        boolean side = Math.abs(n.y) < 0.5f;
        if (!disc && n.y < 0.5f) return;
        quad(q, at, n, ps, vc, light, 0f, disc && side);
        if (disc && !side) quad(q, at, n.negate(new Vector3f()), ps, vc, light, -THICK, false);
    }

    private static void quad(GeoQuad q, Vector3f[] at, Vector3f n, PoseStack ps, VertexConsumer vc, int light, float dy, boolean stretch) {
        float mid = (at[0].y + at[1].y + at[2].y + at[3].y) / 4;
        for (int i = 0; i < 4; i++) {
            float y = stretch && at[i].y < mid ? at[i].y - THICK : at[i].y + dy;
            vc.addVertex(ps.last(), at[i].x, y, at[i].z).setColor(0xFFFFFFFF).setUv(q.vertices()[i].texU(), q.vertices()[i].texV())
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(ps.last(), n.x, n.y, n.z);
        }
    }
}
