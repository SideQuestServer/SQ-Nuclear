package com.sqc.nuclearsq.weapon.client;

import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.exo.client.ExoSuit;
import com.sqc.nuclearsq.weapon.Head;
import com.sqc.nuclearsq.weapon.ToolCombat;
import com.sqc.nuclearsq.weapon.WeaponAttackPayload;
import com.sqc.nuclearsq.weapon.WeaponCombat;
import com.sqc.nuclearsq.weapon.WeaponItem;
import com.sqc.nuclearsq.weapon.WeaponParts;
import com.sqc.nuclearsq.weapon.WeaponRegistry;
import com.sqc.nuclearsq.weapon.WeaponSkills;
import com.sqc.nuclearsq.weapon.WeaponSwingPayload;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class WeaponClient {
    private WeaponClient() {}

    private static final Map<Player, WeaponPose> POSES = new WeakHashMap<>();
    private static boolean pressed, next, again;
    private static final int[] READY = new int[Head.values().length];
    private static int wait, idle, last = -1, echo, skip;

    @Nullable
    static WeaponPose pose(Player p) {
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof WeaponItem)) {
            POSES.remove(p);
            return null;
        }
        WeaponParts w = WeaponItem.parts(stack);
        WeaponPose pose = POSES.get(p);
        if (pose == null || !pose.parts.equals(w)) POSES.put(p, pose = new WeaponPose(w));
        return pose;
    }

    static boolean standing(Player p) {
        Pose s = p.getPose();
        return (s == Pose.STANDING || s == Pose.CROUCHING) && !p.isPassenger() && !p.isFallFlying() && !p.isUsingItem() && p.isAlive();
    }

    private static boolean ready(Player p) {
        return standing(p) && p.getMainHandItem().getItem() instanceof WeaponItem;
    }

    public static boolean posing(Player p) {
        return ready(p) || standing(p) && ToolClient.active(p);
    }

    public static boolean striking(Player p) {
        WeaponPose pose = POSES.get(p);
        return standing(p) && (pose != null && pose.swing >= 0 || ToolClient.active(p));
    }

    public static float weight(Player p) {
        WeaponPose pose = ready(p) ? POSES.get(p) : null;
        return pose != null ? pose.blend() : standing(p) ? ToolClient.weight(p) : 0;
    }

    @Nullable
    public static Stance stance(Player p) {
        return ready(p) ? POSES.get(p) : standing(p) ? ToolClient.stance(p) : null;
    }

    public static void carry(PlayerModel<?> m, Player p, Quaternionf elbow) {
        WeaponPose pose = ready(p) ? POSES.get(p) : null;
        if (pose == null) return;
        if (pose.raise < 1) {
            boolean left = p.getMainArm() == HumanoidArm.LEFT;
            ModelPart arm = left ? m.leftArm : m.rightArm;
            Quaternionf upper = new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot), fore = new Quaternionf(upper).mul(elbow);
            float in = left ? 1 : -1, bend = ExoSuit.ELBOW * ExoSuit.GRIP;
            Vector3f at = upper.transform(new Vector3f(in, bend, 0)).add(fore.transform(new Vector3f(0, Stance.ARM - bend, 0))).add(arm.x, arm.y, arm.z);
            Vector3f edge = fore.transform(new Vector3f(0, 1, 0)), shaft = fore.transform(new Vector3f(0, 0, -1));
            for (Vector3f v : new Vector3f[] {at, edge, shaft}) v.set(left ? -v.x : v.x, -v.y, -v.z);
            pose.carry(at.add(0, 24, 0), new Quaternionf().setFromNormalized(new Matrix3f(edge, shaft, new Vector3f(edge).cross(shaft))));
        }
        pose.swingChain();
    }

    private static void advance(WeaponPose pose, Player p, float partial) {
        pose.haste = WeaponCombat.haste(p);
        pose.advance((p.tickCount + partial) / 20.0, p.walkAnimation.speed(partial) > 0.08f || !p.onGround(), p.isCrouching(),
                pose.swing < 0 && ExoSuit.flies(p), p.walkAnimation.position(partial) * 0.6662f, p.onGround() ? Math.min(1, p.walkAnimation.speed(partial)) : 0);
    }

    public static void animate(PlayerModel<?> m, Player p, float partial) {
        WeaponPose pose = ready(p) ? pose(p) : null;
        for (var part : new ModelPart[] {m.rightArm, m.leftArm, m.rightLeg, m.leftLeg, m.rightSleeve, m.leftSleeve, m.rightPants, m.leftPants}) part.yScale = 1;
        if (pose == null) {
            ToolClient.animate(m, p, partial);
            return;
        }
        boolean left = p.getMainArm() == HumanoidArm.LEFT;
        pose.elbows = ExoSuit.arms(p);
        pose.knees = ExoSuit.legs(p);
        advance(pose, p, partial);
        ModelPart[] parts = {m.body, m.head, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        PartPose[] was = new PartPose[parts.length];
        for (int i = 0; i < parts.length; i++) was[i] = parts[i].storePose();
        shape(m, pose, left, still(p, partial));
        if (pose.raise < 1) for (int i = 0; i < parts.length; i++) ToolClient.mix(parts[i], was[i], pose.blend());
        cover(m);
    }

    public static boolean still(Player p, float partial) {
        return p.walkAnimation.speed(partial) <= 0.08f && p.onGround() && !p.isCrouching();
    }

    static void shape(PlayerModel<?> m, Stance pose, boolean left, boolean still) {
        pose.body(m.body, m.head);
        if (left) pose.arms(m.leftArm, m.rightArm);
        else pose.arms(m.rightArm, m.leftArm);
        if (still) {
            if (left) pose.legs(m.leftLeg, m.rightLeg);
            else pose.legs(m.rightLeg, m.leftLeg);
        }
        if (left) for (var part : new ModelPart[] {m.body, m.head, m.rightArm, m.leftArm}) {
            part.x = -part.x;
            if (part == m.head) continue;
            part.yRot = -part.yRot;
            part.zRot = -part.zRot;
        }
        if (left && still) for (var part : new ModelPart[] {m.rightLeg, m.leftLeg}) {
            part.x = -part.x;
            part.yRot = -part.yRot;
        }
    }

    public static void cover(PlayerModel<?> m) {
        m.hat.copyFrom(m.head);
        m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);
        m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);
        m.leftPants.copyFrom(m.leftLeg);
    }

    public static void swing(WeaponSwingPayload payload) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(payload.entity()) instanceof Player p)) return;
        WeaponPose pose = pose(p);
        if (pose == null) return;
        if (payload.swing() == WeaponSwingPayload.HIT) pose.hit();
        else if (payload.swing() == WeaponSwingPayload.STOP) pose.cancel();
        else if (payload.swing() == WeaponSwingPayload.GO) pose.go();
        else if (payload.swing() == WeaponSwingPayload.GUARD) {
            if (p != mc.player || echo <= 0) pose.guard();
        }
        else if (p != mc.player || echo <= 0 || skip <= 0) pose.start(payload.swing());
        else skip--;
    }

    public static boolean skill(Player who) {
        if (!(who instanceof LocalPlayer p) || p != Minecraft.getInstance().player) return false;
        WeaponPose pose = pose(p);
        if (pose == null || p.isSpectator() || !p.isAlive() || p.getForcedPose() != null || WeaponSkills.stunned(p)) return false;
        Head head = pose.parts.head();
        if (wait > 0 || READY[head.ordinal()] > 0) return false;
        PacketDistributor.sendToServer(new WeaponAttackPayload(true));
        last = WeaponSkills.swing(head);
        wait = WeaponCombat.pause(p, pose.parts);
        idle = wait + WeaponCombat.COMBO_TICKS;
        wait += WeaponSkills.hold(head);
        READY[head.ordinal()] = WeaponSkills.cooldown(head);
        echo = 40;
        skip++;
        next = again = false;
        p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), wait);
        pose.start(last);
        if (WeaponSkills.hold(head) > 0) pose.guard();
        return true;
    }

    static float charging(Head head) {
        return READY[head.ordinal()] / (float) WeaponSkills.cooldown(head);
    }

    private static void strike(LocalPlayer p) {
        WeaponPose pose = pose(p);
        if (pose == null || p.isSpectator() || !p.isAlive() || p.isUsingItem() || p.getForcedPose() != null || WeaponSkills.stunned(p)) return;
        if (wait > 0) {
            next = wait <= WeaponCombat.EARLY;
            return;
        }
        last = last == 0 && idle > 0 ? 1 : 0;
        wait = WeaponCombat.pause(p, pose.parts);
        idle = wait + WeaponCombat.COMBO_TICKS;
        echo = 40;
        skip++;
        next = false;
        p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), wait);
        pose.start(last);
    }

    private static void tool(LocalPlayer p, InputEvent.InteractionKeyMappingTriggered event) {
        HitResult aim = Minecraft.getInstance().hitResult;
        if (aim == null || aim.getType() == HitResult.Type.BLOCK) return;
        if (wait > 0) {
            again = wait <= WeaponCombat.EARLY;
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        wait = ToolCombat.pause(p);
        again = next = false;
        p.getCooldowns().addCooldown(p.getMainHandItem().getItem(), wait);
    }

    private static void press(int action, boolean attack) {
        Minecraft mc = Minecraft.getInstance();
        if (action == InputConstants.PRESS && attack && mc.screen == null && mc.mouseHandler.isMouseGrabbed()) pressed = true;
    }

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Pre event) {
        press(event.getAction(), Minecraft.getInstance().options.keyAttack.matchesMouse(event.getButton()));
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        press(event.getAction(), Minecraft.getInstance().options.keyAttack.matches(event.getKey(), event.getScanCode()));
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInteract(InputEvent.InteractionKeyMappingTriggered event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (!event.isAttack() || event.isCanceled() || p == null) return;
        if (ToolCombat.timed(p)) {
            tool(p, event);
            return;
        }
        if (!(p.getMainHandItem().getItem() instanceof WeaponItem)) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        if (!pressed) return;
        pressed = false;
        PacketDistributor.sendToServer(new WeaponAttackPayload(false));
        strike(p);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        pressed = false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            POSES.clear();
            wait = idle = echo = skip = 0;
            java.util.Arrays.fill(READY, 0);
            next = again = false;
            return;
        }
        if (mc.isPaused()) return;
        if (echo > 0 && --echo == 0) skip = 0;
        if (idle > 0) idle--;
        for (int i = 0; i < READY.length; i++) if (READY[i] > 0) READY[i]--;
        if (wait > 0 && --wait == 0) {
            if (next) strike(mc.player);
            else if (again && mc.screen == null && ToolCombat.timed(mc.player)) KeyMapping.click(mc.options.keyAttack.getKey());
            again = false;
        }
        for (var e : POSES.entrySet()) if (e.getValue().swing >= 0) e.getKey().setYBodyRot(e.getKey().getYHeadRot());
    }

    @SubscribeEvent
    public static void onPlayerPre(RenderPlayerEvent.Pre event) {
        WeaponRenderer.worn = ready(event.getEntity());
    }

    @SubscribeEvent
    public static void onPlayerPost(RenderPlayerEvent.Post event) {
        WeaponRenderer.worn = false;
    }

    private static final class HeldLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        HeldLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
            super(parent);
        }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float swing, float amount, float partial, float age, float yaw, float pitch) {
            WeaponPose pose = ready(p) ? pose(p) : null;
            if (pose == null || p.isInvisible() && p.isSpectator()) return;
            ps.pushPose();
            ps.scale(1 / 16f, 1 / 16f, 1 / 16f);
            ps.translate(0, 24, 0);
            ps.scale(p.getMainArm() == HumanoidArm.LEFT ? -1 : 1, -1, -1);
            pose.draw(ps, buf, light, OverlayTexture.NO_OVERLAY);
            ps.popPose();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHand(RenderHandEvent event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (event.isCanceled() || p == null || p.isUsingItem()) return;
        WeaponPose pose = pose(p);
        if (pose == null) {
            if (event.getItemStack().getItem() instanceof WeaponItem) event.setCanceled(true);
            return;
        }
        if (event.getHand() == InteractionHand.OFF_HAND) {
            if (pose.both || event.getItemStack().isEmpty()) event.setCanceled(true);
            return;
        }
        event.setCanceled(true);
        advance(pose, p, event.getPartialTick());
        pose.swingChain();
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.translate(0, -0.6f * event.getEquipProgress(), 0);
        if (p.getMainArm() == HumanoidArm.LEFT) ps.scale(-1, 1, 1);
        pose.drawHand(ps, event.getMultiBufferSource(), event.getPackedLight(), p);
        ps.popPose();
    }

    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer r) r.addLayer(new HeldLayer(r));
        }
    }

    @SubscribeEvent
    public static void onExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private WeaponRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new WeaponRenderer();
                return renderer;
            }
        }, WeaponRegistry.WEAPON.get());
    }

    @SubscribeEvent
    public static void onRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(WeaponRegistry.THROWN.get(), ThrownWeaponRenderer::new);
    }

    @SubscribeEvent
    public static void onDecorations(RegisterItemDecorationsEvent event) {
        event.register(WeaponRegistry.WEAPON.get(), (g, font, stack, x, y) -> {
            Head head = WeaponItem.parts(stack).head();
            Minecraft mc = Minecraft.getInstance();
            if (head == Head.TIP && mc.screen == null && mc.player != null) {
                String count = String.valueOf(WeaponSkills.spears(mc.player));
                g.pose().pushPose();
                g.pose().translate(x + 17 - font.width(count) * 0.7f, y - 1, 200);
                g.pose().scale(0.7f, 0.7f, 1);
                g.drawString(font, count, 0, 0, 0xFFFFFFFF);
                g.pose().popPose();
            }
            float left = charging(head);
            if (left <= 0) return false;
            g.fill(RenderType.guiOverlay(), x, y + 1, x + 2, y + 13, 0xFF1A1D22);
            g.fill(RenderType.guiOverlay(), x, y + 1 + Math.round(12 * left), x + 1, y + 13, 0xFF58C8F0);
            return true;
        });
    }

    @SubscribeEvent
    public static void onScreens(RegisterMenuScreensEvent event) {
        event.register(WeaponRegistry.MENU.get(), WeaponBenchScreen::new);
    }
}
