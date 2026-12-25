package com.sqc.nuclearsq.exo.client;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.compat.iris.IrisCompat;
import com.sqc.nuclearsq.exo.ExoArmorItem;
import com.sqc.nuclearsq.exo.ExoRegistry;
import com.sqc.nuclearsq.machine.big.client.BakedMachines;
import com.sqc.nuclearsq.weapon.client.Stance;
import com.sqc.nuclearsq.weapon.client.WeaponClient;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ExoSuit extends HumanoidModel<LivingEntity> {
    private static final int VERTEX = 8, QUAD = 3 + 4 * VERTEX, FAR = 6, AWAY = 16;
    public static final float ELBOW = 4.8f, GRIP = 0.8f;
    private static final float KNEE = 5.7f, ANKLE = 10, WAIST = 9.8f, WRIST = 9.5f, FOREARM = 0.8f;
    private static final Vector3f DAMPER_LOW = new Vector3f(2.6f, 7.9f, 2.1f), DAMPER_HIGH = new Vector3f(2.7f, 1.1f, 2.1f);

    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final RenderType[] LAYERS = {layer("1"), layer("1_glow"), layer("2"), layer("2_glow")};

    private static float[] data;
    private static final Map<String, int[]> INDEX = new HashMap<>();
    private static ExoSuit model;

    private static final Map<Player, ExoMotion> MOTIONS = new WeakHashMap<>();
    private static final Quaternionf waist = new Quaternionf();
    private static final Quaternionf[] elbow = pair(), wrist = pair(), knee = pair(), ankle = pair();
    private static final boolean[] shown = new boolean[4];
    private static Player posed;
    private static ArmorStand still;
    private static ExoMotion motion;
    private static boolean outside, arms, legs;
    private static float fist;

    private LivingEntity wearer;
    private EquipmentSlot slot;
    private boolean trimmed, scrap, seen, baking;
    private String form = "";
    private int pass;

    private static Quaternionf[] pair() {
        return new Quaternionf[] {new Quaternionf(), new Quaternionf()};
    }

    private ExoSuit() {
        super(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
    }

    private static RenderType layer(String name) {
        return RenderType.armorCutoutNoCull(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "textures/models/armor/exo_layer_" + name + ".png"));
    }

    private static void load() {
        try (var list = ExoSuit.class.getResourceAsStream("/assets/nuclearsq/exo/suit.json"); var in = ExoSuit.class.getResourceAsStream("/assets/nuclearsq/exo/suit.bin")) {
            for (var e : JsonParser.parseString(new String(list.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                var a = e.getValue().getAsJsonArray();
                INDEX.put(e.getKey(), new int[] {a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()});
            }
            ByteBuffer b = ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN);
            float[] out = new float[b.capacity() / 55 * QUAD];
            for (int i = 0; i < out.length;) {
                for (int k = 0; k < 3; k++) out[i++] = b.get() / 127f;
                for (int v = 0; v < 4; v++) {
                    for (int k = 0; k < 3; k++) out[i++] = b.getShort() / 1024f / 16;
                    for (int k = 0; k < 3; k++) out[i++] = b.get() / 127f;
                    for (int k = 0; k < 2; k++) out[i++] = (b.getShort() & 0xFFFF) / 65535f;
                }
            }
            int quads = out.length / QUAD;
            if (b.capacity() % 55 != 0 || INDEX.values().stream().anyMatch(a -> a[0] < 0 || a[1] < 0 || a[2] < 0 || a[0] + Math.max(a[1], a[2]) > quads))
                throw new IOException("suit.json passt nicht zu suit.bin");
            data = out;
        } catch (IOException | RuntimeException ex) {
            NuclearSQ.LOGGER.error("Exo-Anzug-Modell nicht lesbar", ex);
            INDEX.clear();
            data = new float[0];
        }
    }

    private void draw(String key, PoseStack ps, VertexConsumer vc, int light, int overlay, int color) {
        int[] at = INDEX.get((scrap ? "scrap/" : "") + form + key);
        if (at == null) return;
        PoseStack.Pose pose = ps.last();
        Vector3f p = new Vector3f(), n = new Vector3f();
        boolean mirrored = pose.pose().determinant3x3() < 0;
        for (int q = at[0] * QUAD, end = q + at[pass == 1 ? 2 : 1] * QUAD; q < end; q += QUAD) {
            if (seen) {
                pose.pose().transformPosition(data[q + 3], data[q + 4], data[q + 5], p);
                float away = pose.transformNormal(data[q], data[q + 1], data[q + 2], n).dot(p);
                if (away > 0 && away * away > 0.001f * p.lengthSquared()) continue;
            }
            for (int i = 0; i < 4; i++) {
                int v = q + 3 + VERTEX * (mirrored ? 3 - i : i);
                pose.pose().transformPosition(data[v], data[v + 1], data[v + 2], p);
                pose.transformNormal(data[v + 3], data[v + 4], data[v + 5], n);
                vc.addVertex(p.x, p.y, p.z, color, data[v + 6], data[v + 7], overlay, light, n.x, n.y, n.z);
            }
        }
    }

    @Override
    public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, int color) {
        if (wearer == still) return;
        if (pass > 1 && trimmed) {
            trimmed = false;
            return;
        }
        if (data == null) load();
        if (pass == 1) light = LightTexture.FULL_BRIGHT;
        seen = !baking && RenderSystem.getProjectionMatrix().m33() == 0;
        if (!baking) form = seen ? form(ps) : ps.last().pose().getScale(new Vector3f()).x < 4 ? "far/" : "";
        ps.pushPose();
        if (young) {
            float size = slot == EquipmentSlot.HEAD ? 0.75f : 0.5f;
            ps.scale(size, size, size);
            ps.translate(0, slot == EquipmentSlot.HEAD ? 1 : 1.5f, 0);
        }
        paint(ps, vc, light, overlay, color);
        ps.popPose();
    }

    private static String form(PoseStack ps) {
        return beyond(ps, AWAY) ? "away/" : beyond(ps, FAR) ? "far/" : "";
    }

    private static boolean beyond(PoseStack ps, float blocks) {
        return ps.last().pose().getTranslation(new Vector3f()).lengthSquared() > blocks * blocks;
    }

    private void paint(PoseStack ps, VertexConsumer vc, int light, int overlay, int color) {
        if (slot == EquipmentSlot.HEAD) {
            ps.pushPose();
            head.translateAndRotate(ps);
            draw("head", ps, vc, light, overlay, color);
            ps.popPose();
        } else if (slot == EquipmentSlot.CHEST) {
            ps.pushPose();
            body.translateAndRotate(ps);
            draw("body", ps, vc, light, overlay, color);
            if (!baking) core(ps, vc, light, overlay);
            ps.popPose();
            for (int i = 0; i < 2; i++) arm(i, ps, vc, light, overlay, color);
        } else {
            if (slot == EquipmentSlot.LEGS) {
                ps.pushPose();
                body.translateAndRotate(ps);
                if (wearer == posed) hinge(ps, 0, WAIST, waist);
                draw("belt", ps, vc, light, overlay, color);
                ps.popPose();
            }
            for (int i = 0; i < 2; i++) leg(i, ps, vc, light, overlay, color);
        }
        if (pass == 1) pass = 2;
    }

    private void core(PoseStack ps, VertexConsumer vc, int light, int overlay) {
        float f = pass == 1 ? 0.65f - 0.35f * Mth.cos(Util.getMillis() % 1800 / 1800f * Mth.TWO_PI) : 1;
        draw("core", ps, vc, light, overlay, FastColor.ARGB32.colorFromFloat(1, f, f, f));
    }

    private boolean bent(boolean on) {
        return on && wearer == posed;
    }

    private void arm(int i, PoseStack ps, VertexConsumer vc, int light, int overlay, int color) {
        ModelPart part = i == 0 ? rightArm : leftArm;
        float side = i == 0 ? -1 : 1;
        boolean holds = !(wearer.getMainArm() == HumanoidArm.RIGHT == (i == 0) ? wearer.getMainHandItem() : wearer.getOffhandItem()).isEmpty();
        ps.pushPose();
        part.translateAndRotate(ps);
        boolean shut = wearer == posed && fist > 0.5f;
        float grip = holds ? GRIP : wearer == posed ? Mth.lerp(fist, 1, GRIP) : 1;
        ps.scale(side, 1, 1);
        ps.pushPose();
        ps.translate(-5 / 16f, -2 / 16f, 0);
        draw("pad", ps, vc, light, overlay, color);
        draw(i == 0 ? "padR" : "padL", ps, vc, light, overlay, color);
        ps.popPose();
        ps.pushPose();
        ps.scale(1, grip, 1);
        ps.translate(-5 / 16f, -2 / 16f, 0);
        draw("arm", ps, vc, light, overlay, color);
        ps.popPose();
        if (bent(arms)) hinge(ps, 1, ELBOW * grip, side(elbow, i));
        ps.scale(1, grip, 1);
        ps.translate(-5 / 16f, -2 / 16f, 0);
        draw("fore", ps, vc, light, overlay, color);
        draw(i == 0 ? "foreR" : "foreL", ps, vc, light, overlay, color);
        if (bent(arms) && (!holds || shut)) hinge(ps, 6, 2 + WRIST, side(wrist, i));
        draw(holds || shut || wearer.swinging ? "fist" : "hand", ps, vc, light, overlay, color);
        ps.popPose();
    }

    private void leg(int i, PoseStack ps, VertexConsumer vc, int light, int overlay, int color) {
        ps.pushPose();
        (i == 0 ? rightLeg : leftLeg).translateAndRotate(ps);
        ps.scale(i == 0 ? -1 : 1, 1, 1);
        ps.translate(-1.9f / 16, -12 / 16f, 0);
        boolean on = bent(legs);
        if (slot == EquipmentSlot.LEGS) {
            draw("leg", ps, vc, light, overlay, color);
            Vector3f low = new Vector3f(DAMPER_LOW), was = new Vector3f(DAMPER_HIGH).sub(low);
            if (on) side(knee, i).transform(low.sub(0, KNEE, 0)).add(0, KNEE, 0);
            Vector3f now = new Vector3f(DAMPER_HIGH).sub(low);
            Quaternionf turn = new Quaternionf().rotationTo(was, now);
            for (int k = 0; k < 2; k++) {
                Vector3f from = k == 0 ? DAMPER_LOW : DAMPER_HIGH, to = k == 0 ? low : DAMPER_HIGH;
                ps.pushPose();
                ps.translate((to.x + 1.9f) / 16, (to.y + 12) / 16, to.z / 16);
                ps.mulPose(turn);
                ps.scale(1, Math.max(0.55f, now.length() / was.length()), 1);
                ps.translate(-(from.x + 1.9f) / 16, -(from.y + 12) / 16, -from.z / 16);
                draw("damper" + k, ps, vc, light, overlay, color);
                ps.popPose();
            }
        }
        if (on) hinge(ps, 2, 12 + KNEE, side(knee, i));
        if (slot == EquipmentSlot.LEGS) draw("shin", ps, vc, light, overlay, color);
        else {
            if (on) hinge(ps, 2, 12 + ANKLE, side(ankle, i));
            draw("foot", ps, vc, light, overlay, color);
        }
        ps.popPose();
    }

    private static void hinge(PoseStack ps, float x, float y, Quaternionf turn) {
        ps.rotateAround(turn, x / 16, y / 16, 0);
    }

    private static Quaternionf side(Quaternionf[] turns, int i) {
        Quaternionf q = turns[i];
        return i == 0 ? new Quaternionf(q.x, -q.y, -q.z, q.w) : q;
    }

    private static boolean worn(Player p, EquipmentSlot slot) {
        return p.getItemBySlot(slot).getItem() instanceof ExoArmorItem;
    }

    public static boolean wears(Player p) {
        return worn(p, EquipmentSlot.CHEST) || worn(p, EquipmentSlot.LEGS) || worn(p, EquipmentSlot.FEET);
    }

    public static boolean flies(Player p) {
        ExoMotion own = MOTIONS.get(p);
        return own != null && own.flying() && wears(p);
    }

    public static boolean arms(Player p) {
        return outside && motion != null && p == posed && arms;
    }

    public static boolean legs(Player p) {
        return outside && motion != null && p == posed && legs;
    }

    public static void animate(PlayerModel<?> m, Player p, float time) {
        motion = null;
        fist = 0;
        if (!outside) return;
        posed = p;
        arms = worn(p, EquipmentSlot.CHEST);
        legs = (worn(p, EquipmentSlot.LEGS) || p.getItemBySlot(EquipmentSlot.LEGS).isEmpty() && worn(p, EquipmentSlot.FEET))
                && (worn(p, EquipmentSlot.FEET) || p.getItemBySlot(EquipmentSlot.FEET).isEmpty());
        waist.identity();
        for (int i = 0; i < 2; i++) {
            elbow[i].identity();
            wrist[i].identity();
            knee[i].identity();
            ankle[i].identity();
        }
        if (!arms && !legs) {
            MOTIONS.remove(p);
            return;
        }
        boolean flat = p.isVisuallySwimming() || p.isFallFlying() || p.isSleeping() || p.isAutoSpinAttack();
        if (flat || m.riding || !ExoMotion.ready()) {
            MOTIONS.remove(p);
            for (int i = 0; i < 2; i++) {
                if (!flat && !WeaponClient.posing(p)) elbow[i].rotationX(-0.12f);
                knee[i].rotationX(m.riding ? -(i == 0 ? m.rightLeg : m.leftLeg).xRot : 0.1f);
            }
            return;
        }
        motion = MOTIONS.computeIfAbsent(p, k -> new ExoMotion());
        motion.update(p, time, m.crouching, WeaponClient.striking(p));
        motion.apply(m, p, arms, legs);
        waist.set(motion.bends[ExoMotion.CHEST]).invert();
        for (int i = 0; i < 2; i++) {
            int o = i == 0 ? ExoMotion.SIDE : 0;
            elbow[i].set(motion.bends[ExoMotion.FORE + o]);
            wrist[i].set(motion.bends[ExoMotion.HAND + o]);
            knee[i].set(motion.bends[ExoMotion.SHIN + o]);
            ankle[i].set(motion.bends[ExoMotion.FOOT + o]);
        }
        WeaponClient.cover(m);
    }

    public static void settle(PlayerModel<?> m, Player p, float partial) {
        if (!outside || !arms && !legs) {
            WeaponClient.carry(m, p, new Quaternionf());
            return;
        }
        float held = motion == null ? 0 : WeaponClient.weight(p);
        fist = held;
        if (held > 0) {
            boolean still = WeaponClient.still(p, partial);
            Stance stance = WeaponClient.stance(p);
            boolean left = p.getMainArm() == HumanoidArm.LEFT;
            float back = held * (ExoMotion.turned(m.body).transform(new Vector3f(0, 12, 0)).z + m.body.z - motion.seat.z);
            waist.slerp(new Quaternionf(), held);
            for (int i = 0; i < 2; i++) {
                if (!stance.solo || i == 0 != left) {
                    elbow[i].slerp(stance.elbow(i, left), held);
                    wrist[i].slerp(stance.wrist(i, left), held);
                }
                if (still) {
                    knee[i].slerp(stance.knee(i, left), held);
                    ankle[i].slerp(stance.ankle(i, left), held);
                } else (i == 0 ? m.rightLeg : m.leftLeg).z += back;
            }
            WeaponClient.cover(m);
        }
        WeaponClient.carry(m, p, elbow[p.getMainArm() == HumanoidArm.LEFT ? 1 : 0]);
        ModelPart[] limbs = {m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}, covers = {m.rightSleeve, m.leftSleeve, m.rightPants, m.leftPants};
        for (int i = 0; i < 4; i++) {
            if (!(i < 2 ? arms : legs)) continue;
            shown[i] = covers[i].visible;
            limbs[i].visible = false;
            covers[i].visible = false;
        }
    }

    public static Quaternionf elbow(boolean left) {
        return outside && arms ? elbow[left ? 1 : 0] : new Quaternionf();
    }

    public static void hand(Player p, HumanoidArm arm, PoseStack ps) {
        boolean left = arm == HumanoidArm.LEFT;
        if (outside && arms && p == posed) hinge(ps, left ? 1 : -1, ELBOW * GRIP, elbow[left ? 1 : 0]);
    }

    private static final class Skin extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        Skin(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float swing, float amount, float partial, float age, float yaw, float pitch) {
            if (p != posed || !arms && !legs || p.isInvisible() || p.isSpectator()) return;
            VertexConsumer vc = buf.getBuffer(RenderType.entityTranslucent(p.getSkin().texture()));
            int overlay = LivingEntityRenderer.getOverlayCoords(p, 0);
            PlayerModel<?> m = getParentModel();
            boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
            for (int i = 0; i < 2; i++) for (int k = 0; k < (shown[i] ? 2 : 1); k++) {
                if (!arms) break;
                boolean holds = !(p.getMainArm() == HumanoidArm.RIGHT == (i == 0) ? p.getMainHandItem() : p.getOffhandItem()).isEmpty();
                ps.pushPose();
                (i == 0 ? m.rightArm : m.leftArm).translateAndRotate(ps);
                int w = slim ? 3 : 4;
                limb(ps, vc, light, overlay, i == 0 ? 1 - w : -1, -2, w, i == 0 ? 40 : 32 + 16 * k, i == 0 ? 16 + 16 * k : 48, k * 0.25f, holds ? GRIP : Mth.lerp(fist, 1, GRIP), ELBOW, elbow[i], 10, new Quaternionf(), 10);
                ps.popPose();
            }
            for (int i = 0; i < 2; i++) for (int k = 0; k < (shown[2 + i] ? 2 : 1); k++) {
                if (!legs) break;
                ps.pushPose();
                (i == 0 ? m.rightLeg : m.leftLeg).translateAndRotate(ps);
                limb(ps, vc, light, overlay, -2, 0, 4, i == 0 ? 0 : 16 - 16 * k, i == 0 ? 16 + 16 * k : 48, k * 0.25f, 1, KNEE, knee[i], ANKLE, ankle[i], worn(p, EquipmentSlot.FEET) ? 10.6f : 12);
                ps.popPose();
            }
        }
    }

    private static void limb(PoseStack ps, VertexConsumer vc, int light, int overlay, float x, float y, int w, int u, int v, float grow, float grip, float joint, Quaternionf bend, float end, Quaternionf turn, float stop) {
        boolean arm = y < 0;
        float[] rings = {y, joint - 1.2f, joint, joint + 1.2f, end - 0.6f, end, stop};
        Vector3f[][] at = new Vector3f[rings.length][4];
        Quaternionf halfBend = new Quaternionf().slerp(bend, 0.5f), halfTurn = new Quaternionf().slerp(turn, 0.5f);
        float middle = x + w / 2f, depth = 2 + grow - (v < 48 ? 0.02f : 0.04f);
        PoseStack.Pose pose = ps.last();
        for (int r = 0; r < rings.length; r++) for (int c = 0; c < 4; c++) {
            float h = rings[r];
            Vector3f p = new Vector3f(c == 0 || c == 3 ? x - grow : x + w + grow, h + (r == 0 ? -grow : r == 6 ? grow : 0), c < 2 ? depth : -depth);
            if (arm && h > joint) p.y = joint + (p.y - joint) * FOREARM;
            if (arm) p.y *= grip;
            if (r > 4) (r == 5 ? halfTurn : turn).transform(p.sub(middle, end, 0)).add(middle, end, 0);
            if (r > 1) (r == 2 ? halfBend : bend).transform(p.sub(middle, joint * grip, 0)).add(middle, joint * grip, 0);
            at[r][c] = p.div(16);
        }
        int[] seam = {0, w, w + 4, 2 * w + 4, 2 * w + 8};
        Vector3f n = new Vector3f();
        for (int r = 0; r < rings.length - 1; r++) {
            if (rings[r + 1] <= rings[r]) continue;
            for (int c = 0; c < 4; c++) {
                int d = (c + 1) % 4;
                Vector3f a = at[r][c], b = at[r][d], e = at[r + 1][c], f = at[r + 1][d];
                new Vector3f(b).sub(e).cross(new Vector3f(f).sub(a), n).normalize();
                float u0 = u + 2 * w + 8 - seam[c], u1 = u + 2 * w + 8 - seam[c + 1], v0 = v + 4 + rings[r] - y, v1 = v + 4 + rings[r + 1] - y;
                vertex(pose, vc, a, u0, v0, light, overlay, n);
                vertex(pose, vc, b, u1, v0, light, overlay, n);
                vertex(pose, vc, f, u1, v1, light, overlay, n);
                vertex(pose, vc, e, u0, v1, light, overlay, n);
            }
        }
        for (int r = 0; r < rings.length; r += rings.length - 1) {
            new Vector3f(at[r][2]).sub(at[r][0]).cross(new Vector3f(at[r][1]).sub(at[r][3]), n).normalize(r == 0 ? -1 : 1);
            for (int k = 0; k < 4; k++) {
                int c = r == 0 ? k : 3 - k;
                vertex(pose, vc, at[r][c], u + 4 + (r == 0 ? 0 : w) + (c == 0 || c == 3 ? 0 : w), c < 2 == (r == 0) ? v : v + 4, light, overlay, n);
            }
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, Vector3f p, float u, float v, int light, int overlay, Vector3f n) {
        vc.addVertex(pose, p).setColor(-1).setUv(u / 64, v / 64).setOverlay(overlay).setLight(light).setNormal(pose, n.x, n.y, n.z);
    }

    @SubscribeEvent
    public static void onPlayerPre(RenderPlayerEvent.Pre event) {
        outside = true;
        arms = legs = false;
        if (worn(event.getEntity(), EquipmentSlot.HEAD)) event.getRenderer().getModel().hat.visible = false;
    }

    @SubscribeEvent
    public static void onPlayerPost(RenderPlayerEvent.Post event) {
        outside = false;
        posed = null;
        PlayerModel<?> m = event.getRenderer().getModel();
        for (ModelPart part : new ModelPart[] {m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) part.visible = true;
        for (ModelPart part : new ModelPart[] {m.body, m.head, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) part.resetPose();
        WeaponClient.cover(m);
    }

    @SubscribeEvent
    public static void onStandPre(RenderLivingEvent.Pre<?, ?> event) {
        still = null;
        if (!(event.getEntity() instanceof ArmorStand s) || !(event.getMultiBufferSource() instanceof MultiBufferSource.BufferSource) || IrisCompat.shaderPackInUse()
                || RenderSystem.getProjectionMatrix().m33() != 0 || s.getScale() != 1 || s.isPassenger() || s.yBodyRot != s.yBodyRotO || s.level().getGameTime() - s.lastHit < 6
                || beyond(event.getPoseStack(), Math.max(0, RenderSystem.getShaderFogStart() - 3))) return;
        boolean any = false;
        for (EquipmentSlot e : SLOTS) if (s.getItemBySlot(e).getItem() instanceof ExoArmorItem) {
            if (s.getItemBySlot(e).hasFoil() || s.getItemBySlot(e).has(DataComponents.TRIM)) return;
            any = true;
        }
        if (any) still = s;
    }

    @SubscribeEvent
    public static void onStandPost(RenderLivingEvent.Post<?, ?> event) {
        ArmorStand s = still;
        still = null;
        if (s == null || s != event.getEntity() || model == null || !(event.getRenderer().getModel() instanceof HumanoidModel<?> m)) return;
        if (data == null) load();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource buffers = event.getMultiBufferSource();
        int light = event.getPackedLight();
        String form = form(ps);
        List<Object> key = new ArrayList<>(List.of("exo", s.yBodyRot, m.young, form));
        for (EquipmentSlot e : SLOTS) key.add(!(s.getItemBySlot(e).getItem() instanceof ExoArmorItem) ? 0 : ExoRegistry.isScrap(s.getItemBySlot(e)) ? 2 : 1);
        for (ModelPart part : new ModelPart[] {m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg}) key.addAll(List.of(part.xRot, part.yRot, part.zRot));
        key.add(s.getMainHandItem().isEmpty());
        key.add(s.getOffhandItem().isEmpty());
        pose(m, model);
        model.wearer = s;
        model.form = form;
        model.baking = true;
        try {
            BakedMachines.Painter painter = (at, to) -> model.stand(s, at, to, light);
            if (!BakedMachines.drawCached(s.level(), s.blockPosition(), 0, key, ps, buffers, light, null, painter, false, 0)) painter.paint(ps, buffers);
        } finally {
            model.baking = false;
        }
        if (!(s.getItemBySlot(EquipmentSlot.CHEST).getItem() instanceof ExoArmorItem)) return;
        ps.pushPose();
        upright(s, ps);
        if (model.young) {
            ps.scale(0.5f, 0.5f, 0.5f);
            ps.translate(0, 1.5f, 0);
        }
        model.body.translateAndRotate(ps);
        model.scrap = ExoRegistry.isScrap(s.getItemBySlot(EquipmentSlot.CHEST));
        for (model.pass = 0; model.pass < 2; model.pass++) model.core(ps, buffers.getBuffer(LAYERS[model.scrap ? model.pass + 2 : model.pass]), model.pass == 1 ? LightTexture.FULL_BRIGHT : light, OverlayTexture.NO_OVERLAY);
        ps.popPose();
    }

    @SuppressWarnings("unchecked")
    private static void pose(HumanoidModel<?> from, ExoSuit to) {
        ((HumanoidModel<LivingEntity>) from).copyPropertiesTo(to);
    }

    private static void upright(ArmorStand s, PoseStack ps) {
        ps.mulPose(Axis.YP.rotationDegrees(180 - s.yBodyRot));
        ps.scale(-1, -1, 1);
        ps.translate(0, -1.501f, 0);
    }

    private void stand(ArmorStand s, PoseStack ps, MultiBufferSource buffers, int light) {
        ps.pushPose();
        upright(s, ps);
        for (int i = 0; i < 2; i++) for (EquipmentSlot e : SLOTS) {
            if (!(s.getItemBySlot(e).getItem() instanceof ExoArmorItem)) continue;
            slot = e;
            pass = i;
            scrap = ExoRegistry.isScrap(s.getItemBySlot(e));
            renderToBuffer(ps, buffers.getBuffer(LAYERS[scrap ? i + 2 : i]), light, OverlayTexture.NO_OVERLAY, -1);
        }
        ps.popPose();
    }

    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer r) r.addLayer(new Skin(r));
        }
    }

    @SubscribeEvent
    public static void onExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<?> original) {
                if (model == null) model = new ExoSuit();
                model.wearer = entity;
                model.slot = slot;
                model.trimmed = stack.has(DataComponents.TRIM);
                model.scrap = ExoRegistry.isScrap(stack);
                model.pass = 2;
                return model;
            }

            @Override
            public int getArmorLayerTintColor(ItemStack stack, LivingEntity entity, ArmorMaterial.Layer layer, int index, int fallback) {
                model.pass = index;
                return fallback;
            }
        }, ExoRegistry.ARMOR.stream().map(i -> i.get()).toArray(Item[]::new));
    }
}
