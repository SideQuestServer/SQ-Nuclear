package com.sqc.nuclearsq.weapon.client;

import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import org.joml.Matrix4f;
import org.joml.Quaternionf;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.exo.client.ExoSuit;
import com.sqc.nuclearsq.weapon.WeaponItem;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ToolClient {
    private ToolClient() {}

    private static final Map<Player, ToolPose> POSES = new WeakHashMap<>();

    @Nullable
    private static String kind(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof WeaponItem) return null;
        return stack.is(ItemTags.PICKAXES) ? "pickaxe" : stack.is(ItemTags.AXES) ? "axe" : stack.is(ItemTags.SWORDS) ? "sword" : null;
    }

    @Nullable
    private static ToolPose pose(Player p) {
        String kind = kind(p.getMainHandItem());
        if (kind == null) {
            POSES.remove(p);
            return null;
        }
        ToolPose pose = POSES.get(p);
        if (pose == null || !pose.kind.equals(kind)) POSES.put(p, pose = new ToolPose(kind));
        return pose;
    }

    private static void advance(ToolPose pose, Player p, float partial) {
        HitResult aim = Minecraft.getInstance().hitResult;
        pose.advance((p.tickCount + partial) / 20.0, !(p instanceof LocalPlayer) || aim != null && aim.getType() != HitResult.Type.MISS);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            POSES.clear();
            return;
        }
        if (mc.isPaused()) return;
        for (Player p : mc.level.players()) {
            ToolPose pose = pose(p);
            if (pose != null) pose.tick(p.swinging && p.swingingArm == InteractionHand.MAIN_HAND, p.swingTime);
        }
    }

    public static boolean takesOver(Player p) {
        return kind(p.getMainHandItem()) != null && WeaponClient.standing(p) && (p.swingingArm == null || p.swingingArm == InteractionHand.MAIN_HAND);
    }

    static boolean active(Player p) {
        ToolPose pose = POSES.get(p);
        return pose != null && pose.active();
    }

    @Nullable
    static Stance stance(Player p) {
        ToolPose pose = POSES.get(p);
        return pose != null && pose.drawn != null ? pose : null;
    }

    static float weight(Player p) {
        ToolPose pose = POSES.get(p);
        return pose != null && pose.drawn != null ? pose.blend() : 0;
    }

    static void animate(PlayerModel<?> m, Player p, float partial) {
        ToolPose pose = WeaponClient.standing(p) ? pose(p) : POSES.get(p);
        if (pose == null) return;
        pose.drawn = null;
        if (!WeaponClient.standing(p) || !pose.active()) return;
        advance(pose, p, partial);
        float q = pose.blend();
        if (q <= 0) return;
        boolean left = p.getMainArm() == HumanoidArm.LEFT, free = p.getOffhandItem().isEmpty(), still = WeaponClient.still(p, partial);
        ModelPart main = left ? m.leftArm : m.rightArm, off = left ? m.rightArm : m.leftArm;
        ModelPart[] parts = {m.body, m.head, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg};
        PartPose[] was = new PartPose[parts.length];
        for (int i = 0; i < parts.length; i++) was[i] = parts[i].storePose();
        Matrix4f rest = resting(main, left);
        pose.elbows = ExoSuit.arms(p);
        pose.knees = ExoSuit.legs(p);
        pose.solo = !free;
        pose.stand(free, !still, p.isCrouching());
        WeaponClient.shape(m, pose, left, still);
        if (!free) {
            PartPose keep = was[left ? 2 : 3];
            off.setRotation(keep.xRot, keep.yRot, keep.zRot);
            off.yScale = 1;
        }
        for (int i = 0; i < parts.length; i++) mix(parts[i], was[i], q);
        WeaponClient.cover(m);
        pose.drawn = pose.place(rest);
        if (left) mirror(pose.drawn);
    }

    private static Matrix4f resting(ModelPart arm, boolean left) {
        float s = left ? -1 : 1;
        Quaternionf bend = ExoSuit.elbow(left);
        if (left) bend = new Quaternionf(bend.x, -bend.y, -bend.z, bend.w);
        return new Matrix4f().translation(s * arm.x / 16, arm.y / 16, arm.z / 16).rotate(new Quaternionf().rotationZYX(s * arm.zRot, s * arm.yRot, arm.xRot))
                .rotateAround(bend, -1 / 16f, ExoSuit.ELBOW * ExoSuit.GRIP / 16, 0)
                .rotateX(-Mth.HALF_PI).rotateY(Mth.PI).translate(1 / 16f, 0.125f, -0.625f).mul(ToolPose.HELD);
    }

    private static void mirror(Matrix4f m) {
        m.set(new Matrix4f().scaling(-1, 1, 1).mul(m).scale(-1, 1, 1));
    }

    static void mix(ModelPart part, PartPose was, float q) {
        Quaternionf turn = new Quaternionf().rotationZYX(was.zRot, was.yRot, was.xRot).slerp(new Quaternionf().rotationZYX(part.zRot, part.yRot, part.xRot), q);
        var r = turn.getEulerAnglesZYX(new org.joml.Vector3f());
        part.setPos(Mth.lerp(q, was.x, part.x), Mth.lerp(q, was.y, part.y), Mth.lerp(q, was.z, part.z));
        part.setRotation(r.x, r.y, r.z);
        part.yScale = Mth.lerp(q, 1, part.yScale);
    }

    public static boolean drawHeld(Player p, ItemStack stack, HumanoidArm arm, PoseStack ps, MultiBufferSource buf, int light) {
        ToolPose pose = arm == p.getMainArm() ? POSES.get(p) : null;
        if (pose == null || pose.drawn == null || !pose.kind.equals(kind(stack))) return false;
        boolean left = arm == HumanoidArm.LEFT;
        ps.pushPose();
        ps.mulPose(pose.drawn);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(p, stack, left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left, ps, buf, light);
        ps.popPose();
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHand(RenderHandEvent event) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (event.isCanceled() || p == null || event.getHand() != InteractionHand.MAIN_HAND || p.isUsingItem() && p.getUsedItemHand() == InteractionHand.MAIN_HAND) return;
        ItemStack stack = event.getItemStack();
        ToolPose pose = pose(p);
        if (pose == null || !pose.kind.equals(kind(stack))) return;
        event.setCanceled(true);
        advance(pose, p, event.getPartialTick());
        boolean left = p.getMainArm() == HumanoidArm.LEFT;
        HandMotion.Grip g = new HandMotion.Grip(pose.view.now);
        float q = pose.blend();
        Matrix4f to = g.frame(0.68f / 16).mul(ToolPose.VIEW_BACK);
        if (left) mirror(to);
        PoseStack ps = event.getPoseStack();
        ps.pushPose();
        ps.translate(0, -0.6f * event.getEquipProgress() * (1 - q), 0);
        ps.pushPose();
        ps.mulPose(to);
        Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer().renderItem(p, stack, left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, left, ps, event.getMultiBufferSource(), event.getPackedLight());
        ps.popPose();
        if (left) ps.scale(-1, 1, 1);
        HandMotion.arms(ps, event.getMultiBufferSource(), event.getPackedLight(), p, g, 0.06f, pose.sword || !p.getOffhandItem().isEmpty() ? 0 : -0.16f, q);
        ps.popPose();
    }
}
