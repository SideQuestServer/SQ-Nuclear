package com.sqc.nuclearsq.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.compat.iris.IrisCompat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class StarSky {
    private static final ResourceLocation STARS = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "sky/stars.bin");
    private static final ResourceLocation STAR = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/environment/star.png");
    private static final ResourceLocation MILKY_WAY = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/environment/milky_way.png");
    private static final ResourceLocation MOON = ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/environment/moon.png");
    private static final ResourceLocation VANILLA_MOON = ResourceLocation.withDefaultNamespace("textures/environment/moon_phases.png");
    private static final double J2000 = 946728000000.0, DAY = 86400000.0;
    private static final float MILKY_WAY_LIGHT = 0.24f, MOON_SIZE = 5.6f;
    private static final String BLISS_SKY = "#define RESOURCEPACK_SKY 0 // [0 1 2 3]", BLISS_STARS = "float stars(vec3 viewPos){",
            BLISS_MOON = "Background += drawMoon(feetPlayerPos_normalized,  lightCol.a * WsunVec, DirectLightColor*20, Background);", BLISS_TEXTURE = "vec4 COLOR = texture2D(texture, texcoord.xy)*color;",
            BLISS_CLOUDS = "float LAYER0_COVERAGE = mix(dailyWeatherParams0.x,";
    private static final int TWINKLE = 24, SLOT = 200;
    private static final VertexBuffer[] stars = new VertexBuffer[TWINKLE];
    private static VertexBuffer milkyWay, quads;
    private static boolean broken, small;

    private StarSky() {}

    @SubscribeEvent
    public static void onReload(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) manager -> {
            clear();
            broken = false;
        });
    }

    private static void clear() {
        for (int i = 0; i < TWINKLE; i++) {
            if (stars[i] != null) stars[i].close();
            stars[i] = null;
        }
        if (milkyWay != null) milkyWay.close();
        milkyWay = null;
        if (quads != null) quads.close();
        quads = null;
    }

    public static boolean active() {
        return !broken && NuclearClientConfig.realStars();
    }

    public static ResourceLocation moon(ResourceLocation texture) {
        ClientLevel level = Minecraft.getInstance().level;
        return active() && level != null && level.dimension() == Level.OVERWORLD && texture.equals(VANILLA_MOON) ? MOON : texture;
    }

    public static boolean render(ClientLevel level, float partialTick, Matrix4f view, Matrix4f sky, Matrix4f projection, Runnable setupFog) {
        if (level.dimension() != Level.OVERWORLD || !active()) return false;
        float light = Math.min(1.0f, level.getStarBrightness(partialTick) * 2.0f) * (1.0f - level.getRainLevel(partialTick));
        boolean shaders = IrisCompat.shaderPackInUse();
        if (shaders != small) {
            clear();
            small = shaders;
        }
        if (milkyWay == null && !load()) return false;
        FogRenderer.setupNoFog();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        if (light > 0.0f) {
            if (!shaders) moonDepth(sky, projection, true);
            Matrix4f pose = new Matrix4f(view).mul(rotation(System.currentTimeMillis(), level.getTimeOfDay(partialTick), NuclearClientConfig.starLatitude()));
            draw(milkyWay, MILKY_WAY, light * MILKY_WAY_LIGHT, pose, projection);
            float time = Mth.positiveModulo(level.getGameTime(), 72000L) + partialTick;
            for (int i = 0; i < TWINKLE; i++) draw(stars[i], STAR, light * twinkle(i, time), pose, projection);
            shootingStar(level.getGameTime(), partialTick, light, view, projection);
            if (!shaders) moonDepth(sky, projection, false);
        }
        blissMoon(level.getMoonPhase(), sky, projection);
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.defaultBlendFunc();
        setupFog.run();
        return true;
    }

    private static void moonDepth(Matrix4f sky, Matrix4f projection, boolean cover) {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_FAN, DefaultVertexFormat.POSITION);
        b.addVertex(0.0f, -100.0f, 0.0f);
        for (int i = 0; i <= 64; i++) b.addVertex(MOON_SIZE * Mth.cos(i * Mth.TWO_PI / 64.0f), -100.0f, MOON_SIZE * Mth.sin(i * Mth.TWO_PI / 64.0f));
        upload(b);
        double depth = cover ? 0.0 : 1.0;
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.colorMask(false, false, false, false);
        RenderSystem.depthMask(true);
        RenderSystem.depthFunc(GL11.GL_ALWAYS);
        GL11.glDepthRange(depth, depth);
        quads.drawWithShader(sky, projection, GameRenderer.getPositionShader());
        GL11.glDepthRange(0.0, 1.0);
        RenderSystem.depthFunc(GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.colorMask(true, true, true, true);
        RenderSystem.enableCull();
    }

    private static void blissMoon(int phase, Matrix4f sky, Matrix4f projection) {
        float size = 6.0f, half = size / 40.0f, u = phase % 4 + 0.5f, v = phase / 4 % 2 + 0.5f;
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        b.addVertex(-size, -100.0f, size).setUv((u + half) / 4.0f, (v + half) / 2.0f).setColor(0);
        b.addVertex(size, -100.0f, size).setUv((u - half) / 4.0f, (v + half) / 2.0f).setColor(0);
        b.addVertex(size, -100.0f, -size).setUv((u - half) / 4.0f, (v - half) / 2.0f).setColor(0);
        b.addVertex(-size, -100.0f, -size).setUv((u + half) / 4.0f, (v - half) / 2.0f).setColor(0);
        upload(b);
        draw(quads, MOON, 1.0f, sky, projection);
    }

    private static void upload(BufferBuilder b) {
        if (quads == null) quads = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        quads.bind();
        quads.upload(b.buildOrThrow());
    }

    private static float twinkle(int group, float time) {
        float a = Mth.sin(time * (0.21f + 0.013f * group) + group * 2.4f), b = Mth.sin(time * (0.47f - 0.009f * group) + group * 1.7f);
        return 0.78f + 0.13f * a + 0.09f * b;
    }

    public record ShootingStar(Vector3f from, Vector3f along, float length, int start, int ticks) {}

    public static ShootingStar shootingStarIn(long slot) {
        RandomSource rnd = RandomSource.create(slot * 341873128712L + 20261224L);
        rnd.nextLong();
        if (rnd.nextFloat() > 0.4f) return null;
        float yaw = rnd.nextFloat() * Mth.TWO_PI, up = Mth.sin(0.45f + rnd.nextFloat() * 0.9f), flat = Mth.sqrt(1.0f - up * up);
        Vector3f from = new Vector3f(flat * Mth.cos(yaw), up, flat * Mth.sin(yaw));
        float turn = rnd.nextFloat() * Mth.TWO_PI;
        Vector3f along = new Vector3f(Mth.cos(turn), -0.6f, Mth.sin(turn));
        along.sub(new Vector3f(from).mul(from.dot(along))).normalize();
        int ticks = 9 + rnd.nextInt(10);
        return new ShootingStar(from, along, 0.2f + rnd.nextFloat() * 0.3f, rnd.nextInt(SLOT - ticks), ticks);
    }

    private static void shootingStar(long gameTime, float partialTick, float light, Matrix4f view, Matrix4f projection) {
        ShootingStar star = shootingStarIn(Math.floorDiv(gameTime, SLOT));
        if (star == null) return;
        float k = (Math.floorMod(gameTime, SLOT) + partialTick - star.start) / star.ticks;
        if (k <= 0.0f || k >= 1.0f) return;
        float head = star.length * k, tail = Math.max(0.0f, head - star.length * 0.5f), glow = Math.min(1.0f, Math.min(k * 5.0f, (1.0f - k) * 2.5f));
        Vector3f side = new Vector3f(star.from).cross(star.along);
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        int parts = 8;
        for (int i = 0; i < parts; i++) {
            float a = i / (float) parts, c = (i + 1) / (float) parts;
            trail(b, star, side, Mth.lerp(a, tail, head), a, -1.0f);
            trail(b, star, side, Mth.lerp(a, tail, head), a, 1.0f);
            trail(b, star, side, Mth.lerp(c, tail, head), c, 1.0f);
            trail(b, star, side, Mth.lerp(c, tail, head), c, -1.0f);
        }
        Vector3f dir = point(star, head);
        Quaternionf q = new Quaternionf().rotateTo(new Vector3f(0.0f, 0.0f, -1.0f), dir);
        dir.mul(100.0f);
        corner(b, q, dir, 1.3f, -1.3f, 1.0f, 1.0f, 1.0f);
        corner(b, q, dir, 1.3f, 1.3f, 1.0f, 1.0f, 1.0f);
        corner(b, q, dir, -1.3f, 1.3f, 1.0f, 1.0f, 1.0f);
        corner(b, q, dir, -1.3f, -1.3f, 1.0f, 1.0f, 1.0f);
        upload(b);
        RenderSystem.disableCull();
        draw(quads, STAR, light * glow, view, projection);
        RenderSystem.enableCull();
    }

    private static Vector3f point(ShootingStar star, float angle) {
        return new Vector3f(star.from).mul(Mth.cos(angle)).add(new Vector3f(star.along).mul(Mth.sin(angle)));
    }

    private static void trail(BufferBuilder b, ShootingStar star, Vector3f side, float angle, float k, float edge) {
        Vector3f v = point(star, angle).mul(100.0f).add(new Vector3f(side).mul(edge * (0.15f + 0.55f * k)));
        float c = k * k;
        b.addVertex(v.x, v.y, v.z).setUv(0.5f + 0.5f * edge, 0.5f).setColor(c * 0.8f, c * 0.95f, c, 1.0f);
    }

    private static void draw(VertexBuffer buffer, ResourceLocation texture, float light, Matrix4f pose, Matrix4f projection) {
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShaderColor(light, light, light, 1.0f);
        buffer.bind();
        buffer.drawWithShader(pose, projection, GameRenderer.getPositionTexColorShader());
    }

    public static Matrix4f rotation(long millis, float timeOfDay, double latitude) {
        double d = (millis - J2000) / DAY;
        double g = Math.toRadians(357.529 + 0.98560028 * d);
        double l = Math.toRadians(280.459 + 0.98564736 * d + 1.915 * Math.sin(g) + 0.020 * Math.sin(2.0 * g));
        double sun = Math.atan2(Math.cos(Math.toRadians(23.439)) * Math.sin(l), Math.cos(l));
        double t = sun + timeOfDay * 2.0 * Math.PI, phi = Math.toRadians(latitude);
        float st = (float) Math.sin(t), ct = (float) Math.cos(t), sp = (float) Math.sin(phi), cp = (float) Math.cos(phi);
        return new Matrix4f(
                -st, cp * ct, sp * ct, 0.0f,
                ct, cp * st, sp * st, 0.0f,
                0.0f, sp, -cp, 0.0f,
                0.0f, 0.0f, 0.0f, 1.0f);
    }

    public static String blissSource(String source) {
        if (source == null || !active()) return source;
        if (source.contains(BLISS_SKY)) return source.replace(BLISS_SKY, "#define RESOURCEPACK_SKY 1 // [0 1 2 3]");
        if (source.contains(BLISS_CLOUDS)) return NuclearClientConfig.clearNights() ? source.replace("uniform int worldDay;", "")
                .replace(BLISS_CLOUDS, "uniform int worldDay;\nfloat nightTime = clamp((float(worldTime) - 12500.0) / 1000.0, 0.0, 1.0) * clamp((23500.0 - float(worldTime)) / 1000.0, 0.0, 1.0);\n"
                        + "float nightLuck = fract(mod(float(worldDay), 1000.0) * 0.618034 + 0.05);\n"
                        + "float nightClouds = nightLuck < 0.4 ? -1.0 : nightLuck < 0.8 ? nightLuck * 0.75 + 0.1 : 9.0;\n"
                        + "float LAYER0_COVERAGE = mix(mix(dailyWeatherParams0.x, min(dailyWeatherParams0.x, nightClouds), nightTime),")
                .replace("float LAYER1_COVERAGE = mix(dailyWeatherParams0.y,", "float LAYER1_COVERAGE = mix(mix(dailyWeatherParams0.y, min(dailyWeatherParams0.y, nightClouds), nightTime),")
                .replace("float LAYER2_COVERAGE = mix(dailyWeatherParams0.z,", "float LAYER2_COVERAGE = mix(mix(dailyWeatherParams0.z, min(dailyWeatherParams0.z, nightClouds), nightTime),") : source;
        if (source.contains(BLISS_MOON)) return source.replace(BLISS_MOON, "vec4 realMoon = texture2D(colortex10, gl_FragCoord.xy*texelSize); "
                + "Background = mix(Background, toLinear(realMoon.rgb * 5.0) * 9.0, 1.0 - abs(2.0 * realMoon.a - 1.0));");
        if (source.contains("#if RESOURCEPACK_SKY != 0") && source.contains("gl_Position = ftransform();")) return source.replace("void main() {", "varying vec3 skyDir;\nvoid main() {")
                .replace("gl_Position = ftransform();", "gl_Position = ftransform(); skyDir = (gl_ModelViewMatrix * gl_Vertex).xyz;");
        if (source.contains("RENDERTARGETS:10") && source.contains(BLISS_TEXTURE)) return source.replace("void main() {", "varying vec3 skyDir;\nuniform vec3 moonPosition;\nvoid main() {")
                .replace(BLISS_TEXTURE, BLISS_TEXTURE + " if (color.a == 0.0) { COLOR = texture2D(texture, texcoord.xy); COLOR.a = clamp(COLOR.a * 4.0 - 3.0, 0.0, 1.0); "
                        + "gl_FragData[0] = vec4(COLOR.a > 0.0 ? COLOR.rgb / 5.0 : vec3(0.0), 1.0 - 0.5 * COLOR.a); return; } "
                        + "if (dot(normalize(skyDir), normalize(moonPosition)) > 0.99842) { discard; return; }");
        if (!source.contains("float StableStarField(") || !source.contains(BLISS_STARS)) return source;
        return source.replace(BLISS_STARS, "float blissStars(vec3 viewPos){") + "\n#if RESOURCEPACK_SKY == 1 || RESOURCEPACK_SKY == 3\n"
                + "vec3 stars(vec3 viewPos){\n\tvec4 sky = texture2D(colortex10, gl_FragCoord.xy*texelSize);\n\treturn sky.a > 0.01 && sky.a < 0.99 ? vec3(0.0) : toLinear(sky.rgb * 5.0) * 6.0;\n}\n#else\n"
                + "float stars(vec3 viewPos){\n\treturn blissStars(viewPos);\n}\n#endif\n";
    }

    private static boolean load() {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(STARS)) {
            ByteBuffer data = ByteBuffer.wrap(in.readAllBytes());
            if (data.capacity() < TWINKLE * 8 || data.capacity() % 8 != 0) throw new IOException("wrong size: " + data.capacity());
            for (int i = 0; i < TWINKLE; i++) stars[i] = upload(starMesh(data, i));
            milkyWay = upload(milkyWayMesh());
            return true;
        } catch (IOException | RuntimeException e) {
            clear();
            broken = true;
            NuclearSQ.LOGGER.warn("NuclearSQ: star catalogue could not be read, vanilla stars stay on", e);
            return false;
        }
    }

    private static VertexBuffer upload(MeshData mesh) {
        VertexBuffer buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(mesh);
        VertexBuffer.unbind();
        return buffer;
    }

    private static MeshData starMesh(ByteBuffer buf, int group) {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        Vector3f back = new Vector3f(0.0f, 0.0f, -1.0f);
        for (int at = group * 8; at + 8 <= buf.capacity(); at += TWINKLE * 8) {
            buf.position(at);
            Vector3f dir = new Vector3f(buf.getShort(), buf.getShort(), buf.getShort()).normalize(100.0f);
            float mag = (buf.get() & 255) / 25.0f - 2.0f, bv = (buf.get() & 255) / 100.0f - 0.4f;
            float size = (0.3f + 1.3f * (float) Math.pow(10.0, -0.16 * mag)) * (small ? 0.5f : 1.0f);
            float light = Math.min(1.0f, (float) Math.pow(10.0, -0.13 * (mag - 1.2)) * (small ? 2.2f : 1.0f));
            float warm = Mth.clamp((bv - 0.35f) / 1.4f, 0.0f, 1.0f), cold = Mth.clamp((0.35f - bv) / 0.65f, 0.0f, 1.0f);
            float r = light * (1.0f - 0.35f * cold), g = light * (1.0f - 0.18f * cold - 0.32f * warm), bl = light * (1.0f - 0.62f * warm);
            Quaternionf q = new Quaternionf().rotateTo(back, dir);
            corner(b, q, dir, size, -size, r, g, bl);
            corner(b, q, dir, size, size, r, g, bl);
            corner(b, q, dir, -size, size, r, g, bl);
            corner(b, q, dir, -size, -size, r, g, bl);
        }
        return b.buildOrThrow();
    }

    private static void corner(BufferBuilder b, Quaternionf q, Vector3f dir, float x, float y, float r, float g, float bl) {
        Vector3f v = new Vector3f(x, y, 0.0f).rotate(q).add(dir);
        b.addVertex(v.x, v.y, v.z).setUv(x > 0.0f ? 1.0f : 0.0f, y > 0.0f ? 1.0f : 0.0f).setColor(r, g, bl, 1.0f);
    }

    private static MeshData milkyWayMesh() {
        int cols = 64, rows = 32;
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i < cols; i++) {
            for (int j = 0; j < rows; j++) {
                sphere(b, i / (float) cols, j / (float) rows);
                sphere(b, i / (float) cols, (j + 1) / (float) rows);
                sphere(b, (i + 1) / (float) cols, (j + 1) / (float) rows);
                sphere(b, (i + 1) / (float) cols, j / (float) rows);
            }
        }
        return b.buildOrThrow();
    }

    private static void sphere(BufferBuilder b, float u, float v) {
        float ra = (0.5f - u) * Mth.TWO_PI, dec = (0.5f - v) * Mth.PI;
        b.addVertex(100.0f * Mth.cos(dec) * Mth.cos(ra), 100.0f * Mth.cos(dec) * Mth.sin(ra), 100.0f * Mth.sin(dec)).setUv(u, v).setColor(1.0f, 1.0f, 1.0f, 1.0f);
    }
}
