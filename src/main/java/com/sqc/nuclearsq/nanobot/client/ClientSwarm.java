package com.sqc.nuclearsq.nanobot.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import javax.annotation.Nullable;

import org.joml.Quaternionf;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.nanobot.BotEntry;
import com.sqc.nuclearsq.nanobot.NanoSmooth;
import com.sqc.nuclearsq.nanobot.NanoSwarmPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ClientSwarm {

    private enum Mode { WANDER, EXPLORE, HUDDLE, FOLLOW, CIRCLE, CLEAN, WORK, STALK }

    private enum Loco { PAUSE, ORIENT, MOVE }

    private static final class Bot {
        Surface f = Surface.of(Direction.UP);
        double x, y, z;
        double wx, wy, wz, px, py, pz, kx, ky, kz;
        final Quaternionf q = new Quaternionf(), qp = new Quaternionf();
        double v;
        float heading, prevHeading;
        float u, uRate, beta, meta, amp, tap, groom, pitch, prevPitch, climb, clock, work;
        float animOffset, animRate = 1f;
        double jx, jz;
        Mode mode = Mode.WANDER;
        int modeLeft;
        Loco loco = Loco.PAUSE;
        boolean dash;
        int timer = 5, moveLeft, tapLeft, groomLeft, micro, orientMin, climbLeft, hidden;
        @Nullable SurfacePath path;
        int leg, planAt;
        boolean atBlock, cutOff;
        @Nullable BlockPos planned;
        String event = "";
        float eventClock;
        double climbTop;
        double segV;
        double tx, tz;
        boolean hasTarget;
        int follow = -1;
        float ringAngle, ringR, ringSpeed;
        int stuck;
        float pace, sprinty, nervous;
        @Nullable BlockPos target;
        int tProgress = -1, noTarget;
        float lastPlace = -1000, placedAt = -1000;
        int leaveDelay, enterT = -1;
        boolean entered;
        double enterDirX, enterDirZ;
        Vec3 enterStart;
    }

    public final UUID owner;
    private Vec3 toCenter;
    private final NanoSmooth.Follower cc = new NanoSmooth.Follower();
    private long lastPacket;
    private int state, lastState;
    private int pendingState;
    private long stateSince;
    private static final int MIN_DWELL = 8;
    private int jumps;
    boolean external;
    private long born = Long.MIN_VALUE;
    private final List<Bot> bots = new ArrayList<>();
    private final Random rnd;
    private long simTick;
    private volatile long visualFrame;
    private int invalidResets;
    private double speedFactor = 1.0;
    @Nullable private Vec3 ownerRef;
    private int leaveClock, nextEntry;
    private boolean finishing;
    private long finishingSince = -1;

    boolean leaving() {
        return state == 5;
    }

    boolean allEntered() {
        if (bots.isEmpty()) return false;
        for (Bot b : bots) if (!b.entered) return false;
        return true;
    }

    void finishing(long wallMs) {
        finishing = true;
        if (finishingSince < 0) finishingSince = wallMs;
    }

    boolean isFinishing() {
        return finishing;
    }

    public ClientSwarm(UUID owner) {
        this.owner = owner;
        this.rnd = new Random(owner.getLeastSignificantBits() ^ System.nanoTime());
    }

    public void update(NanoSwarmPayload p, long gameTime, long wallMs) {
        boolean firstPacket = toCenter == null;
        if (firstPacket) cc.snap(p.center());
        Vec3 shown = cc.pos();
        toCenter = p.center();
        lastPacket = wallMs;
        pendingState = p.state();
        if (firstPacket) {
            state = lastState = pendingState;
            stateSince = simTick;
        }
        speedFactor = Math.max(0.1, p.speed() / 10.0);
        if (born == Long.MIN_VALUE) born = gameTime;
        int n = p.count();
        while (bots.size() < n) {
            Bot b = new Bot();
            b.x = b.wx = b.px = shown.x + (rnd.nextDouble() - 0.5) * 0.2;
            b.z = b.wz = b.pz = shown.z + (rnd.nextDouble() - 0.5) * 0.2;
            b.y = b.wy = b.py = shown.y;
            b.heading = b.prevHeading = rnd.nextFloat() * Mth.TWO_PI;
            b.u = rnd.nextFloat() * Mth.TWO_PI;
            b.animOffset = rnd.nextFloat() * 100f;
            b.animRate = 0.9f + rnd.nextFloat() * 0.2f;
            b.beta = SpiderModel.DUTY_SLOW;
            b.pace = 0.75f + rnd.nextFloat() * 0.5f;
            b.sprinty = rnd.nextFloat();
            b.nervous = rnd.nextFloat();
            bots.add(b);
        }
        while (bots.size() > n) bots.remove(bots.size() - 1);
        for (int i = 0; i < n; i++) {
            Bot b = bots.get(i);
            BlockPos nt = p.targets()[i] == NanoSwarmPayload.NONE ? null : BlockPos.of(p.targets()[i]);
            if (nt == null && b.target != null && p.state() == 3 && ++b.noTarget < 6) continue;
            b.noTarget = 0;
            b.target = nt;
            b.tProgress = p.progress()[i];
        }
    }

    public void tickSim(Level level, @Nullable Vec3 ownerPoint) {
        if (toCenter == null || bots.isEmpty()) return;
        simTick++;
        ownerRef = ownerPoint;
        cc.step(toCenter, 3.5);
        Vec3 anchor = cc.pos();
        if (pendingState != state && (pendingState == 5 || simTick - stateSince >= MIN_DWELL)) {
            state = pendingState;
            stateSince = simTick;
        }
        double base = Math.min(NuclearConfig.value(NuclearConfig.NANOBOT_BOT_SPEED) * speedFactor, 0.2);
        double catchUp = Math.min(Math.max(NuclearConfig.value(NuclearConfig.NANOBOT_SWARM_SPEED) * speedFactor * 1.4, base * 3.0), 1.2);
        boolean stateChanged = state != lastState;
        if (stateChanged && NuclearClientConfig.SPEC.isLoaded() && NuclearClientConfig.DEBUG_BOT.get()) {
            NuclearSQ.LOGGER.info("[nanobots-debug] schwarm zustandswechsel {} -> {} (Modi aller Bots werden neu gewaehlt)", lastState, state);
        }
        lastState = state;
        net.minecraft.world.entity.player.Player leavePlayer = null;
        if (state == 5) {
            var mc = net.minecraft.client.Minecraft.getInstance();
            leavePlayer = mc.level == null ? null : mc.level.getPlayerByUUID(owner);
            if (stateChanged) startLeave(leavePlayer);
            leaveClock++;
        }
        for (int i = 0; i < bots.size(); i++) {
            Bot b = bots.get(i);
            b.px = b.wx;
            b.py = b.wy;
            b.pz = b.wz;
            b.prevHeading = b.heading;
            b.prevPitch = b.pitch;
            b.qp.set(b.q);
            if (stateChanged || (state == 3 && (b.target != null) != (b.mode == Mode.WORK))) b.modeLeft = 0;
            if (--b.modeLeft <= 0) pickMode(b, i, anchor);
            Vec3 a = state == 5 && ownerPoint != null ? ownerPoint : anchor;
            if (state == 5 && leavePlayer != null) leaveBot(level, b, i, base, catchUp, leavePlayer);
            else step(level, b, i, a, base, catchUp);
            Vec3 w = b.f.toWorld(b.x + b.jx, b.y, b.z + b.jz);
            b.kx *= 0.62;
            b.ky *= 0.62;
            b.kz *= 0.62;
            b.wx = w.x + b.kx;
            b.wy = w.y + b.ky;
            b.wz = w.z + b.kz;
            b.q.slerp(b.f.quat, 0.34f);
            double jump = Math.sqrt((b.wx - b.px) * (b.wx - b.px) + (b.wy - b.py) * (b.wy - b.py) + (b.wz - b.pz) * (b.wz - b.pz));
            if (jump > 0.6) {
                jumps++;
                if (NuclearClientConfig.SPEC.isLoaded() && NuclearClientConfig.DEBUG_BOT.get()) {
                    NuclearSQ.LOGGER.info("[nanobots-debug] SPRUNG bot {}: {} Block in einem Tick (zustand {} modus {} flaeche {}), letztes Ereignis '{}' vor {} Ticks",
                            i, String.format("%.2f", jump), state, b.mode, b.f.n, b.event, (int) (b.clock - b.eventClock));
                }
            }
        }
    }

    private void pickMode(Bot b, int i, Vec3 anchor) {
        int[] w;
        switch (state) {
            case 3 -> w = b.target != null ? new int[] {0, 0, 0, 0, 0, 0, 100, 0} : new int[] {60, 0, 40, 0, 0, 0, 0, 0};
            case 2, 4 -> w = new int[] {35, 0, 20, 35, 0, 0, 0, 0};
            case 5 -> w = new int[] {0, 0, 60, 40, 0, 0, 0, 0};
            default -> w = new int[] {25, 12, 10, 12, 8, 3, 0, 18};
        }
        int total = 0;
        for (int v : w) total += v;
        int r = rnd.nextInt(Math.max(1, total));
        int idx = 0;
        for (; idx < w.length - 1; idx++) {
            if (r < w[idx]) break;
            r -= w[idx];
        }
        Mode m = Mode.values()[idx];
        if (m == Mode.FOLLOW && bots.size() < 2) m = Mode.WANDER;
        b.mode = m;
        b.modeLeft = m == Mode.CLEAN ? 25 + rnd.nextInt(35) : 50 + rnd.nextInt(120);
        b.hasTarget = false;
        switch (m) {
            case FOLLOW -> {
                List<Integer> leaders = new ArrayList<>();
                for (int j = 0; j < bots.size(); j++) {
                    Bot o = bots.get(j);
                    if (j != i && (o.mode == Mode.EXPLORE || (o.loco == Loco.MOVE && o.dash))) leaders.add(j);
                }
                if (!leaders.isEmpty()) {
                    b.follow = leaders.get(rnd.nextInt(leaders.size()));
                    b.modeLeft = 30 + rnd.nextInt(40);
                } else {
                    do {
                        b.follow = rnd.nextInt(bots.size());
                    } while (b.follow == i);
                }
            }
            case CIRCLE -> {
                Vec3 la = b.f.toLocal(anchor);
                b.ringAngle = (float) Math.atan2(b.z - la.z, b.x - la.x);
                b.ringR = 0.8f + rnd.nextFloat() * 0.7f;
                b.ringSpeed = (rnd.nextBoolean() ? 1 : -1) * (0.015f + rnd.nextFloat() * 0.02f);
            }
            case CLEAN -> {
                b.groomLeft = b.modeLeft;
                b.loco = Loco.PAUSE;
                b.timer = b.modeLeft;
                b.v = 0;
            }
            default -> {}
        }
    }

    private void startLeave(@Nullable net.minecraft.world.entity.player.Player p) {
        leaveClock = 0;
        nextEntry = 0;
        Vec3 feet = p == null ? new Vec3(0, 0, 0) : p.position();
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < bots.size(); i++) order.add(i);
        order.sort(java.util.Comparator.comparingDouble(i -> new Vec3(bots.get(i).wx, bots.get(i).wy, bots.get(i).wz).distanceToSqr(feet)));
        int stagger = NuclearConfig.value(NuclearConfig.NANOBOT_ENTRY_STAGGER);
        for (int r = 0; r < order.size(); r++) {
            Bot b = bots.get(order.get(r));
            b.leaveDelay = r * stagger;
            b.enterT = -1;
            b.entered = false;
        }
    }

    private void leaveBot(Level level, Bot b, int i, double base, double catchUp, net.minecraft.world.entity.player.Player p) {
        if (b.entered) return;
        Vec3 feet = p.position();
        if (b.enterT >= 0) {
            enterStep(b, p, feet);
            return;
        }
        double ang = i * 2.399963;
        Vec3 slot = feet.add(Math.cos(ang) * 0.75, 0, Math.sin(ang) * 0.75);
        double dx = b.wx - feet.x, dz = b.wz - feet.z, horiz = Math.sqrt(dx * dx + dz * dz);
        double boost = horiz > 48 ? 3.0 : 1.0;
        step(level, b, i, slot, base * boost, catchUp * boost);
        if (leaveClock >= b.leaveDelay && simTick >= nextEntry && horiz < 1.6 && (Math.abs(b.wy - feet.y) < 1.5 || b.path == null && !p.onGround()) && b.f.isFloor()) {
            b.enterT = 0;
            nextEntry = (int) simTick + NuclearConfig.value(NuclearConfig.NANOBOT_ENTRY_STAGGER);
            b.enterStart = new Vec3(b.wx, b.wy, b.wz);
            if (horiz > 1e-3) {
                b.enterDirX = dx / horiz;
                b.enterDirZ = dz / horiz;
            } else {
                b.enterDirX = Math.cos(ang);
                b.enterDirZ = Math.sin(ang);
            }
        }
    }

    private void enterStep(Bot b, net.minecraft.world.entity.player.Player p, Vec3 feet) {
        b.enterT++;
        Vec3 arm = BotEntry.armPoint(feet, p.yBodyRot, p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
        Vec3 w = BotEntry.position(Math.min(b.enterT, BotEntry.TOTAL), b.enterStart, feet, b.enterDirX, b.enterDirZ, arm);
        b.f = b.enterT > BotEntry.APPROACH ? Surface.of(Direction.getNearest(b.enterDirX, 0, b.enterDirZ)) : b.f;
        Vec3 loc = b.f.toLocal(w);
        b.x = loc.x;
        b.y = loc.y;
        b.z = loc.z;
        b.jx = b.jz = 0;
        b.kx = b.ky = b.kz = 0;
        b.climb = b.enterT > BotEntry.APPROACH ? 1f : b.climb;
        b.amp = 1f;
        b.uRate = 0.5f;
        b.u += b.uRate;
        if (b.enterT >= BotEntry.TOTAL) b.entered = true;
    }

    private void pickTarget(Level level, Bot b, int i, Vec3 la) {
        switch (b.mode) {
            case CIRCLE -> {
                b.ringAngle += b.ringSpeed;
                b.tx = la.x + Math.cos(b.ringAngle) * b.ringR;
                b.tz = la.z + Math.sin(b.ringAngle) * b.ringR;
                b.hasTarget = true;
            }
            case FOLLOW -> {
                if (b.follow >= 0 && b.follow < bots.size()) {
                    Bot o = bots.get(b.follow);
                    Vec3 behind = b.f.toLocal(new Vec3(o.wx, o.wy, o.wz).subtract(o.f.heading(o.heading).scale(0.12)));
                    b.tx = behind.x;
                    b.tz = behind.z;
                    b.hasTarget = true;
                }
            }
            case CLEAN, WORK -> {}
            default -> {
                int tries = b.mode == Mode.WANDER && rnd.nextFloat() < 0.4f ? 5 : 1;
                boolean idleAtWork = state == 3 && b.target == null;
                if (idleAtWork) tries = 6;
                for (int k = 0; k < tries; k++) {
                    double ang = rnd.nextDouble() * Mth.TWO_PI, rad;
                    switch (b.mode) {
                        case EXPLORE -> rad = 2.2 + rnd.nextDouble() * 2.2;
                        case HUDDLE -> rad = rnd.nextDouble() * 0.3;
                        case STALK -> rad = 0.6 + rnd.nextDouble() * 1.4;
                        default -> rad = 0.3 + rnd.nextDouble() * (state == 1 ? 1.6 : 0.9);
                    }
                    if (idleAtWork) rad = 1.8 + rnd.nextDouble() * 1.4;
                    b.tx = la.x + Math.cos(ang) * rad;
                    b.tz = la.z + Math.sin(ang) * rad;
                    b.hasTarget = true;
                    if (idleAtWork) {
                        if (!nearOtherTarget(b, i)) break;
                        continue;
                    }
                    if (tries == 1 || nearWall(level, b, b.tx, b.tz)) break;
                }
            }
        }
    }

    private boolean nearOtherTarget(Bot b, int i) {
        Vec3 w = b.f.toWorld(b.tx, b.y, b.tz);
        for (int j = 0; j < bots.size(); j++) {
            BlockPos t = bots.get(j).target;
            if (j != i && t != null && Vec3.atCenterOf(t).distanceToSqr(w) < 1.6 * 1.6) return true;
        }
        return false;
    }

    private static double lift() {
        return -SpiderModel.FOOT_Y * SpiderModel.scale() + 0.003;
    }

    private static AABB boxAt(Surface f, double x, double y, double z) {
        double sc = SpiderModel.scale();
        return f.box(x, y, z, 0.12 * sc, SpiderModel.FOOT_Y * sc + 0.002, 0.07 * sc);
    }

    private static AABB boxOf(Bot b) {
        return boxAt(b.f, b.x, b.y, b.z);
    }

    private static Vec3 collide(Level level, Surface f, AABB box, Vec3 localMove) {
        Vec3 w = f.toWorld(localMove.x, localMove.y, localMove.z);
        return f.toLocal(Entity.collideBoundingBox(null, w, box, level, List.of()));
    }

    private static boolean collides(Level level, AABB box) {
        for (var shape : level.getBlockCollisions(null, box)) {
            if (shape != null) return true;
        }
        return false;
    }

    private static void settle(Level level, Bot b) {
        for (int k = 1; k <= 14; k++) {
            double d = 0.02 * k;
            double[][] offs = {{0, d, 0}, {0, 0, d}, {0, d, d}, {d, 0, 0}, {-d, 0, 0}, {0, 0, -d}, {d, d, 0}, {-d, d, 0}, {0, d, -d}};
            for (double[] o : offs) {
                if (!collides(level, boxAt(b.f, b.x + o[0], b.y + o[1], b.z + o[2]))) {
                    b.x += o[0];
                    b.y += o[1];
                    b.z += o[2];
                    return;
                }
            }
        }
    }

    private static double surfaceLy(Level level, Surface f, double lx, double ly, double lz) {
        Vec3 w = f.toWorld(lx, ly, lz);
        Direction.Axis axis = f.n.getAxis();
        int s = f.sign();
        double[] c = {w.x, w.y, w.z};
        int ai = axis.ordinal();
        int idx = Mth.floor(c[ai]);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int k = 0; k <= 40; k++) {
            int cell = idx - s * k;
            m.set(ai == 0 ? cell : Mth.floor(c[0]), ai == 1 ? cell : Mth.floor(c[1]), ai == 2 ? cell : Mth.floor(c[2]));
            if (!level.hasChunkAt(m)) return Double.NaN;
            var shape = level.getBlockState(m).getCollisionShape(level, m);
            if (!shape.isEmpty()) {
                double surf = cell + (s > 0 ? shape.max(axis) : shape.min(axis));
                return s * surf + lift();
            }
        }
        return Double.NaN;
    }

    private static float turned(double rad) {
        return Mth.wrapDegrees((float) rad * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
    }

    private static void turn(Bot b, Surface nf) {
        Surface old = b.f;
        if (nf == old) return;
        Vec3 fw = old.heading(b.heading), up = Vec3.atLowerCornerOf(old.n.getNormal()), n = Vec3.atLowerCornerOf(nf.n.getNormal());
        Vec3 dir = nf.n == old.n.getOpposite() ? fw : fw.subtract(n.scale(fw.dot(n))).subtract(up.scale(fw.dot(n)));
        float delta = turned(nf.headingOf(dir) - b.heading);
        b.heading += delta;
        b.prevHeading += delta;
        b.q.rotateY(-delta);
        b.qp.rotateY(-delta);
        Vec3 w = nf.toLocal(old.toWorld(b.x, b.y, b.z));
        b.f = nf;
        b.x = w.x;
        b.y = w.y;
        b.z = w.z;
        b.hasTarget = false;
        b.climbLeft = 0;
        b.stuck = 0;
    }

    private static void slide(Bot b, Vec3 local) {
        Vec3 d = b.f.toWorld(b.x - local.x, b.y - local.y, b.z - local.z);
        b.kx += d.x;
        b.ky += d.y;
        b.kz += d.z;
        b.x = local.x;
        b.y = local.y;
        b.z = local.z;
    }

    private Vec3 lane(int i) {
        if (bots.size() < 2) return Vec3.ZERO;
        return new Vec3(((i * 0.62 + 0.2) % 1 - 0.5) * 0.4, ((i * 0.38 + 0.5) % 1 - 0.5) * 0.4, ((i * 0.79 + 0.7) % 1 - 0.5) * 0.4);
    }

    private static Vec3 body(Bot b) {
        return b.f.toWorld(b.x, b.y - lift() + 0.3, b.z);
    }

    private static SurfacePath.Node standing(Bot b) {
        return new SurfacePath.Node(BlockPos.containing(body(b)), b.f.n);
    }

    private void cling(Level level, Bot b) {
        Vec3 at = b.f.toWorld(b.x, b.y, b.z);
        SurfacePath.Node n = SurfacePath.nearest(level, at, 1.5, b.target == null ? null : Vec3.atCenterOf(b.target));
        if (n == null) {
            note(b, "fall");
            turn(b, Surface.of(Direction.UP));
            return;
        }
        note(b, "umgreifen");
        turn(b, Surface.of(n.n()));
        Vec3 c = b.f.toLocal(Vec3.atCenterOf(n.cell()));
        slide(b, new Vec3(Mth.clamp(b.x, c.x - 0.3, c.x + 0.3), SurfacePath.top(level, n) + lift(), Mth.clamp(b.z, c.z - 0.3, c.z + 0.3)));
    }

    private void plan(Level level, Bot b, int i, Vec3 anchorW) {
        boolean job = b.target != null && (state == 2 || state == 3);
        if (b.path != null) {
            for (int k = b.leg; k < Math.min(b.leg + 3, b.path.points.size()); k++) {
                if (!SurfacePath.holds(level, b.path.nodes.get(b.path.points.get(k).node()))) {
                    b.path = null;
                    b.planAt = 0;
                    break;
                }
            }
        }
        SurfacePath.Node here = standing(b);
        boolean held = SurfacePath.holds(level, here);
        if (b.path == null && !b.f.isFloor() && !held) {
            cling(level, b);
            here = standing(b);
            held = SurfacePath.holds(level, here);
        }
        b.atBlock = job && held && here.cell().relative(b.f.n.getOpposite()).equals(b.target);
        BlockPos goal = job ? b.target : null;
        if (!job && state != 3) {
            Vec3 spot = state == 5 ? anchorW : anchorW.add(Math.cos(i * 2.4) * 0.6, 0, Math.sin(i * 2.4) * 0.6);
            double far = Math.hypot(b.wx - anchorW.x, b.wz - anchorW.z);
            BlockPos floor = SurfacePath.floorBelow(level, spot);
            if (floor != null && (b.path != null || !b.f.isFloor() || far > (state == 1 ? 3.4 : state == 5 ? 0.5 : 1.7) || Math.abs(floor.getY() - here.cell().getY()) > 1)) goal = floor;
        }
        if (goal == null || b.atBlock && b.path == null) {
            if (goal == null) b.path = null;
            b.planned = goal;
            b.cutOff = false;
            return;
        }
        boolean fresh = b.planned == null || (job ? !goal.equals(b.planned) : goal.distSqr(b.planned) > 1);
        if (fresh && job) b.planAt = 0;
        if (b.clock < b.planAt || !fresh && b.path != null && b.path.reached && b.clock < b.planAt + 20) return;
        if (!held) {
            if (b.path != null || surfaceLy(level, b.f, b.x, b.y, b.z) < b.y - 0.3) return;
            here = SurfacePath.nearest(level, b.f.toWorld(b.x, b.y, b.z), 1.5, null);
            if (here == null) return;
        }
        b.planned = goal;
        b.path = SurfacePath.find(level, here, goal, job, lane(i), lift(), 0.12 * SpiderModel.scale() + 0.02);
        b.cutOff = b.path == null || !b.path.reached;
        b.leg = 0;
        b.planAt = (int) b.clock + (b.cutOff ? 30 : 5);
    }

    private void follow(Bot b, double base, double catchUp) {
        List<SurfacePath.Point> pts = b.path.points;
        SurfacePath.Point p = pts.get(b.leg);
        turn(b, p.f());
        Vec3 d = p.at().subtract(b.x, b.y, b.z);
        double left = d.length() + b.path.rest[b.leg];
        double align = 1;
        if (d.horizontalDistance() > 0.03) {
            float diff = turned(Math.atan2(d.x, d.z) - b.heading);
            b.heading += Mth.clamp(diff, -0.3f, 0.3f);
            align = Math.pow(Math.max(0, Math.cos(turned(Math.atan2(d.x, d.z) - b.heading))), 2);
        }
        double want = Mth.clamp(base * b.pace + left * 0.1, base, b.f.isFloor() ? catchUp : Math.min(catchUp, Math.max(0.28, base * 2))) * align;
        b.v += (want - b.v) * 0.35;
        double go = b.v;
        while (go > 0) {
            p = pts.get(b.leg);
            if (p.f() != b.f) {
                turn(b, p.f());
                slide(b, p.at());
            }
            d = p.at().subtract(b.x, b.y, b.z);
            double len = d.length(), part = len <= go ? 1 : go / len;
            b.x += d.x * part;
            b.y += d.y * part;
            b.z += d.z * part;
            go -= len;
            if (part < 1) break;
            if (++b.leg >= pts.size()) {
                b.path = null;
                break;
            }
        }
        b.loco = Loco.PAUSE;
        b.timer = 4;
        b.dash = false;
        b.groomLeft = b.tapLeft = 0;
        b.hasTarget = false;
    }

    private void note(Bot b, String what) {
        b.event = what;
        b.eventClock = b.clock;
        if (NuclearClientConfig.SPEC.isLoaded() && NuclearClientConfig.DEBUG_BOT.get()) {
            NuclearSQ.LOGGER.info("[nanobots-debug] bot {} t{} zustand {} modus {}: {}", bots.indexOf(b), b.clock, state, b.mode, what);
        }
    }

    private void place(Level level, Bot b, Vec3 w) {
        b.lastPlace = b.clock;
        b.placedAt = b.clock;
        note(b, "rueckstellung");
        b.f = Surface.of(Direction.UP);
        double sy = surfaceLy(level, b.f, w.x, w.y, w.z);
        b.x = w.x;
        b.z = w.z;
        b.y = Double.isNaN(sy) ? w.y : sy;
        b.v = 0;
        b.hasTarget = false;
        b.path = null;
        b.planAt = 0;
        b.climbLeft = 0;
        b.stuck = 0;
        b.kx = b.ky = b.kz = 0;
        b.q.set(b.f.quat);
        b.qp.set(b.f.quat);
    }

    private static boolean nearWall(Level level, Bot b, double tx, double tz) {
        double r = 0.3 + 0.08 * SpiderModel.scale();
        for (int k = 0; k < 4; k++) {
            Vec3 w = b.f.toWorld(tx + Math.sin(k * Math.PI / 2) * r, b.y, tz + Math.cos(k * Math.PI / 2) * r);
            BlockPos p = BlockPos.containing(w);
            if (level.hasChunkAt(p) && level.getBlockState(p).canOcclude()) return true;
        }
        return false;
    }

    private void step(Level level, Bot b, int i, Vec3 anchorW, double base, double catchUp) {
        b.clock++;
        double kk = SpiderModel.scale() / 0.45;
        double sc = SpiderModel.scale();
        if (state != 5 && new Vec3(b.wx, b.wy, b.wz).distanceToSqr(anchorW) > 16 * 16 && b.clock - b.lastPlace > 100) {
            place(level, b, anchorW.add((rnd.nextDouble() - 0.5), 0, (rnd.nextDouble() - 0.5)));
        }
        plan(level, b, i, anchorW);
        boolean walk = b.path != null;
        double y0 = b.y;
        Surface before = b.f;
        if (walk) follow(b, base, catchUp);
        else if (b.f.isFloor() && b.mode != Mode.WORK) roam(level, b, i, b.f.toLocal(anchorW), base);
        else {
            b.v *= 0.5;
            b.loco = Loco.PAUSE;
        }
        Surface f = b.f;

        Vec3 wc = f.toWorld(b.x, b.y, b.z);
        BlockPos cp = BlockPos.containing(wc);
        if (!Double.isFinite(wc.x + wc.y + wc.z)) {
            invalidResets++;
            place(level, b, anchorW);
        } else if (!walk && level.hasChunkAt(cp) && level.getBlockState(cp).isSolidRender(level, cp)) {
            if (++b.hidden > 12 && b.clock - b.lastPlace > 100) {
                Vec3 ref = ownerRef != null ? ownerRef : anchorW;
                place(level, b, new Vec3(ref.x + (rnd.nextDouble() - 0.5) * 0.6, ref.y, ref.z + (rnd.nextDouble() - 0.5) * 0.6));
                b.hidden = 0;
            }
        } else {
            b.hidden = 0;
        }
        if (!walk && collides(level, boxOf(b))) {
            if (++b.stuck > 30 && b.clock - b.lastPlace > 100) {
                Vec3 ref = ownerRef != null ? ownerRef : anchorW;
                place(level, b, new Vec3(ref.x + (rnd.nextDouble() - 0.5) * 0.6, ref.y, ref.z + (rnd.nextDouble() - 0.5) * 0.6));
            }
        } else {
            b.stuck = 0;
        }
        f = b.f;

        boolean idle = b.v < base * 0.08;
        if (b.work > 0.5f) {
            b.jx = (rnd.nextDouble() - 0.5) * 0.008 * kk;
            b.jz = (rnd.nextDouble() - 0.5) * 0.008 * kk;
        } else if (idle && b.loco != Loco.ORIENT && rnd.nextFloat() < 0.1f + 0.2f * b.nervous) {
            b.jx = (rnd.nextDouble() - 0.5) * 0.005;
            b.jz = (rnd.nextDouble() - 0.5) * 0.005;
            if (b.mode == Mode.CLEAN || b.mode == Mode.WORK) b.heading += (rnd.nextFloat() - 0.5f) * 0.3f;
        } else {
            b.jx *= 0.5;
            b.jz *= 0.5;
        }
        if (!walk && b.mode == Mode.WORK && b.loco == Loco.PAUSE) {
            Vec3 lc = f.toLocal(b.target == null ? anchorW : Vec3.atCenterOf(b.target));
            b.heading += Mth.wrapDegrees((float) (Math.atan2(lc.x - b.x, lc.z - b.z) - b.heading) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * (0.15f + 0.25f * b.work);
        }

        if (!walk) {
            double gy = surfaceLy(level, f, b.x, b.y, b.z);
            if (Double.isNaN(gy)) gy = b.y;
            double climbLim = 0.12;
            if (b.climbLeft > 0) {
                gy = Math.max(gy, b.climbTop);
                climbLim = Math.max(climbLim, Math.max(0.04, base * 2.0));
                if (b.y >= b.climbTop - 0.02) b.climbLeft = 0;
                else b.climbLeft--;
            }
            double dyWant = Mth.clamp(gy - b.y, -0.3, climbLim);
            b.y += collide(level, f, boxOf(b), new Vec3(0, dyWant, 0)).y;
        }
        double dy = b.f == before ? b.y - y0 : 0;
        float targetPitch = dy > 0.01 ? (float) Mth.clamp(Math.atan2(dy, Math.max(b.v, 0.02)), 0.0, 1.4) : 0f;
        b.pitch += (targetPitch - b.pitch) * 0.2f;
        float climbT = f.isFloor() ? (b.pitch > 0.3f ? 1f : 0f) : 0.7f;
        b.climb += (climbT - b.climb) * 0.2f;

        float sn = (float) Mth.clamp(b.v / (base * 5.0), 0.0, 1.0);
        b.beta = SpiderModel.duty(sn);
        double rate = Mth.clamp(Math.PI * b.beta * b.v / (SpiderModel.STRIDE * SpiderModel.scale()), 0.3, 6.0);
        b.meta = Mth.clamp((sn - 0.5f) * 2f, 0f, 1f);
        boolean walking = b.v > base * 0.1;
        if (b.loco == Loco.ORIENT) rate = 1.5;
        if (walking || b.loco == Loco.ORIENT) b.u += (float) rate;
        b.uRate = walking || b.loco == Loco.ORIENT ? (float) rate : 0f;
        float targetAmp = walking ? 1f : b.loco == Loco.ORIENT ? 0.6f : 0f;
        b.amp += (targetAmp - b.amp) * 0.4f;
        boolean paused = b.loco == Loco.PAUSE;
        b.work += (((b.atBlock || b.cutOff && b.target != null && b.target.distSqr(BlockPos.containing(b.wx, b.wy, b.wz)) <= 9) && b.v < base * 0.2 ? 1f : 0f) - b.work) * 0.25f;
        b.tap += ((paused && b.tapLeft > 0 ? 1f : 0f) - b.tap) * 0.3f;
        b.groom += ((paused && b.groomLeft > 0 ? 1f : 0f) - b.groom) * 0.2f;
    }

    private void roam(Level level, Bot b, int i, Vec3 la, double base) {
        Surface f = b.f;
        double kk = SpiderModel.scale() / 0.45, sc = SpiderModel.scale();
        if (collides(level, boxOf(b))) settle(level, b);
        if (b.mode == Mode.CIRCLE || b.mode == Mode.FOLLOW) pickTarget(level, b, i, la);
        switch (b.loco) {
            case PAUSE -> {
                b.v *= 0.5;
                if (b.tapLeft > 0) b.tapLeft--;
                if (b.groomLeft > 0) b.groomLeft--;
                if (--b.timer <= 0) {
                    if (b.mode == Mode.CLEAN) {
                        b.modeLeft = 0;
                    } else {
                        if (!b.hasTarget) pickTarget(level, b, i, la);
                        beginMove(level, b, i, la, base);
                    }
                }
            }
            case ORIENT -> {
                double diff = Mth.wrapDegrees((float) (Math.atan2(b.tx - b.x, b.tz - b.z) - b.heading) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                b.heading += Mth.clamp(diff, -0.2, 0.2);
                b.v *= 0.5;
                if (b.orientMin > 0) b.orientMin--;
                if (Math.abs(diff) < 0.2 && b.orientMin <= 0) b.loco = Loco.MOVE;
            }
            default -> {
                double dx = b.tx - b.x, dz = b.tz - b.z;
                double dist = Math.sqrt(dx * dx + dz * dz);
                double want = Math.atan2(dx, dz);
                double diff = Mth.wrapDegrees((float) (want - b.heading) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                double maxTurn = b.dash ? 0.054 : 0.12;
                for (int j = 0; j < bots.size(); j++) {
                    if (j == i) continue;
                    Bot o = bots.get(j);
                    Vec3 rel3 = f.toLocal(new Vec3(o.wx - b.wx, o.wy - b.wy, o.wz - b.wz));
                    double ox = rel3.x, oz = rel3.z;
                    double d = Math.sqrt(ox * ox + oz * oz);
                    if (d > 1e-6 && d < 0.22 * kk && Math.abs(rel3.y) < 0.2) {
                        double rel = Mth.wrapDegrees((float) (Math.atan2(ox, oz) - b.heading) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                        if (Math.abs(rel) < 1.0) b.heading -= (float) (Math.copySign(0.12 * (1 - d / (0.22 * kk)), rel));
                    }
                }
                b.heading += (float) Mth.clamp(diff, -maxTurn, maxTurn);
                double rest = Mth.wrapDegrees((float) (want - b.heading) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
                double align = Math.pow(Math.max(0.0, Math.cos(rest)), 2);
                double spd = b.segV * align;
                if (!b.dash) {
                    spd *= 1.0 + 0.35 * Math.sin(simTick * 0.37 + i * 1.9);
                    if (b.micro > 0) {
                        b.micro--;
                        spd = 0;
                    } else if (rnd.nextFloat() < 0.025f) {
                        b.micro = 3 + rnd.nextInt(5);
                    }
                }
                boolean ring = b.mode == Mode.CIRCLE || b.mode == Mode.FOLLOW;
                if (!ring && dist < 0.25) spd *= Math.max(0.35, dist / 0.25);
                b.v += (spd - b.v) * (b.dash ? 0.6 : 0.35);
                if (--b.moveLeft <= 0 || (dist < 0.05 && !ring)) halt(b);
            }
        }

        double sepX = 0, sepZ = 0;
        for (int j = 0; j < bots.size(); j++) {
            if (j == i) continue;
            Bot o = bots.get(j);
            Vec3 rel3 = f.toLocal(new Vec3(b.wx - o.wx, b.wy - o.wy, b.wz - o.wz));
            double ox = rel3.x, oz = rel3.z;
            double d2 = ox * ox + oz * oz;
            if (d2 < 0.0324 * kk * kk && d2 > 1e-8 && Math.abs(rel3.y) < 0.2) {
                double d = Math.sqrt(d2);
                double fo = (0.18 * kk - d) / (0.18 * kk);
                sepX += ox / d * fo;
                sepZ += oz / d * fo;
            }
        }
        double mx = Math.sin(b.heading) * b.v + sepX * base * 0.5;
        double mz = Math.cos(b.heading) * b.v + sepZ * base * 0.5;
        Vec3 real = collide(level, f, boxOf(b), new Vec3(mx, 0, mz));
        double want = Math.sqrt(mx * mx + mz * mz), got = Math.sqrt(real.x * real.x + real.z * real.z);
        b.x += real.x;
        b.z += real.z;
        if (want > 1e-4 && got < want * 0.4) {
            double half = 0.12 * sc + 0.05;
            double ax = b.x + mx / want * half, az = b.z + mz / want * half;
            double step = surfaceLy(level, f, ax, b.y, az);
            if (!Double.isNaN(step) && step > b.y && step - b.y <= 0.7) {
                b.climbTop = step;
                b.climbLeft = 20;
                note(b, "stufe");
            } else {
                b.heading += 1.4f;
                b.hasTarget = false;
                note(b, "hindernis: abgedreht");
                if (b.loco == Loco.MOVE) halt(b);
            }
        }
        for (int j = 0; j < i; j++) {
            Bot o = bots.get(j);
            if (o.path != null) continue;
            Vec3 rel3 = f.toLocal(new Vec3(b.wx - o.wx, b.wy - o.wy, b.wz - o.wz));
            double ox = rel3.x, oz = rel3.z;
            double d = Math.sqrt(ox * ox + oz * oz);
            if (d > 1e-6 && d < 0.09 * kk && Math.abs(rel3.y) < 0.2) {
                double push = (0.09 * kk - d) / 2;
                Vec3 pb = collide(level, f, boxOf(b), new Vec3(ox / d * push, 0, oz / d * push));
                b.x += pb.x;
                b.z += pb.z;
                Surface fo = o.f;
                Vec3 lo = fo.toLocal(f.toWorld(-ox / d * push, 0, -oz / d * push));
                Vec3 po = collide(level, fo, boxOf(o), new Vec3(lo.x, 0, lo.z));
                o.x += po.x;
                o.z += po.z;
            }
        }
    }

    private void beginMove(Level level, Bot b, int i, Vec3 la, double base) {
        double dashP = switch (b.mode) {
            case EXPLORE -> 0.85;
            case STALK -> 0.15;
            case WANDER -> 0.25;
            case FOLLOW -> 0.3;
            case HUDDLE -> 0.1;
            default -> 0.0;
        };
        dashP *= (0.6 + 0.8 * b.sprinty) * 1.6;
        boolean dash = rnd.nextDouble() < dashP;
        if (state == 2 || state == 4 || state == 5) dash = dash || rnd.nextFloat() < 0.35f;
        b.dash = dash;
        if (dash) {
            b.segV = base * (3.0 + 3.0 * rnd.nextDouble());
            b.moveLeft = 4 + rnd.nextInt(9);
        } else {
            double modeFactor = switch (b.mode) {
                case STALK -> 0.5;
                case CIRCLE -> 0.8;
                default -> 1.0;
            };
            b.segV = base * b.pace * (0.3 + 0.6 * rnd.nextDouble()) * modeFactor;
            b.moveLeft = 12 + rnd.nextInt(35);
        }
        if (b.mode == Mode.CIRCLE) b.moveLeft = 40 + rnd.nextInt(60);
        if (b.mode == Mode.STALK) b.moveLeft = 8 + rnd.nextInt(10);
        if ((b.mode == Mode.WANDER || b.mode == Mode.HUDDLE || b.mode == Mode.EXPLORE || b.mode == Mode.STALK) && rnd.nextFloat() < 0.55f) {
            b.hasTarget = false;
            pickTarget(level, b, i, la);
        }
        b.loco = Loco.MOVE;
        b.orientMin = 0;
        double want = b.hasTarget ? Math.atan2(b.tx - b.x, b.tz - b.z) : b.heading;
        if (Math.abs(Mth.wrapDegrees((float) (want - b.heading) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD) > 0.5) {
            b.loco = Loco.ORIENT;
        } else if (dash) {
            b.loco = Loco.ORIENT;
            b.orientMin = 4 + rnd.nextInt(5);
        }
    }

    private void halt(Bot b) {
        b.v = b.dash ? 0 : b.v * 0.3;
        b.loco = Loco.PAUSE;
        b.tapLeft = b.dash ? 8 + rnd.nextInt(8) : 3 + rnd.nextInt(4);
        b.timer = (int) Mth.clamp(14 * Math.exp(rnd.nextGaussian() * 0.6), 3, 140);
        boolean ring = b.mode == Mode.CIRCLE || b.mode == Mode.FOLLOW;
        b.hasTarget = b.hasTarget && ring;
        if (rnd.nextFloat() < 0.03f + (b.mode == Mode.CLEAN ? 0.1f : 0f)) {
            b.groomLeft = 40 + rnd.nextInt(50);
            b.timer = Math.max(b.timer, b.groomLeft);
        }
        if (b.mode == Mode.STALK && rnd.nextFloat() < 0.5f) b.modeLeft = Math.min(b.modeLeft, 1);
    }

    public float yaw(int i, float partialTick) {
        if (i >= bots.size()) return 0f;
        Bot b = bots.get(i);
        return b.prevHeading + Mth.wrapDegrees((b.heading - b.prevHeading) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD * partialTick;
    }

    public float pitch(int i, float partialTick) {
        if (i >= bots.size()) return 0f;
        Bot b = bots.get(i);
        return Mth.lerp(partialTick, b.prevPitch, b.pitch);
    }

    public Quaternionf orientation(int i, float partialTick, Quaternionf out) {
        if (i >= bots.size()) return out.identity();
        Bot b = bots.get(i);
        out.set(b.qp).slerp(b.q, partialTick);
        return out.rotateY(yaw(i, partialTick)).rotateX(-pitch(i, partialTick));
    }

    public Vec3 normal(int i) {
        return i < bots.size() ? Vec3.atLowerCornerOf(bots.get(i).f.n.getNormal()) : Vec3.ZERO;
    }

    public void pose(int i, float partialTick, float[] out) {
        Bot b = bots.get(i);
        out[SpiderModel.P_U] = b.u + b.uRate * partialTick;
        out[SpiderModel.P_BETA] = b.beta;
        out[SpiderModel.P_META] = b.meta;
        out[SpiderModel.P_AMP] = b.amp;
        out[SpiderModel.P_TAP] = b.tap * (1f - b.work);
        out[SpiderModel.P_WORK] = b.work;
        out[SpiderModel.P_GROOM] = b.groom;
        out[SpiderModel.P_CLIMB] = b.climb;
        out[SpiderModel.P_CLOCK] = (b.clock + partialTick) * b.animRate + b.animOffset;
    }

    public float visibility(int i, long gameTime, float partialTick, @Nullable Vec3 ownerPoint) {
        float spawn = Mth.clamp((gameTime + partialTick - born - i * 1.5f) / 8f, 0f, 1f);
        spawn = spawn * spawn * (3f - 2f * spawn);
        float absorb = 1f;
        if (i < bots.size()) {
            Bot eb = bots.get(i);
            if (eb.entered) absorb = 0f;
            else if (eb.enterT >= 0) absorb = BotEntry.scale(eb.enterT);
        }
        float fade = i < bots.size() ? Mth.clamp((bots.get(i).clock - bots.get(i).placedAt) / 12f, 0f, 1f) : 1f;
        return spawn * absorb * fade;
    }


    @Nullable
    public BlockPos target(int i) {
        return i < bots.size() ? bots.get(i).target : null;
    }

    public boolean isWorking(int i) {
        return i < bots.size() && bots.get(i).work > 0.5f;
    }

    public AABB hitbox(int i, float partialTick) {
        Bot b = bots.get(i);
        return boxAt(b.f, b.x, b.y, b.z).move(b.kx, b.ky, b.kz);
    }

    public int count() {
        return bots.size();
    }

    public void markVisualFrame(long gameTime) {
        visualFrame = gameTime;
    }

    public boolean visualAlive(long gameTime) {
        return external && (gameTime - visualFrame <= 20 || gameTime - born < 30);
    }

    public boolean invalid(int i, float partialTick) {
        if (i >= bots.size()) return true;
        Bot b = bots.get(i);
        if (!Double.isFinite(b.wx + b.wy + b.wz + b.px + b.py + b.pz)) return true;
        Quaternionf q = orientation(i, partialTick, new Quaternionf());
        float n = q.x * q.x + q.y * q.y + q.z * q.z + q.w * q.w;
        return !Float.isFinite(n) || Math.abs(n - 1f) > 0.01f;
    }

    public String debugLine(int i, Level level, long gameTime, @Nullable Vec3 ownerPoint) {
        Bot b = bots.get(i);
        Vec3 p = bot(i, gameTime, 0f);
        BlockPos bp = BlockPos.containing(p);
        Quaternionf q = orientation(i, 0f, new Quaternionf());
        return String.format("bot %d: pos (%.2f %.2f %.2f) flaeche %s mode %s loco %s hidden %d licht %d sichtbar %.2f block %s ausrichtung (%.2f %.2f %.2f %.2f) ungueltig %b anreise %b v %.3f ereignis '%s' (vor %.0f Ticks)",
                i, p.x, p.y, p.z, b.f.n, b.mode, b.loco, b.hidden, SwarmFx.lightAt(level, p), visibility(i, gameTime, 0f, ownerPoint),
                level.getBlockState(bp).getBlock().getDescriptionId(), q.x, q.y, q.z, q.w, invalid(i, 0f), b.path != null, b.v, b.event, b.clock - b.eventClock);
    }

    public int invalidResets() {
        return invalidResets;
    }

    public int state() {
        return state;
    }

    long lastPacket() {
        return lastPacket;
    }

    public boolean isExternal() {
        return external;
    }

    public void setExternal(boolean external) {
        this.external = external;
    }

    public Vec3 center(long gameTime, float partialTick) {
        if (toCenter == null) return Vec3.ZERO;
        return cc.lerp(partialTick);
    }

    public Vec3 bot(int i, long gameTime, float partialTick) {
        Bot b = bots.get(i);
        return new Vec3(Mth.lerp(partialTick, b.px, b.wx), Mth.lerp(partialTick, b.py, b.wy), Mth.lerp(partialTick, b.pz, b.wz));
    }
}
