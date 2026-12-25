package com.sqc.nuclearsq.explosion.client;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.compat.iris.IrisCompat;
import com.sqc.nuclearsq.registry.ModParticles;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class NukeEffects {
    private NukeEffects() {}

    private static final double SHOCK_SPEED = com.sqc.nuclearsq.explosion.NuclearExplosion.SHOCK_SPEED;
    private static final int SKY_IN0 = 20, SKY_IN1 = 80, SKY_HOLD = 300, SKY_OUT = 560;
    private static final int ASH_START = 400, ASH_FULL = 520, ASH_FADE = 1300, ASH_END = 1700;
    private static final BlockParticleOption[] ASH = {
            new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.GRAY_CONCRETE_POWDER.defaultBlockState()),
            new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.BLACK_CONCRETE_POWDER.defaultBlockState()),
            new BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.LIGHT_GRAY_CONCRETE_POWDER.defaultBlockState()),
    };

    private static final class Blast {
        final ResourceKey<Level> dim;
        final Vec3 at;
        final float s;
        int age;
        int hitAge = -1;
        float hitStrength;

        Blast(ResourceKey<Level> dim, Vec3 at, float scale) {
            this.dim = dim;
            this.at = at;
            this.s = Math.max(0.2f, scale);
        }
    }

    private static final List<Blast> BLASTS = new ArrayList<>();
    private static float red;
    private static long lastBoom = Long.MIN_VALUE / 2;

    public static void start(ResourceKey<Level> dim, double x, double y, double z, float scale) {
        BLASTS.add(new Blast(dim, new Vec3(x, y, z), scale));
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { BLASTS.clear(); red = 0; return; }
        ResourceKey<Level> here = mc.level.dimension();
        BLASTS.removeIf(b -> !b.dim.equals(here));
        if (mc.isPaused()) return;
        Vec3 me = mc.player.position();
        float sky = 0f;
        for (int i = BLASTS.size() - 1; i >= 0; i--) {
            Blast b = BLASTS.get(i);
            b.age++;
            double d = me.distanceTo(b.at);
            if (b.hitAge < 0 && b.age >= d / SHOCK_SPEED) {
                b.hitAge = b.age;
                b.hitStrength = (float) Mth.clamp(1.0 - d / (500.0 * b.s), 0.0, 1.0);
                if (Math.abs(mc.level.getGameTime() - lastBoom) >= 20) {
                    lastBoom = mc.level.getGameTime();
                    boom(mc, b, me, BLAST_NEAR, b.hitStrength * 1.4f - 0.3f);
                    boom(mc, b, me, BLAST_FAR, (float) (1.1 - 0.9 * d / (700.0 * b.s)));
                }
            }
            if (b.hitAge >= 0 && b.age - b.hitAge < GUST_TICKS && b.hitStrength > 0) gust(mc, b, me);
            if (b.age > ASH_END && b.hitAge >= 0 && b.age - b.hitAge > 500) { BLASTS.remove(i); continue; }
            sky = Math.max(sky, skyLevel(b, d));
            ash(mc, b, d);
        }
        red = sky;
    }

    private static final SoundEvent BLAST_NEAR = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "nuke_blast_near"));
    private static final SoundEvent BLAST_FAR = SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "nuke_blast_far"));

    private static void boom(Minecraft mc, Blast b, Vec3 me, SoundEvent sound, float volume) {
        if (volume <= 0.02f) return;
        Vec3 at = me.add(b.at.subtract(me).normalize().scale(10));
        mc.getSoundManager().play(new SimpleSoundInstance(sound.getLocation(), SoundSource.MASTER, Math.min(1f, volume), Mth.clamp(1.06f - 0.04f * b.s, 0.8f, 1f),
                mc.level.random, false, 0, SoundInstance.Attenuation.NONE, at.x, at.y, at.z, false));
    }

    private static final int GUST_TICKS = 14;

    private static void gust(Minecraft mc, Blast b, Vec3 me) {
        Vec3 dir = new Vec3(me.x - b.at.x, 0, me.z - b.at.z).normalize();
        RandomSource r = mc.level.random;
        NukeDustParticle.nextGust = true;
        NukeDustParticle.nextSize = 0.35f;
        net.minecraft.client.ParticleStatus status = mc.options.particles().get();
        int share = status == net.minecraft.client.ParticleStatus.MINIMAL ? 4 : status == net.minecraft.client.ParticleStatus.DECREASED ? 2 : 1;
        for (int k = 0, n = Math.round(22 * b.hitStrength) / share; k < n; k++) {
            double back = 4 + r.nextDouble() * 16, side = (r.nextDouble() - 0.5) * 28, v = 1.2 + r.nextDouble() * 1.4;
            mc.level.addAlwaysVisibleParticle(ModParticles.NUKE_DUST.get(), true,
                    me.x - dir.x * back - dir.z * side, me.y - 1 + r.nextDouble() * 7, me.z - dir.z * back + dir.x * side,
                    dir.x * v, 0.02, dir.z * v);
        }
        NukeDustParticle.nextGust = false;
        NukeDustParticle.nextSize = 1f;
    }

    private static void ash(Minecraft mc, Blast b, double d) {
        if (b.age < ASH_START || b.age > ASH_END) return;
        float t = b.age < ASH_FULL ? (b.age - ASH_START) / (float) (ASH_FULL - ASH_START)
                : (b.age < ASH_FADE ? 1f : 1f - (b.age - ASH_FADE) / (float) (ASH_END - ASH_FADE));
        float near = (float) Mth.clamp(1.0 - d / (500.0 * b.s), 0.0, 1.0);
        float rate = 28f * t * (0.25f + 0.75f * near);
        RandomSource r = mc.level.random;
        int n = (int) rate + (r.nextFloat() < rate - (int) rate ? 1 : 0);
        Vec3 p = mc.player.position();
        for (int k = 0; k < n; k++) {
            double x = p.x + (r.nextDouble() - 0.5) * 48, z = p.z + (r.nextDouble() - 0.5) * 48;
            double y = p.y + 6 + r.nextDouble() * 18;
            if (r.nextInt(3) == 0) mc.level.addParticle(ParticleTypes.ASH, x, y, z, 0, 0, 0);
            else mc.level.addParticle(ASH[r.nextInt(ASH.length)], x, y, z, 0, 0, 0);
        }
    }

    private static float skyLevel(Blast b, double d) {
        float t;
        if (b.age < SKY_IN0) t = 0f;
        else if (b.age < SKY_IN1) t = (b.age - SKY_IN0) / (float) (SKY_IN1 - SKY_IN0);
        else if (b.age < SKY_HOLD) t = 1f;
        else t = Math.max(0f, 1f - (b.age - SKY_HOLD) / (float) (SKY_OUT - SKY_HOLD));
        float near = (float) Mth.clamp(1.0 - (d - 250.0 * b.s) / (450.0 * b.s), 0.0, 1.0);
        return t * near;
    }

    private static float redLevel() {
        return NuclearClientConfig.RED_SKY.get() ? red : 0f;
    }

    private static final float[] SKY_TOP = {0.55f, 0.07f, 0.03f};
    private static final int[] SKY_RINGS = {-90, -45, -20, -8, 0, 4, 8, 12, 16, 20, 25, 30, 36, 43, 51, 60, 70, 80, 90};

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRenderSky(RenderLevelStageEvent event) {
        boolean shader = IrisCompat.shaderPackInUse();
        if (event.getStage() != (shader ? RenderLevelStageEvent.Stage.AFTER_ENTITIES : RenderLevelStageEvent.Stage.AFTER_SKY)) return;
        float a = redLevel();
        if (a <= 0.01f) return;
        Matrix4fStack mv = RenderSystem.getModelViewStack();
        mv.pushMatrix();
        mv.identity().mul(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        if (shader) {
            RenderSystem.enableDepthTest();
            GL11.glDepthRange(1.0, 1.0);
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float[] fog = RenderSystem.getShaderFogColor();
        for (int i = 1; i < SKY_RINGS.length; i++)
            for (int k = 0; k < 32; k++) {
                skyPoint(b, SKY_RINGS[i - 1], k, fog, a, shader);
                skyPoint(b, SKY_RINGS[i - 1], k + 1, fog, a, shader);
                skyPoint(b, SKY_RINGS[i], k + 1, fog, a, shader);
                skyPoint(b, SKY_RINGS[i], k, fog, a, shader);
            }
        BufferUploader.drawWithShader(b.buildOrThrow());
        if (shader) GL11.glDepthRange(0.0, 1.0);
        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        mv.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private static void skyPoint(BufferBuilder b, int height, int k, float[] fog, float a, boolean shader) {
        float up = height * Mth.DEG_TO_RAD, yaw = k * Mth.TWO_PI / 32, flat = 100f * Mth.cos(up);
        float c = (float) Mth.smoothstep(Mth.clamp(height / 75.0, 0.0, 1.0)), thin = (float) Mth.smoothstep(Mth.clamp((height - 12) / 60.0, 0.0, 1.0));
        b.addVertex(flat * Mth.cos(yaw), 100f * Mth.sin(up), flat * Mth.sin(yaw))
                .setColor(Mth.lerp(c, fog[0], SKY_TOP[0]), Mth.lerp(c, fog[1], SKY_TOP[1]), Mth.lerp(c, fog[2], SKY_TOP[2]), a * (shader ? Mth.lerp(thin, 0.8f, 0.5f) : Mth.lerp(thin, 0.97f, 0.74f)));
    }

    private static final String BLISS_FADE = "if(TEXTURE.a < 0.7 && TEXTURE.a > 0.2)", BLISS_BLEND = "if (TranslucentShader.a > 0.0){", BLISS_FOG = "color += vl.rgb;",
            BLISS_CUT = "gl_FragData[0] *= clamp(1.0 - length(feetPlayerPos) / 100.0 ,0.0,1.0);";

    public static String blissSource(Path path, String source) {
        if (source == null) return null;
        if (path.toString().endsWith("gbuffers_textured_lit.fsh") && source.contains("#define PARTICLES")) return source.replace("#define PARTICLES", "#define PARTICLES\n#define FAR_SMOKE");
        if (source.contains(BLISS_BLEND) && source.contains(BLISS_FOG)) return source
                .replace(BLISS_BLEND, "bool noDepth = abs(z - z2) < 0.0000001 && isEyeInWater == 0;\n  if (TranslucentShader.a > 0.0 && !noDepth){")
                .replace(BLISS_FOG, BLISS_FOG + "\n  if (noDepth) color = color * (1.0 - TranslucentShader.a) + TranslucentShader.rgb * 10.0;");
        if (!source.contains(BLISS_FADE) || !source.contains(BLISS_CUT)) return source;
        return source.replace(BLISS_FADE, "#if !defined LINES && !defined FAR_SMOKE\n\t\t" + BLISS_FADE).replace(BLISS_CUT, BLISS_CUT + "\n\t\t#endif");
    }

    @SubscribeEvent
    public static void onFogColor(ViewportEvent.ComputeFogColor event) {
        float a = redLevel() * 0.85f;
        if (a <= 0.01f) return;
        event.setRed(Mth.lerp(a, event.getRed(), 0.78f));
        event.setGreen(Mth.lerp(a, event.getGreen(), 0.22f));
        event.setBlue(Mth.lerp(a, event.getBlue(), 0.08f));
    }

    @SubscribeEvent
    public static void onFov(ViewportEvent.ComputeFov event) {
        double cfg = NuclearClientConfig.SCREEN_SHAKE.get();
        if (cfg <= 0 || BLASTS.isEmpty() || !event.usedConfiguredFov()) return;
        double kick = 0;
        for (Blast b : BLASTS)
            if (b.hitAge >= 0) kick += b.hitStrength * Math.exp(-(b.age + event.getPartialTick() - b.hitAge) / 9.0);
        if (kick > 0.005) event.setFOV(event.getFOV() * (1.0 + 0.14 * Math.min(1.0, cfg) * Math.min(1.0, kick)));
    }

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        double cfg = NuclearClientConfig.SCREEN_SHAKE.get();
        if (cfg <= 0 || BLASTS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float time = BLASTS.get(0).age + (float) event.getPartialTick();
        float amp = 0f;
        for (Blast b : BLASTS) {
            float t = b.age + (float) event.getPartialTick();
            double d = mc.player.position().distanceTo(b.at);
            float rumble = (float) Mth.clamp(1.0 - d / (300.0 * b.s), 0.0, 1.0) * 0.6f * (float) Math.exp(-t / 220.0);
            float hit = 0f;
            if (b.hitAge >= 0) {
                float th = t - b.hitAge;
                hit = b.hitStrength * (4.0f * (float) Math.exp(-th / 32.0) + 1.0f * (float) Math.exp(-th / 170.0));
            }
            amp += rumble + hit;
        }
        amp *= (float) cfg * 1.4f;
        if (amp < 0.01f) return;
        float yaw = (float) (Math.sin(time * 1.9) * 0.6 + Math.sin(time * 4.3 + 1.0) * 0.4);
        float pitch = (float) (Math.sin(time * 2.3 + 2.0) * 0.6 + Math.sin(time * 5.1) * 0.4);
        float roll = (float) (Math.sin(time * 1.7 + 4.0) * 0.7 + Math.sin(time * 3.7 + 0.5) * 0.3);
        event.setYaw(event.getYaw() + yaw * amp);
        event.setPitch(event.getPitch() + pitch * amp * 0.8f);
        event.setRoll(event.getRoll() + roll * amp * 0.6f);
    }
}
