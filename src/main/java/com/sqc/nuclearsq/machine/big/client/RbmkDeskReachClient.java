package com.sqc.nuclearsq.machine.big.client;

import com.sqc.nuclearsq.machine.big.RbmkDesk;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.MonitorTerminal;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkDeskReach;
import com.sqc.nuclearsq.machine.big.RbmkLayout;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class RbmkDeskReachClient {
    private RbmkDeskReachClient() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onUse(InputEvent.InteractionKeyMappingTriggered e) {
        Minecraft mc = Minecraft.getInstance();
        if (!e.isUseItem() || e.getHand() != InteractionHand.MAIN_HAND || mc.player == null || mc.level == null || mc.screen != null || mc.player.isSpectator()) return;
        Level level = mc.level;
        Vec3 eye = mc.player.getEyePosition();
        Vec3 end = eye.add(mc.player.getViewVector(1).scale(RbmkDeskReach.RANGE));
        BlockPos at = BlockPos.containing(eye);
        int r = 24;
        BigMachineBlockEntity best = null;
        int bestId = -1;
        double bestDist = Double.MAX_VALUE;
        double[] bestAt = null;
        RbmkLayout bestL = null;
        for (int cx = SectionPos.blockToSectionCoord(at.getX() - r); cx <= SectionPos.blockToSectionCoord(at.getX() + r); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(at.getZ() - r); cz <= SectionPos.blockToSectionCoord(at.getZ() + r); cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockEntity b : level.getChunk(cx, cz).getBlockEntities().values()) {
                    if (!(b instanceof BigMachineBlockEntity be) || !be.machine().isRbmkModule() || be.formedRot() < 0) continue;
                    RbmkLayout L = RbmkLayout.of(be.machine());
                    AABB area = RbmkDeskReach.area(be);
                    if (!area.inflate(RbmkDeskReach.RANGE).contains(eye)) continue;
                    double[] hit = new double[3];
                    int i = pick(L, be, eye, end, hit);
                    if (i < 0) continue;
                    double d = center(L, be, i).distanceTo(eye);
                    if (d < bestDist) {
                        bestDist = d;
                        best = be;
                        bestId = i;
                        bestL = L;
                        bestAt = hit;
                    }
                }
            }
        }
        if (best == null) return;
        Vec3 target = center(bestL, best, bestId);
        AABB area = RbmkDeskReach.area(best).inflate(0.01);
        BlockHitResult wall = level.clip(new ClipContext(eye, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));
        if (wall.getType() == HitResult.Type.BLOCK) {
            double w = wall.getLocation().distanceTo(eye);
            if (!area.contains(Vec3.atCenterOf(wall.getBlockPos())) && w < bestDist - 0.3) return;
        }
        e.setCanceled(true);
        e.setSwingHand(true);
        PacketDistributor.sendToServer(new RbmkDeskReach.Press(best.getBlockPos(), bestL.ids[bestId], mc.player.isSecondaryUseActive(), (float) bestAt[2]));
    }

    private static Vec3 center(RbmkLayout L, BigMachineBlockEntity be, int k) {
        float[] b = L.box;
        double[] p = RbmkDesk.tilted(L, Math.max(0, L.region[k]), (b[k * 6] + b[k * 6 + 3]) / 2, (b[k * 6 + 1] + b[k * 6 + 4]) / 2, (b[k * 6 + 2] + b[k * 6 + 5]) / 2);
        double[] r = MonitorTerminal.rotate(p[0], p[2], be.formedRot());
        BlockPos c = be.getBlockPos();
        return new Vec3(c.getX() + r[0], c.getY() + p[1], c.getZ() + r[1]);
    }

    private static int pick(RbmkLayout L, BigMachineBlockEntity be, Vec3 eye, Vec3 hit, double[] at) {
        int rot = be.formedRot();
        BlockPos c = be.getBlockPos();
        Vec3 dir = hit.subtract(eye);
        double len = dir.length();
        if (len < 1e-6) return -1;
        Vec3 stop = hit.add(dir.scale(0.4 / len));
        double[] e = MonitorTerminal.rotate(eye.x - c.getX(), eye.z - c.getZ(), (4 - rot) % 4), f = MonitorTerminal.rotate(stop.x - c.getX(), stop.z - c.getZ(), (4 - rot) % 4);
        double ey = eye.y - c.getY(), fy = stop.y - c.getY();
        RbmkDesk.Hit first = RbmkDesk.cast(L, new double[] {e[0], ey, e[1]}, new double[] {f[0], fy, f[1]});
        double[][] fo = first.from(), fv = first.dir();
        int best = first.part(), br = first.region();
        double bt = first.t();
        if (best >= 0) {
            at[0] = fo[br][0] + fv[br][0] * bt;
            at[1] = fo[br][1] + fv[br][1] * bt;
            at[2] = fo[br][2] + fv[br][2] * bt;
        }
        return best;
    }
}
