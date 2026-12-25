package com.sqc.nuclearsq.fauna.client;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.fauna.CraterPayload;
import com.sqc.nuclearsq.fauna.CraterShape;
import com.sqc.nuclearsq.registry.ModParticles;
import com.sqc.nuclearsq.undead.UndeadRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class CraterEffects {
    private CraterEffects() {}

    private static final int LASTS = 860, DIES = 520, LYING = 520, MOTES = 500, MOST = 8;
    private static final int[] PIECE_SPEED = {80, 130, 100, 0};
    private static final float[] CLOUD_SPEED = {11.7f, 6, 6, 12}, CLOUD_LIFE = {2.4f, 0.6f, 1.2f, 0.9f}, CLOUD_MORE = {2.6f, 0.5f, 1.2f, 0.8f}, CLOUD_SIZE = {0.6f, 0.5f, 0.45f, 0.5f},
            THROW = {4.5f, 7, 4.5f, 6}, LIFT = {7, 6, 5, 7};
    private static final int GRASS = 0x6a9a2c, MOSS = 0x4c7030, METAL = 0xa2a4a2, RUST = 0x94562e, FIRE = 0xffc040, BLOOD = 0x861a1c, FLESH = 0x963c36, BONE = 0xdcd3b8, COAL = 0x262323, GLASS = 0x2e3a50, CRACK = 0x78ceff, FLY = 0x141212;

    private static final List<Blast> BLASTS = new ArrayList<>();
    private static SpriteSet smoke;

    private static final class Blast {
        final ClientLevel level;
        final BlockPos ground;
        final Vec3 middle;
        final CraterSmoke.Style style;
        final int look;
        final float scale;
        final RandomSource random;
        final float[] next, lasts;
        int age;

        Blast(ClientLevel level, CraterPayload p) {
            this.level = level;
            ground = p.at();
            middle = Vec3.atBottomCenterOf(ground).add(0, 1, 0);
            look = Mth.clamp(p.look(), 0, 3);
            scale = p.scale();
            random = RandomSource.create(p.seed());
            style = CraterSmoke.STYLES[look];
            next = new float[style.count()];
            lasts = new float[style.count()];
            for (int i = 0; i < next.length; i++) {
                lasts[i] = style.time() + style.spread() * random.nextFloat();
                next[i] = 0.25f + lasts[i] * random.nextFloat();
            }
        }

        float one() {
            return random.nextFloat() * 2 - 1;
        }

        Vec3 disc(double from, double to) {
            double a = random.nextDouble() * Mth.TWO_PI, r = (from + (to - from) * Math.sqrt(random.nextDouble())) * scale;
            return new Vec3(middle.x + Math.cos(a) * r, 0, middle.z + Math.sin(a) * r);
        }

        double floor(double x, double z) {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), ground.getY() + 1, Mth.floor(z));
            for (int i = 0; i < 8 && level.getBlockState(p).getCollisionShape(level, p).isEmpty(); i++) p.move(0, -1, 0);
            return p.getY() + 1;
        }

        Vec3 ball(double speed) {
            double a = random.nextDouble() * Mth.TWO_PI, y = random.nextDouble(), s = Math.sqrt(1 - y * y), v = speed * (0.35 + 0.65 * random.nextDouble());
            return new Vec3(Math.cos(a) * s * v, y * v, Math.sin(a) * s * v);
        }
    }

    @SubscribeEvent
    public static void onProviders(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.CRATER_SMOKE.get(), s -> {
            smoke = s;
            return (type, level, x, y, z, vx, vy, vz) -> new CraterSmoke(level, s, CraterSmoke.STYLES[1], new Vec3(x, y, z), null, level.random.nextInt(1000), 6, 1, level.random.nextFloat(), 1, Mth.floor(y));
        });
    }

    private static void add(Minecraft mc, Particle p) {
        ParticleStatus status = mc.options.particles().get();
        if (status == ParticleStatus.ALL || status == ParticleStatus.DECREASED && mc.level.random.nextInt(3) == 0) mc.particleEngine.add(p);
    }

    public static void start(CraterPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || smoke == null || BLASTS.size() >= MOST || mc.options.particles().get() == ParticleStatus.MINIMAL) return;
        Blast b = new Blast(mc.level, p);
        BLASTS.add(b);
        burst(mc, b);
        debris(mc, b, p.torn());
        pieces(mc, b);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (BLASTS.isEmpty() || mc.isPaused()) return;
        for (Iterator<Blast> it = BLASTS.iterator(); it.hasNext();) {
            Blast b = it.next();
            if (b.level != mc.level || ++b.age > LASTS) it.remove();
            else drift(mc, b);
        }
    }

    private static TextureAtlasSprite sprite(BlockState s) {
        return Minecraft.getInstance().getBlockRenderer().getBlockModelShaper().getParticleIcon(s);
    }

    private static TextureAtlasSprite grain() {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(ResourceLocation.withDefaultNamespace("block/white_concrete_powder"));
    }

    private static CraterChip chip(Minecraft mc, Blast b, int color, Vec3 p, Vec3 push, float w, float h, float d, boolean stays) {
        CraterChip c = new CraterChip(b.level, grain(), p, push, w, h, d);
        c.tint(color);
        c.stays = stays;
        c.setLifetime(stays ? LYING + b.random.nextInt(120) : 200);
        add(mc, c);
        return c;
    }

    private static void burst(Minecraft mc, Blast b) {
        RandomSource r = b.random;
        CraterSmoke.Style s = b.style;
        int above = b.ground.getY() + 1;
        for (int i = 0; i < s.burst(); i++) {
            double a = r.nextDouble() * Mth.TWO_PI, q = 0.25 + 0.75 * r.nextDouble();
            Vec3 push = new Vec3(Math.cos(a) * q * s.speed(), r.nextDouble() * s.speed() * s.lift(), Math.sin(a) * q * s.speed()).scale(b.scale);
            add(mc, new CraterSmoke(b.level, smoke, s, b.middle.add(0, 0.5, 0), push, i + 200, 3.2f + 3.4f * r.nextFloat(), (0.7f + 0.6f * r.nextFloat()) * b.scale, r.nextFloat(), 1, above));
        }
        CraterSmoke.Style cloud = CraterSmoke.CLOUDS[b.look];
        for (int i = 0; i < cloud.burst(); i++) add(mc, new CraterSmoke(b.level, smoke, cloud, b.middle.add(0, 0.7, 0), b.ball(CLOUD_SPEED[b.look] * b.scale), i + 400, CLOUD_LIFE[b.look] + CLOUD_MORE[b.look] * r.nextFloat(), CLOUD_SIZE[b.look] * (0.7f + 0.7f * r.nextFloat()) * b.scale, r.nextFloat(), 1, above));
    }

    private static void debris(Minecraft mc, Blast b, List<Integer> torn) {
        RandomSource r = b.random;
        List<TextureAtlasSprite> kinds = new ArrayList<>();
        for (int id : torn) kinds.add(sprite(Block.stateById(id)));
        if (kinds.isEmpty()) kinds.add(sprite(Blocks.DIRT.defaultBlockState()));
        boolean flash = b.look == CraterShape.FLASH;
        int count = flash ? 130 : 190;
        for (int i = 0; i < count; i++) {
            Vec3 at = b.disc(0, flash ? 3.6 : 2.4), out = at.subtract(b.middle.x, 0, b.middle.z).normalize();
            double v = THROW[b.look] * (0.45 + 0.7 * r.nextDouble());
            float s = 0.16f + 0.34f * r.nextFloat();
            Vec3 push = new Vec3(out.x * v + b.one(), LIFT[b.look] * (0.5 + 0.8 * r.nextDouble()), out.z * v + b.one());
            CraterChip c = new CraterChip(b.level, kinds.get(Math.min(kinds.size() - 1, (int) (kinds.size() * r.nextDouble() * r.nextDouble()))), at.add(0, b.middle.y + 0.1 + r.nextDouble() * 0.4, 0), push, s, s, s);
            c.stays = r.nextFloat() > (flash ? 0.9f : 0.62f);
            c.setLifetime(c.stays ? LYING + r.nextInt(120) : 200);
            if (flash && i % 5 == 0) {
                c.hover = 92 + r.nextInt(32);
                c.lift = 1.6 + 3 * r.nextDouble();
            }
            add(mc, c);
        }
        Vec3 heart = b.middle.add(0, 0.8, 0);
        switch (b.look) {
            case CraterShape.SPORES -> {
                for (int i = 0; i < 70; i++) chip(mc, b, i % 3 == 0 ? MOSS : GRASS, heart, b.ball(7).add(0, 2, 0), 0.22f, 0.05f, 0.16f, i % 2 == 0).light(0.25f);
            }
            case CraterShape.SHRAPNEL -> {
                for (int i = 0; i < 90; i++) {
                    Vec3 v = b.ball(15);
                    float l = 0.12f + 0.3f * r.nextFloat();
                    boolean spark = i % 3 == 2;
                    CraterChip c = chip(mc, b, spark ? FIRE : i % 3 == 0 ? METAL : RUST, heart, new Vec3(v.x, 1 + v.y * 0.55, v.z), spark ? 0.09f : l, spark ? 0.09f : 0.06f, spark ? 0.09f : 0.1f + l * 0.4f, !spark);
                    c.glows = spark;
                }
                for (int i = 0; i < 40; i++) chip(mc, b, COAL, heart, b.ball(9), 0.14f, 0.12f, 0.14f, i % 2 == 0);
            }
            case CraterShape.GORE -> {
                for (int i = 0; i < 150; i++) {
                    float s = 0.08f + 0.17f * r.nextFloat();
                    boolean bone = i % 5 == 0;
                    chip(mc, b, bone ? BONE : i % 2 == 0 ? FLESH : BLOOD, heart, b.ball(9.5).add(0, 1.5, 0), bone ? 0.32f : s, bone ? 0.09f : s, bone ? 0.09f : s, i % 3 != 0);
                }
                for (int i = 0; i < 220; i++) {
                    Vec3 v = b.ball(9).scale(1 / 20.0);
                    b.level.addParticle(UndeadRegistry.BLOOD.get(), heart.x, heart.y, heart.z, v.x, v.y + 0.08, v.z);
                }
            }
            default -> {
                for (int i = 0; i < 60; i++) {
                    float s = 0.1f + 0.2f * r.nextFloat();
                    CraterChip c = chip(mc, b, i % 3 == 0 ? CRACK : GLASS, heart, b.ball(10), s, s, s, i % 4 == 0);
                    c.glows = i % 3 == 0;
                }
            }
        }
    }

    private static void pieces(Minecraft mc, Blast b) {
        if (PIECE_SPEED[b.look] == 0) return;
        FaunaMesh mesh = FaunaLibrary.mesh("creeper_" + b.look);
        if (mesh == null) return;
        ResourceLocation texture = FaunaLibrary.texture("creeper_" + b.look);
        Vector3f[] at = new Vector3f[mesh.names.length];
        Quaternionf[] turn = new Quaternionf[at.length];
        for (int i = 0; i < at.length; i++) {
            Vector3f own = new Vector3f(mesh.at[i]);
            int p = mesh.parent[i];
            turn[i] = p < 0 ? new Quaternionf(mesh.turn[i]) : new Quaternionf(turn[p]).mul(mesh.turn[i]);
            at[i] = p < 0 ? own : turn[p].transform(own).add(at[p]);
            float[][] quads = {mesh.near[FaunaMesh.PLAIN][i], mesh.near[FaunaMesh.WOOL][i], mesh.near[FaunaMesh.MUSHROOM][i]};
            float[] bounds = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
            for (float[] q : quads) for (int j = 0; j < q.length; j += FaunaMesh.STRIDE) for (int k = j + 3; k < j + FaunaMesh.STRIDE; k += 5) for (int n = 0; n < 3; n++) {
                bounds[n] = Math.min(bounds[n], q[k + n]);
                bounds[n + 3] = Math.max(bounds[n + 3], q[k + n]);
            }
            if (bounds[0] > bounds[3]) continue;
            Vector3f c = turn[i].transform(new Vector3f((bounds[0] + bounds[3]) / 2, (bounds[1] + bounds[4]) / 2, (bounds[2] + bounds[5]) / 2)).add(at[i]);
            double a = b.random.nextDouble() * Mth.TWO_PI, v = PIECE_SPEED[b.look] / 20.0 * (0.35 + 0.75 * b.random.nextDouble());
            CraterPiece piece = new CraterPiece(b.level, texture, quads, bounds, b.middle.add(c.x / 16, Math.max(0.1, 1.5 - c.y / 16), -c.z / 16), new Vec3(Math.cos(a) * v, 5 + 3.5 * b.random.nextDouble(), Math.sin(a) * v), new Quaternionf().rotationX(Mth.PI).mul(turn[i]));
            piece.setLifetime(LYING + b.random.nextInt(120));
            add(mc, piece);
        }
    }

    private static void drift(Minecraft mc, Blast b) {
        float now = b.age / 20f, still = b.style.rest() + (1 - b.style.rest()) * (float) Math.exp(-Math.max(0, now - 1.5f) / 4.5f), left = b.age < DIES ? 1 : 1 - (b.age - DIES) / (float) (LASTS - DIES);
        for (int i = 0; i < b.next.length; i++) {
            if (now < b.next[i]) continue;
            b.next[i] += b.lasts[i];
            float mix = b.random.nextFloat();
            if (mix > (0.35f + 0.65f * still) * left) continue;
            Vec3 at = b.disc(0, b.style.radius());
            add(mc, new CraterSmoke(b.level, smoke, b.style, new Vec3(at.x, b.floor(at.x, at.z) + 0.25, at.z), null, i, b.lasts[i], (0.75f + 0.5f * b.random.nextFloat()) * b.scale, b.random.nextFloat(), still, b.ground.getY() + 1));
        }
        if (b.age < 30 || b.age > MOTES) return;
        if (b.look == CraterShape.SPORES && b.age % 3 == 0 || b.look == CraterShape.FLASH && b.age % 2 == 0) {
            Vec3 at = b.disc(0, 4);
            boolean flash = b.look == CraterShape.FLASH;
            CraterChip c = chip(mc, b, flash ? b.random.nextBoolean() ? 0x78ceff : 0xd8f4ff : 0xcfe88a, new Vec3(at.x, b.floor(at.x, at.z) + 0.1, at.z), new Vec3(b.one() * 0.2, flash ? 1.1 : 0.65, b.one() * 0.2), 0.09f, 0.09f, 0.09f, false);
            c.soft();
            c.glows = flash;
            c.setLifetime(50 + b.random.nextInt(40));
        } else if (b.look == CraterShape.GORE && b.age % 4 == 0) {
            Vec3 at = b.disc(0, 3);
            CraterChip c = chip(mc, b, FLY, new Vec3(at.x, b.middle.y - 0.4 + b.random.nextDouble() * 1.4, at.z), Vec3.ZERO, 0.055f, 0.055f, 0.055f, false);
            c.flies = b.random.nextInt(1000) + 1;
            c.soft();
            c.setLifetime(90);
        }
    }
}
