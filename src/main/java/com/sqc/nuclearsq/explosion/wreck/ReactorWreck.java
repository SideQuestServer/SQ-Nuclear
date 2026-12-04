package com.sqc.nuclearsq.explosion.wreck;

import com.sqc.nuclearsq.registry.BombRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.explosion.DebrisFlightJob;
import com.sqc.nuclearsq.explosion.SteamVentJob;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class ReactorWreck {
    private ReactorWreck() {}

    public static final double CORIUM_SV_H = 20.0, RUBBLE_SV_H = 0.02;
    public static final int RUBBLE = 48, SHARDS = 40, PILE_RADIUS = 4, PILE_HEIGHT = 5;
    public static final float FLOW_CHANCE = 0.6f;
    private static final int DEPTH = 24;

    public static double strength(float scale) {
        double s = Math.min(1.0, Math.max(0.0, scale));
        return s * s * s;
    }

    public static void form(ServerLevel lv, BlockPos core, int r, float scale) {
        if (!lv.getBlockState(core).canBeReplaced()) return;
        BlockPos foot = floor(lv, core, r);
        if (foot != null) {
            corium(lv, foot, scale);
            pile(lv, foot, r, scale);
        }
        double f = Math.min(1.0, r / (double) com.sqc.nuclearsq.explosion.NuclearExplosion.STEAM_RADIUS);
        SteamVentJob.start(lv, foot != null ? foot : core, 2 + (int) Math.round(PILE_RADIUS * f));
    }

    public static List<DebrisFlightJob.Piece> pieces(ServerLevel lv, Vec3 core, int r, float scale) {
        double f = Math.min(1.0, r / (double) com.sqc.nuclearsq.explosion.NuclearExplosion.STEAM_RADIUS);
        int n = Math.max(1, (int) Math.round(RUBBLE * f)), shards = (int) Math.round(SHARDS * f);
        var rnd = lv.random;
        Block block = BombRegistry.REACTOR_RUBBLE.get();
        double sv = RUBBLE_SV_H * strength(scale);
        List<DebrisFlightJob.Piece> out = new ArrayList<>(n + shards);
        for (int i = 0; i < n + shards; i++) {
            boolean lands = i < n;
            BlockState st = block.defaultBlockState().setValue(ReactorRubbleBlock.VARIANT, rnd.nextInt(ReactorRubbleBlock.VARIANTS))
                    .setValue(ReactorRubbleBlock.FULL, !lands);
            double a = rnd.nextDouble() * Math.PI * 2, far = rnd.nextDouble();
            double v = (lands ? 0.12 + far * far * 1.1 : 0.3 + far * 1.4) * f;
            double vy = (lands ? 0.5 + rnd.nextDouble() * 1.0 : 0.7 + rnd.nextDouble() * 1.2) * Math.max(f, 0.3);
            float size = lands ? 0.55f + rnd.nextFloat() * 0.45f : 0.18f + rnd.nextFloat() * 0.32f;
            double ox = (rnd.nextDouble() - 0.5) * 2 * f, oz = (rnd.nextDouble() - 0.5) * 2 * f;
            out.add(new DebrisFlightJob.Piece(st, core.x + ox, core.y + 0.5, core.z + oz,
                    Math.cos(a) * v, vy, Math.sin(a) * v, size, lands, lands ? sv : 0));
        }
        return out;
    }

    static BlockPos floor(ServerLevel lv, BlockPos core, int r) {
        BlockPos.MutableBlockPos p = core.mutable();
        for (int i = 0; i < r + DEPTH && p.getY() > lv.getMinBuildHeight(); i++) {
            BlockPos below = p.below();
            if (!lv.getBlockState(below).canBeReplaced()) return p.immutable();
            p.move(Direction.DOWN);
        }
        return null;
    }

    static void corium(ServerLevel lv, BlockPos foot, float scale) {
        double sv = CORIUM_SV_H * strength(scale);
        place(lv, foot, sv);
        if (lv.getBlockState(foot.above()).canBeReplaced()) place(lv, foot.above(), sv);
        var rnd = lv.random;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos q = foot.relative(d);
            if (rnd.nextFloat() < FLOW_CHANCE && lv.getBlockState(q).canBeReplaced() && !lv.getBlockState(q.below()).canBeReplaced())
                place(lv, q, sv);
        }
    }

    static int pile(ServerLevel lv, BlockPos foot, int r, float scale) {
        double f = Math.min(1.0, r / (double) com.sqc.nuclearsq.explosion.NuclearExplosion.STEAM_RADIUS);
        int radius = 2 + (int) Math.round(PILE_RADIUS * f), height = Math.max(1, (int) Math.round(PILE_HEIGHT * f));
        double sv = RUBBLE_SV_H * strength(scale);
        var rnd = lv.random;
        Block block = BombRegistry.REACTOR_RUBBLE.get();
        Block corium = BombRegistry.CORIUM.get();
        int placed = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > radius + 0.3) continue;
            int h = (int) Math.round(height * (1.0 - d / (radius + 0.5)) + rnd.nextDouble() * 1.2 - 0.4);
            if (h <= 0) continue;
            int top = foot.getY() + height + 2, bottom = foot.getY() - radius - 2;
            p.set(foot.getX() + dx, top, foot.getZ() + dz);
            while (p.getY() > bottom && lv.getBlockState(p).canBeReplaced()) p.move(Direction.DOWN);
            if (p.getY() <= bottom || lv.getBlockState(p).is(corium)) continue;
            for (int k = 1; k <= h; k++) {
                p.move(Direction.UP);
                if (!lv.getBlockState(p).canBeReplaced()) break;
                BlockState st = block.defaultBlockState().setValue(ReactorRubbleBlock.VARIANT, rnd.nextInt(ReactorRubbleBlock.VARIANTS))
                        .setValue(ReactorRubbleBlock.FULL, k < h);
                lv.setBlock(p, st, Block.UPDATE_CLIENTS);
                if (lv.getBlockEntity(p) instanceof WreckBlockEntity be) be.setSv(sv);
                placed++;
            }
        }
        return placed;
    }

    private static void place(ServerLevel lv, BlockPos p, double sv) {
        lv.setBlock(p, BombRegistry.CORIUM.get().defaultBlockState(), Block.UPDATE_ALL);
        if (lv.getBlockEntity(p) instanceof WreckBlockEntity be) be.setSv(sv);
    }
}
