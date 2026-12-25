package com.sqc.nuclearsq.gametest;

import java.util.UUID;
import java.util.function.Consumer;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.nanobot.NanoSwarmPayload;
import com.sqc.nuclearsq.nanobot.client.ClientSwarm;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class NanoMotionTests {
    private NanoMotionTests() {}

    private static void fill(GameTestHelper h, Block b, int x0, int y0, int z0, int x1, int y1, int z1) {
        for (BlockPos p : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) h.setBlock(p, b);
    }

    private static void drive(GameTestHelper h, String name, Vec3 from, BlockPos... targets) {
        ClientSwarm s = new ClientSwarm(UUID.nameUUIDFromBytes(name.getBytes()));
        Vec3 start = h.absoluteVec(from);
        StringBuilder out = new StringBuilder();
        s.update(new NanoSwarmPayload(s.owner, start, 1, new long[] {NanoSwarmPayload.NONE}, new int[] {-1}, 10), 0, 0);
        for (int t = 0; t < 20; t++) s.tickSim(h.getLevel(), start);
        boolean ok = true;
        Vec3 last = null;
        for (BlockPos rel : targets) {
            BlockPos goal = h.absolutePos(rel);
            int ticks = 0, faces = 0;
            double side = 0, up = 0, jump = 0;
            Vec3 n = s.normal(0), p = s.bot(0, 0, 1);
            int working = 0;
            for (; ticks < 400 && working < 5; ticks++) {
                s.update(new NanoSwarmPayload(s.owner, Vec3.atCenterOf(goal), 3, new long[] {goal.asLong()}, new int[] {0}, 10), 0, 0);
                s.tickSim(h.getLevel(), start);
                Vec3 q = s.bot(0, 0, 1);
                jump = Math.max(jump, q.distanceTo(p));
                if (!s.normal(0).equals(n)) {
                    faces++;
                    n = s.normal(0);
                } else if (n.y == 0) {
                    side += q.subtract(p).horizontalDistance();
                    up += Math.abs(q.y - p.y);
                }
                p = q;
                working = s.isWorking(0) ? working + 1 : 0;
            }
            out.append(String.format(java.util.Locale.ROOT, " [%s ticks=%d faces=%d side=%.1f up=%.1f jump=%.2f dist=%.1f]", rel.toShortString(), ticks, faces, side, up, jump, p.distanceTo(Vec3.atCenterOf(goal))));
            if (ticks >= 150 || faces > 6 || side > 1.2 + (last == null ? 0 : last.subtract(Vec3.atCenterOf(goal)).horizontalDistance())) ok = false;
            last = Vec3.atCenterOf(goal);
            h.getLevel().setBlockAndUpdate(goal, Blocks.AIR.defaultBlockState());
        }
        NuclearSQ.LOGGER.info("[nanobot-weg] {}{}", name, out);
        if (!ok) throw new GameTestAssertException(name + ":" + out);
    }

    private static void scene(GameTestHelper h, String name, Consumer<GameTestHelper> build, Vec3 from, BlockPos... targets) {
        build.accept(h);
        h.runAfterDelay(2, () -> {
            drive(h, name, from, targets);
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "nanobots_motion", timeoutTicks = 100)
    public static void climbsTrunkStraight(GameTestHelper h) {
        scene(h, "stamm", g -> fill(g, Blocks.OAK_LOG, 6, 4, 6, 6, 9, 6), new Vec3(1.5, 4, 1.5), new BlockPos(6, 9, 6), new BlockPos(6, 8, 6), new BlockPos(6, 7, 6));
    }

    @GameTest(template = "floor", batch = "nanobots_motion", timeoutTicks = 100)
    public static void climbsTrunkFromBelow(GameTestHelper h) {
        scene(h, "stamm_von_unten", g -> fill(g, Blocks.OAK_LOG, 6, 4, 6, 6, 9, 6), new Vec3(1.5, 4, 1.5), new BlockPos(6, 4, 6), new BlockPos(6, 5, 6), new BlockPos(6, 6, 6));
    }

    @GameTest(template = "floor", batch = "nanobots_motion", timeoutTicks = 100)
    public static void climbsWall(GameTestHelper h) {
        scene(h, "wand", g -> fill(g, Blocks.STONE, 1, 4, 7, 7, 9, 7), new Vec3(1.5, 4, 1.5), new BlockPos(6, 8, 7), new BlockPos(3, 7, 7));
    }

    @GameTest(template = "floor", batch = "nanobots_motion", timeoutTicks = 100)
    public static void crossesStep(GameTestHelper h) {
        scene(h, "stufe", g -> {
            fill(g, Blocks.STONE, 4, 4, 0, 4, 4, 8);
            g.setBlock(6, 4, 4, Blocks.STONE);
        }, new Vec3(1.5, 4, 4.5), new BlockPos(6, 4, 4));
    }

    @GameTest(template = "floor", batch = "nanobots_motion", timeoutTicks = 100)
    public static void findsTheRightTrunk(GameTestHelper h) {
        scene(h, "falsche_wand", g -> {
            fill(g, Blocks.STONE, 1, 4, 7, 2, 6, 7);
            fill(g, Blocks.OAK_LOG, 6, 4, 3, 6, 9, 3);
            fill(g, Blocks.OAK_LEAVES, 5, 8, 2, 7, 8, 4);
            g.setBlock(6, 8, 3, Blocks.OAK_LOG);
        }, new Vec3(2.5, 4, 5.5), new BlockPos(6, 7, 3));
    }

    @GameTest(template = "floor", batch = "nanobots_motion", timeoutTicks = 100)
    public static void climbsOverOverhang(GameTestHelper h) {
        scene(h, "ueberhang", g -> {
            fill(g, Blocks.STONE, 1, 4, 7, 7, 8, 7);
            fill(g, Blocks.STONE, 1, 7, 6, 7, 7, 6);
        }, new Vec3(4.5, 4, 2.5), new BlockPos(4, 8, 7));
    }

    @GameTest(template = "floor", batch = "nanobots_motion", timeoutTicks = 100)
    public static void crossesSlabs(GameTestHelper h) {
        scene(h, "halbstufen", g -> {
            fill(g, Blocks.STONE_SLAB, 3, 4, 0, 3, 4, 8);
            fill(g, Blocks.STONE, 4, 4, 0, 7, 4, 8);
            g.setBlock(6, 5, 4, Blocks.STONE);
        }, new Vec3(1.5, 4, 4.5), new BlockPos(6, 5, 4));
    }

    @GameTest(template = "floor", batch = "nanobots_motion", timeoutTicks = 100)
    public static void climbsThroughCrown(GameTestHelper h) {
        scene(h, "krone", g -> {
            fill(g, Blocks.OAK_LEAVES, 4, 7, 4, 8, 8, 8);
            fill(g, Blocks.OAK_LEAVES, 5, 9, 5, 7, 9, 7);
            fill(g, Blocks.OAK_LOG, 6, 4, 6, 6, 8, 6);
            fill(g, Blocks.AIR, 5, 7, 6, 5, 8, 6);
        }, new Vec3(1.5, 4, 1.5), new BlockPos(6, 8, 6), new BlockPos(6, 7, 6), new BlockPos(6, 6, 6), new BlockPos(6, 5, 6), new BlockPos(6, 4, 6));
    }
}
