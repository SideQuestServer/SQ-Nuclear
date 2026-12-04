package com.sqc.nuclearsq.crane.client;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.crane.CraneBridgeBlock;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class CraneMotion {
    private CraneMotion() {}

    private static final class State {
        final float[] prev = new float[3], cur = new float[3], seen = new float[3];
        final int[] age = new int[3];
        long tick;
    }

    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final CraneRenderer RENDERER = new CraneRenderer(null);
    private static long ticks;

    public static float offset(CraneEndBlockEntity be, int axis, float partial) {
        State s = be.id() == null ? null : STATES.get(be.id());
        float base = axis == CraneEndBlockEntity.BRIDGE ? be.bridgePos() : axis == CraneEndBlockEntity.TROLLEY ? be.trolley() : be.depth();
        if (s == null) return be.motionValue(axis) - base;
        return Mth.lerp(partial, s.prev[axis], s.cur[axis]) - base;
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            STATES.clear();
            return;
        }
        if (mc.isPaused()) return;
        ticks++;
        LocalPlayer player = mc.player;
        for (CraneEndBlockEntity be : CraneEndBlockEntity.clientCranes(mc.level)) {
            if (be.id() == null) continue;
            State s = STATES.get(be.id());
            boolean fresh = s == null;
            if (fresh) {
                s = new State();
                STATES.put(be.id(), s);
            }
            s.tick = ticks;
            float[] before = s.cur.clone();
            for (int a = 0; a < 3; a++) {
                float v = be.motionValue(a);
                if (fresh) {
                    s.prev[a] = s.cur[a] = s.seen[a] = v;
                    continue;
                }
                if (v != s.seen[a]) {
                    s.seen[a] = v;
                    s.age[a] = 0;
                } else s.age[a] = Math.min(s.age[a] + 1, 12);
                float vel = be.velAxis() == a ? be.velDir() * CraneEndBlockEntity.SPEED : 0f;
                float est = v + vel * s.age[a];
                s.prev[a] = s.cur[a];
                float c = s.cur[a] + vel, err = est - c;
                s.cur[a] = Math.abs(err) > 2f ? est : c + err * 0.25f;
                if (Math.abs(s.cur[a] - s.prev[a]) > 2f) s.prev[a] = s.cur[a];
            }
            if (player != null && !fresh) carry(be, player, s.cur[0] - before[0], s.cur[1] - before[1]);
        }
        STATES.values().removeIf(s -> ticks - s.tick > 100);
    }

    private static void carry(CraneEndBlockEntity be, LocalPlayer player, float db, float dt) {
        if (!player.onGround() || player.isPassenger() || Math.abs(db) > 1f || Math.abs(dt) > 1f || db == 0 && dt == 0) return;
        BlockPos m = be.getBlockPos();
        Direction w = CraneBridgeBlock.wDir(be.spanDir().getAxis()), r = be.railDir(), sp = be.spanDir();
        AABB bridge = AABB.encapsulatingFullBlocks(m.relative(w, -2), be.column(be.span()).relative(w, 2).above(4)).move(r.getStepX() * db, 0, r.getStepZ() * db);
        double y = player.getY() - m.getY();
        if (y < 1.0 || !bridge.contains(player.position())) return;
        Vec3 move = new Vec3(r.getStepX() * db, 0, r.getStepZ() * db);
        AABB trolley = AABB.encapsulatingFullBlocks(be.column(be.trolley() - 1).relative(w, -1).above(2), be.column(be.trolley() + 1).relative(w, 1).above(4))
                .move(r.getStepX() * db + sp.getStepX() * (offsetNow(be) - dt), 0, r.getStepZ() * db + sp.getStepZ() * (offsetNow(be) - dt));
        if (y >= 2.8 && trolley.contains(player.position())) move = move.add(sp.getStepX() * dt, 0, sp.getStepZ() * dt);
        player.move(MoverType.SELF, move);
    }

    private static float offsetNow(CraneEndBlockEntity be) {
        State s = STATES.get(be.id());
        return s == null ? 0f : s.cur[CraneEndBlockEntity.TROLLEY] - be.trolley();
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        PoseStack ps = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean any = false;
        for (CraneEndBlockEntity be : CraneEndBlockEntity.clientCranes(mc.level)) {
            if (!event.getFrustum().isVisible(RENDERER.getRenderBoundingBox(be))) continue;
            BlockPos p = be.getBlockPos();
            ps.pushPose();
            ps.translate(p.getX() - cam.x, p.getY() - cam.y, p.getZ() - cam.z);
            RENDERER.render(be, partial, ps, buffers, 0, OverlayTexture.NO_OVERLAY);
            ps.popPose();
            any = true;
        }
        if (any) buffers.endBatch();
    }
}
