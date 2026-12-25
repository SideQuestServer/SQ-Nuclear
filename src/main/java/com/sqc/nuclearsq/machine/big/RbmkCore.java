package com.sqc.nuclearsq.machine.big;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.radiation.RadiationManager;
import com.sqc.nuclearsq.registry.CatalogRegistry;
import com.sqc.nuclearsq.registry.ModFluids;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class RbmkCore {
    public static final int EMPTY = 0, GRAPHITE = 1, FUEL = 2, CONTROL = 3, SCRAM = 4, SENSOR = 5, BROKEN = 6;
    public static final String[] ITEMS = {"", "rbmk_graphite_sqc", "rbmk_fuel_channel_sqc", "rbmk_control_rod_sqc", "rbmk_scram_rod_sqc", "rbmk_sensor_sqc"};
    public static final int FUEL_UNIT = 14400;
    public static final float RUPTURE = 1000f, LID = 1500f, AMBIENT = 20f, HOT = 100f;
    public static final float SMOLDER = 600f, MELT = 2600f, MELT_RISE = 25f, BURN = 0.05f;
    public static final int COOL_WATER = 200;
    public static final int JUMP_TICKS = 400;
    public static final int STEAM_FE = 730;

    private static String[] ports(String base, int n) {
        String[] r = new String[n];
        for (int i = 0; i < n; i++) r[i] = i == 0 ? base : base + "_" + (i + 1);
        return r;
    }
    public static final int OFF = 0, INCOMPLETE = 1, RUNNING = 2, AZ5 = 3, DESTROYED = 4, NO_FUEL = 5, STANDBY = 6;

    public static final class Layout {
        public final int SIDE, HALF, TOP_Y, CENTER_X, CENTER_Z, N;
        public final double RADIUS;
        public final int[] DX, DZ, GROUP;
        public final String[] WATER_IN, STEAM_OUT;
        private final int[] index;

        Layout(int side, double radius, int topY, int cx, int cz, int ports) {
            SIDE = side;
            RADIUS = radius;
            HALF = side / 2;
            TOP_Y = topY;
            CENTER_X = cx;
            CENTER_Z = cz;
            WATER_IN = ports("feedwater_in", ports);
            STEAM_OUT = ports("wet_steam_out", ports);
            index = new int[side * side];
            java.util.Arrays.fill(index, -1);
            List<int[]> l = new ArrayList<>();
            for (int r = 0; r < side; r++) {
                for (int c = 0; c < side; c++) {
                    int dx = c - HALF, dz = r - HALF;
                    if (Math.hypot(dx, dz) <= radius) {
                        index[r * side + c] = l.size();
                        l.add(new int[] {dx, dz});
                    }
                }
            }
            N = l.size();
            DX = new int[N];
            DZ = new int[N];
            GROUP = new int[N];
            for (int i = 0; i < N; i++) {
                DX[i] = l.get(i)[0];
                DZ[i] = l.get(i)[1];
                double a = Math.atan2(DZ[i], DX[i]) + Math.PI;
                GROUP[i] = DX[i] == 0 && DZ[i] == 0 ? 0 : Math.floorMod((int) Math.floor(a / (2 * Math.PI) * 8), 8);
            }
        }

        public int index(int dx, int dz) {
            if (dx < -HALF || dx > HALF || dz < -HALF || dz > HALF) return -1;
            return index[(dz + HALF) * SIDE + dx + HALF];
        }
    }

    public static final Layout SMALL = new Layout(15, 6.55, 9, 10, 9, 12);
    public static final Layout MEDIUM = new Layout(27, 12.6, 9, 16, 15, 24);
    public static final Layout LARGE = new Layout(51, 24.4, 9, 28, 27, 48);

    public static Layout forView(int len) {
        return len >= LARGE.N * 3 ? LARGE : len >= MEDIUM.N * 3 ? MEDIUM : SMALL;
    }

    public static Layout layout(BigMachine m) {
        return m == BigMachine.RBMK_LARGE ? LARGE : m == BigMachine.RBMK_MEDIUM ? MEDIUM : SMALL;
    }

    public final Layout L;
    public final int N;
    public final int[] DX, DZ, GROUP;
    public final String[] WATER_IN, STEAM_OUT;

    public RbmkCore(Layout l) {
        L = l;
        N = l.N;
        DX = l.DX;
        DZ = l.DZ;
        GROUP = l.GROUP;
        WATER_IN = l.WATER_IN;
        STEAM_OUT = l.STEAM_OUT;
        type = new byte[N];
        temp = new float[N];
        rod = new float[N];
        fuel = new int[N];
        spent = new boolean[N];
        sort = new byte[N];
        share = new float[N];
        sinkEnd = new long[N];
    }

    public static final class Desk {
        public float feed = 1f, out = 1f, dump;
        public int autoMask = 0xFF, manualMask = 0xFF, drive, scope;
        public float speed = 0.05f, gain = 0.4f;
        public boolean autoDump;
        public final java.util.BitSet selected = new java.util.BitSet();
    }

    @Nullable private Desk desk;
    private int deskAge;
    private int lastDump;

    public int index(int dx, int dz) {
        return L.index(dx, dz);
    }

    private final byte[] type;
    private final float[] temp;
    private final float[] rod;
    private final int[] fuel;
    private final boolean[] spent;
    private final byte[] sort;
    private static final com.sqc.nuclearsq.reactor.FuelSort[] SORTS = com.sqc.nuclearsq.reactor.FuelSort.values();
    private final float[] share;
    private final long[] sinkEnd;
    private long now;
    public static final int SINK_TICKS = 160;
    private boolean started, az5, destroyed, auto;
    private int rodTarget = 100, powerTarget = 50, az5Ticks;
    private float lastPower, power, iodine, xenon, voidFrac, reactivity, waterRatio = 1f;
    private int steamRate, lastSteam, steamWant;
    private long waterAcc, wantAcc;
    private int tick;
    private boolean dirty = true;
    private int jump;

    public int type(int i) { return type[i]; }
    public float temp(int i) { return temp[i]; }
    public float rod(int i) { return rod[i]; }
    public int fuel(int i) { return fuel[i]; }
    public boolean started() { return started; }
    public long[] sinkEnds() { return sinkEnd.clone(); }

    public boolean sinking(int i, long now) {
        return sinkEnd[i] > now;
    }

    public int sinkingCount(long now) {
        int n = 0;
        for (long e : sinkEnd) if (e > now) n++;
        return n;
    }

    public void sink(int i, RbmkInsert ins, long now) {
        put(i, ins);
        sinkEnd[i] = now + SINK_TICKS;
    }
    public boolean az5() { return az5; }
    public boolean destroyed() { return destroyed; }
    public int jumping() { return jump; }
    public boolean auto() { return auto; }
    public int rodTarget() { return rodTarget; }
    public int powerTarget() { return powerTarget; }
    public float power() { return power; }
    public float xenon() { return xenon; }
    public float voidFrac() { return voidFrac; }
    public float reactivity() { return reactivity; }
    public float waterRatio() { return waterRatio; }
    public int steamRate() { return lastSteam; }
    public int dumped() { return lastDump; }

    public void desk(@Nullable Desk d) {
        desk = d;
        deskAge = 0;
    }

    public float rodSum() {
        float s = 0;
        for (int i = 0; i < N; i++) if (type[i] == CONTROL || type[i] == SCRAM) s += rod[i];
        return s;
    }

    public void reduce(int pct) {
        if (destroyed || !started) return;
        powerTarget = Mth.clamp(powerTarget - pct, 0, 120);
        rodTarget = Mth.clamp(rodTarget + pct / 2, 0, 100);
        dirty = true;
    }

    public boolean takeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }

    public int filled() {
        int n = 0;
        for (byte t : type) if (t != EMPTY && t != BROKEN) n++;
        return n;
    }

    public int count(int t) {
        int n = 0;
        for (byte b : type) if (b == t) n++;
        return n;
    }

    public int fueled() {
        int n = 0;
        for (int i = 0; i < N; i++) if (type[i] == FUEL && fuel[i] > 0) n++;
        return n;
    }

    public float maxTemp() {
        float m = AMBIENT;
        for (int i = 0; i < N; i++) if (type[i] != EMPTY) m = Math.max(m, temp[i]);
        return m;
    }

    public float avgTemp() {
        float s = 0;
        int n = 0;
        for (int i = 0; i < N; i++) {
            if (type[i] == FUEL || type[i] == BROKEN) {
                s += temp[i];
                n++;
            }
        }
        return n == 0 ? AMBIENT : s / n;
    }

    public float rodAverage(int t) {
        float s = 0;
        int n = 0;
        for (int i = 0; i < N; i++) {
            if (type[i] == t) {
                s += rod[i];
                n++;
            }
        }
        return n == 0 ? 0 : s / n;
    }

    public int feTick() {
        return lastSteam * STEAM_FE;
    }

    public int state() {
        if (destroyed || jump > 0) return DESTROYED;
        if (az5) return AZ5;
        if (started) return RUNNING;
        if (filled() < N) return INCOMPLETE;
        if (fueled() == 0) return NO_FUEL;
        return STANDBY;
    }

    public String stateKey() {
        return switch (state()) {
            case DESTROYED -> "rbmk_destroyed";
            case AZ5 -> "rbmk_az5";
            case RUNNING -> waterRatio < 0.5f && power > 0.05f ? "no_water" : "running";
            case INCOMPLETE -> "rbmk_incomplete";
            case NO_FUEL -> "no_fuel";
            default -> "standby";
        };
    }

    @Nullable
    public Component start() {
        if (destroyed || jump > 0) return Component.translatable("message.nuclearsq.rbmk.destroyed");
        if (filled() < N) return Component.translatable("message.nuclearsq.rbmk.incomplete", N - filled());
        if (sinkingCount(now) > 0) return Component.translatable("message.nuclearsq.rbmk.incomplete", sinkingCount(now));
        if (fueled() == 0) return Component.translatable("message.nuclearsq.rbmk.no_fuel");
        if (az5 && rodAverage(SCRAM) < 0.99f) return Component.translatable("message.nuclearsq.rbmk.az5_running");
        az5 = false;
        started = true;
        dirty = true;
        return null;
    }

    public void stop() {
        started = false;
        dirty = true;
    }

    public void scram() {
        if (destroyed) return;
        if (!az5) az5Ticks = 0;
        az5 = true;
        started = false;
        auto = false;
        dirty = true;
    }

    public void setRodTarget(int v) {
        rodTarget = Mth.clamp(v, 0, 100);
        dirty = true;
    }

    public void setAuto(boolean on) {
        auto = on;
        dirty = true;
    }

    public void setPowerTarget(int v) {
        powerTarget = Mth.clamp(v, 0, 120);
        dirty = true;
    }

    public static int typeOf(ItemStack stack) {
        for (int t = GRAPHITE; t <= SENSOR; t++) {
            var it = CatalogRegistry.ITEM_MAP.get(ITEMS[t]);
            if (it != null && stack.is(it.get())) return t;
        }
        return EMPTY;
    }

    public static Item item(int t) {
        return CatalogRegistry.ITEM_MAP.get(ITEMS[t]).get();
    }

    @Nullable
    public RbmkInsert peek(int i) {
        if (i < 0 || i >= N || type[i] == EMPTY) return null;
        boolean broken = type[i] == BROKEN;
        int kind = broken ? FUEL : type[i];
        boolean sp = broken || spent[i];
        int decay = !sp ? 0 : broken ? RbmkInsert.DECAY_TICKS * 2 : RbmkInsert.DECAY_TICKS;
        return new RbmkInsert(kind, broken ? 0 : fuel[i], SORTS[sort[i]], sp, broken, decay);
    }

    public void put(int i, RbmkInsert ins) {
        type[i] = (byte) (ins.broken() ? BROKEN : ins.kind());
        temp[i] = AMBIENT + (ins.hot() ? 80f : 0f);
        rod[i] = ins.kind() == CONTROL || ins.kind() == SCRAM ? 1f : 0f;
        fuel[i] = ins.fuelKind() && !ins.broken() ? ins.fuel() : 0;
        spent[i] = ins.spent();
        sort[i] = (byte) ins.sort().ordinal();
        dirty = true;
    }

    public void clear(int i) {
        sinkEnd[i] = 0;
        type[i] = EMPTY;
        fuel[i] = 0;
        rod[i] = 0;
        spent[i] = false;
        sort[i] = 0;
        temp[i] = AMBIENT;
        dirty = true;
    }

    public InteractionReply use(int i, ItemStack held, boolean sneak) {
        if (i < 0 || i >= N) return InteractionReply.PASS;
        RbmkInsert ins = RbmkInsert.of(held);
        if (type[i] == EMPTY) {
            if (ins == null) return InteractionReply.PASS;
            put(i, ins);
            return new InteractionReply(true, 1, ItemStack.EMPTY, Component.translatable("message.nuclearsq.rbmk.inserted", Component.translatable(held.getDescriptionId())));
        }
        if (type[i] == FUEL && held.is(com.sqc.nuclearsq.registry.ReactorRegistry.FUEL_ROD.get())) {
            if (fuel[i] > 0) return new InteractionReply(true, 0, ItemStack.EMPTY, Component.translatable("message.nuclearsq.rbmk.has_fuel", fuel[i] * 100 / FUEL_UNIT));
            if (started) return new InteractionReply(true, 0, ItemStack.EMPTY, Component.translatable("message.nuclearsq.rbmk.running"));
            if (spent[i]) return new InteractionReply(true, 0, ItemStack.EMPTY, Component.translatable("message.nuclearsq.rbmk.crane_only"));
            fuel[i] = FUEL_UNIT;
            sort[i] = 0;
            dirty = true;
            return new InteractionReply(true, 1, ItemStack.EMPTY, Component.translatable("message.nuclearsq.rbmk.fueled"));
        }
        if (!sneak || !held.isEmpty()) return InteractionReply.PASS;
        if (started) return new InteractionReply(true, 0, ItemStack.EMPTY, Component.translatable("message.nuclearsq.rbmk.running"));
        if (type[i] == BROKEN || type[i] == FUEL && spent[i]) return new InteractionReply(true, 0, ItemStack.EMPTY, Component.translatable("message.nuclearsq.rbmk.crane_only"));
        if (temp[i] > HOT) return new InteractionReply(true, 0, ItemStack.EMPTY, Component.translatable("message.nuclearsq.rbmk.too_hot", Math.round(temp[i])));
        ItemStack out = peek(i).item();
        clear(i);
        return new InteractionReply(true, 0, out, Component.translatable("message.nuclearsq.rbmk.removed"));
    }

    public record InteractionReply(boolean handled, int consume, ItemStack give, @Nullable Component message, ItemStack extra) {
        public static final InteractionReply PASS = new InteractionReply(false, 0, ItemStack.EMPTY, null, ItemStack.EMPTY);

        InteractionReply(boolean handled, int consume, ItemStack give, @Nullable Component message) {
            this(handled, consume, give, message, ItemStack.EMPTY);
        }
    }

    public int tick(ServerLevel level, java.util.function.IntFunction<BlockPos> cell, java.util.Map<String, FluidTank> tanks, int perChannel, @Nullable BigMachineBlockEntity stack) {
        now = level.getGameTime();
        if (jump > 0) {
            jump(level, cell);
            lastSteam = 0;
            return 0;
        }
        if (tick++ % 20 == 0) second(level, cell, perChannel, dry(tanks, stack != null && stack.ventSpace() > 0));
        if (destroyed || steamWant <= 0) {
            lastSteam = 0;
            return 0;
        }
        int want = steamWant, have = 0, space = 0;
        for (String n : WATER_IN) {
            FluidTank t = tanks.get(n);
            if (t != null) have += t.getFluidAmount();
        }
        for (String n : STEAM_OUT) {
            FluidTank t = tanks.get(n);
            if (t != null) space += t.getSpace();
        }
        Desk dk = desk;
        int vent = stack == null ? 0 : stack.ventSpace();
        int room = dk == null ? space : Math.min(space, Math.round(want * dk.out));
        int cap = dk == null ? space + vent : room + Math.min(vent, Math.max(Math.round(want * dk.dump), dk.autoDump ? want - room : 0));
        int n = Math.min(dk == null ? want : Math.round(want * dk.feed), Math.min(have, cap));
        int left = n;
        for (String w : WATER_IN) {
            FluidTank t = tanks.get(w);
            if (t == null || left <= 0) continue;
            left -= t.drain(left, IFluidHandler.FluidAction.EXECUTE).getAmount();
        }
        int made = n - left, put = dk == null ? Math.min(made, space) : Math.min(made, Math.min(space, Math.round(want * dk.out)));
        lastDump = made - put;
        if (lastDump > 0) stack.vent(lastDump);
        for (String s : STEAM_OUT) {
            FluidTank t = tanks.get(s);
            if (t == null || put <= 0) continue;
            put -= t.fill(new FluidStack(ModFluids.WET_STEAM.source.get(), put), IFluidHandler.FluidAction.EXECUTE);
        }
        waterAcc += made;
        wantAcc += want;
        lastSteam = made;
        return made;
    }

    private boolean dry(java.util.Map<String, FluidTank> tanks, boolean vent) {
        int have = 0, space = 0;
        for (String n : WATER_IN) {
            FluidTank t = tanks.get(n);
            if (t != null) have += t.getFluidAmount();
        }
        for (String n : STEAM_OUT) {
            FluidTank t = tanks.get(n);
            if (t != null) space += t.getSpace();
        }
        int need = COOL_WATER * count(BROKEN);
        if (need == 0) return false;
        if (have < need || wantAcc > 0 && waterAcc <= 0) return true;
        if (desk == null ? space <= 0 && !vent : Math.min(desk.feed, (space > 0 ? desk.out : 0f) + (vent ? desk.dump + (desk.autoDump ? 1f : 0f) : 0f)) < 0.5f) return true;
        for (String n : WATER_IN) {
            FluidTank t = tanks.get(n);
            if (t != null && need > 0) need -= t.drain(need, IFluidHandler.FluidAction.EXECUTE).getAmount();
        }
        return false;
    }

    private void second(ServerLevel level, java.util.function.IntFunction<BlockPos> cell, int perChannel, boolean dry) {
        BlockPos top = cell.apply(index(0, 0)).above();
        float wr = wantAcc > 0 ? waterAcc / (float) wantAcc : 1f;
        waterAcc = 0;
        wantAcc = 0;
        waterRatio = wr;
        if (desk != null && ++deskAge > 3) desk = null;
        Desk dk = desk;
        if (destroyed) {
            power = 0;
            for (int i = 0; i < N; i++) temp[i] += (AMBIENT - temp[i]) * 0.01f;
            steamWant = 0;
            RadiationManager.leak(level, top, 40);
            dirty = true;
            return;
        }
        if (started && filled() < N) {
            scram();
        }
        boolean moving = az5;
        if (az5) az5Ticks++;
        if (auto && started && !az5) {
            float err = power * 100 - powerTarget, gain = dk == null ? 0.4f : dk.gain, rise = power - lastPower;
            float adj = (err + 1000f * rise) * gain;
            if (rise > 0.1f * Math.max(power, 0.01f) && adj < 0) adj = 0;
            rodTarget = Mth.clamp(Math.round(rodTarget + Mth.clamp(adj, -3f * gain / 0.4f, 3f * gain / 0.4f)), 0, 100);
        }
        lastPower = power;
        int rods = 0, tipRods = 0;
        for (int i = 0; i < N; i++) {
            int t = type[i];
            if (t != CONTROL && t != SCRAM) continue;
            rods++;
            float goal, speed;
            if (az5 || !started) {
                goal = 1f;
                speed = az5 ? 1f / 15f : t == SCRAM ? 0.2f : 0.05f;
            } else if (t == SCRAM || dk == null) {
                goal = t == SCRAM ? 0f : rodTarget / 100f;
                speed = t == SCRAM ? 0.2f : 0.05f;
            } else {
                int g = 1 << GROUP[i];
                boolean manual = switch (dk.scope) {
                    case 1 -> dk.selected.get(i);
                    case 2 -> true;
                    default -> (dk.manualMask & g) != 0;
                };
                speed = dk.speed;
                if (manual && dk.drive != 0) goal = dk.drive < 0 ? 1f : 0f;
                else if ((dk.autoMask & g) != 0) goal = rodTarget / 100f;
                else goal = rod[i];
            }
            float before = rod[i];
            if (rod[i] < goal) rod[i] = Math.min(goal, rod[i] + speed);
            else if (rod[i] > goal) rod[i] = Math.max(goal, rod[i] - speed);
            if (rod[i] > before && before < 0.25f) tipRods++;
            if (rod[i] != before) dirty = true;
        }
        if (az5 && rodAverage(CONTROL) >= 0.999f && rodAverage(SCRAM) >= 0.999f && power < 0.01f && az5Ticks > 15) {
            az5 = false;
            dirty = true;
        }
        float[] k = new float[N];
        float sum = 0;
        int fuelCh = 0;
        for (int i = 0; i < N; i++) {
            if (type[i] != FUEL) continue;
            fuelCh++;
            if (fuel[i] <= 0) continue;
            float ab = 0, mo = 0;
            for (int ex = -1; ex <= 1; ex++) {
                for (int ez = -1; ez <= 1; ez++) {
                    if (ex == 0 && ez == 0) continue;
                    float w = ex == 0 || ez == 0 ? 1f : 0.5f;
                    int j = index(DX[i] + ex, DZ[i] + ez);
                    if (j < 0) {
                        mo += w * 0.3f;
                        continue;
                    }
                    switch (type[j]) {
                        case CONTROL -> {
                            ab += w * rod[j];
                            mo += w * (1 - rod[j]) * 0.8f;
                        }
                        case SCRAM -> {
                            ab += w * rod[j] * 1.3f;
                            mo += w * (1 - rod[j]) * 0.8f;
                        }
                        case SENSOR -> {
                            ab += w * 0.05f;
                            mo += w * 0.5f;
                        }
                        case GRAPHITE -> mo += w;
                        case FUEL -> mo += w * 0.5f;
                        default -> mo += w * 0.1f;
                    }
                }
            }
            if (SORTS[sort[i]].weakControl()) ab *= 1f - com.sqc.nuclearsq.reactor.FuelSort.WEAK_CONTROL;
            float burn = 0.85f + 0.15f * fuel[i] / (float) FUEL_UNIT;
            k[i] = (0.55f + 0.1f * mo) * Math.max(0f, 1f - 0.2f * ab) * burn / 0.85f;
            sum += k[i];
        }
        float keff = fuelCh == 0 ? 0 : sum / fuelCh;
        float avgT = avgTemp();
        float tip = rods == 0 ? 0 : 0.012f * tipRods / rods;
        voidFrac = Mth.clamp((1f - wr) * (power > 0.02f ? 1f : 0f) + 0.05f * power, 0f, 1f);
        reactivity = keff - 1f + 0.06f * voidFrac - 0.1f * xenon + tip - 0.00004f * Math.max(0f, avgT - 280f);
        if (fuelCh == 0 || sum <= 0) reactivity = -1f;
        if (started && reactivity > 0 && power < 0.01f) power = 0.01f;
        power = Mth.clamp(power + power * reactivity * 3f, 0f, 5f);
        if (power < 0.0005f) power = 0;
        float xeMix = 0f;
        int xeN = 0;
        for (int i = 0; i < N; i++) {
            if (type[i] == FUEL && fuel[i] > 0) {
                xeMix += SORTS[sort[i]].xenon;
                xeN++;
            }
        }
        iodine += 0.002f * power * (xeN == 0 ? 1f : xeMix / xeN) - iodine / 300f;
        xenon = Math.max(0f, xenon + iodine / 300f - xenon / 600f - 0.003f * power * xenon);
        float mean = fuelCh == 0 ? 0 : sum / fuelCh;
        int want = 0;
        for (int i = 0; i < N; i++) {
            share[i] = 0;
            if (type[i] == FUEL && mean > 0) {
                com.sqc.nuclearsq.reactor.FuelSort fs = SORTS[sort[i]];
                float p = power * k[i] / mean;
                share[i] = p;
                if (fuel[i] > 0) {
                    fuel[i] = Math.max(0, fuel[i] - Math.round(p / fs.runtime));
                    spent[i] = true;
                    if (fuel[i] == 0) dirty = true;
                }
                want += Math.round(p * fs.power * perChannel / (float) STEAM_FE);
                float eq = AMBIENT + Math.min(1f, power * 10f) * (265f + 40f * p * fs.heat);
                temp[i] += (eq - temp[i]) * (0.02f + (dry ? 0f : 0.2f * wr)) + (1f - wr) * p * 80f;
            }
        }
        for (int i = 0; i < N; i++) {
            if (type[i] == FUEL || type[i] == EMPTY) continue;
            if (type[i] == BROKEN && dry && temp[i] > SMOLDER) {
                temp[i] = Math.min(MELT, temp[i] + MELT_RISE);
                continue;
            }
            float s = 0;
            int n = 0;
            for (int ex = -1; ex <= 1; ex++) {
                for (int ez = -1; ez <= 1; ez++) {
                    int j = index(DX[i] + ex, DZ[i] + ez);
                    if (j < 0 || j == i || type[j] == EMPTY) continue;
                    s += temp[j];
                    n++;
                }
            }
            float eq = n == 0 ? AMBIENT : s / n * 0.9f + AMBIENT * 0.1f;
            temp[i] += (eq - temp[i]) * 0.1f;
        }
        steamWant = want;
        if (dry) burn();
        int broke = 0;
        for (int i = 0; i < N; i++) {
            if (type[i] == FUEL && temp[i] >= RUPTURE) {
                type[i] = BROKEN;
                fuel[i] = 0;
                broke++;
                Vec3 c = Vec3.atBottomCenterOf(cell.apply(i).above());
                level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + 0.1, c.z, 40, 0.3, 0.8, 0.3, 0.08);
                level.playSound(null, BlockPos.containing(c), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.5f, 1.4f);
            }
        }
        if (broke > 0) {
            dirty = true;
            say(level, top, Component.translatable("message.nuclearsq.rbmk.rupture", broke).withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        int brokenNow = count(BROKEN);
        if (brokenNow > 0) {
            RadiationManager.leak(level, top, 0.5 * brokenNow);
            rattle(level, cell);
        }
        else if (power > 0.01f) RadiationManager.emit(level, top.above(), 0.02 * power);
        if (avgTemp() >= LID) {
            jump = 1;
            started = false;
            az5 = false;
            power = 0;
            steamWant = 0;
            say(level, top, Component.translatable("message.nuclearsq.rbmk.jump").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
        }
        if (tick % 100 == 1) dirty = true;
        if (power > 0.005f) dirty = true;
    }

    private void burn() {
        float[] old = temp.clone();
        for (int i = 0; i < N; i++) {
            if (type[i] != FUEL) continue;
            float hot = 0f;
            for (int ex = -1; ex <= 1; ex++) {
                for (int ez = -1; ez <= 1; ez++) {
                    int j = index(DX[i] + ex, DZ[i] + ez);
                    if (j >= 0 && j != i && type[j] != EMPTY && old[j] > SMOLDER) hot = Math.max(hot, old[j]);
                }
            }
            if (hot > temp[i]) temp[i] += (hot - temp[i]) * BURN;
        }
    }

    public static float hop(Layout l, int i, float t) {
        double r = Math.hypot(l.DX[i], l.DZ[i]) / l.RADIUS;
        float s = t - (float) r * JUMP_TICKS * 0.5f;
        if (s <= 0f) return 0f;
        int h = (i * 0x9E3779B9) >>> 8;
        float period = 11f + (h & 63) / 12f, x = s / period + (h >> 6 & 15) / 15f * Math.min(1f, s / period);
        x -= (float) Math.floor(x);
        float top = (float) Math.sqrt(l.HALF / (double) SMALL.HALF) * (0.3f + 1.7f * Math.min(1f, s / 70f)) * (1f - 0.5f * (float) r) * (0.55f + (h >> 10 & 31) / 69f);
        float last = Math.max(0f, t - JUMP_TICKS + 12f) / 12f;
        return top * 4f * x * (1f - x) + last * last * 3f;
    }

    private static final float SPREAD = 5f;

    private static float heat(byte[] view, int i) {
        return Math.min(1f, ((view[i * 3 + 1] & 255) * 8f - SMOLDER) / (LID - SMOLDER));
    }

    public static int[] sources(Layout l, byte[] view) {
        int[] src = new int[l.N];
        float[] best = new float[l.N];
        java.util.Arrays.fill(src, -1);
        int r = (int) SPREAD;
        for (int j = 0; j < l.N; j++) {
            if ((view[j * 3] & 7) != BROKEN) continue;
            src[j] = j;
            best[j] = 2f;
            float reach = 1.5f + (SPREAD - 1.5f) * heat(view, j);
            if (heat(view, j) <= 0f) continue;
            for (int ex = -r; ex <= r; ex++) for (int ez = -r; ez <= r; ez++) {
                int i = l.index(l.DX[j] + ex, l.DZ[j] + ez);
                if (i < 0 || (view[i * 3] & 7) == EMPTY) continue;
                float near = 1f - (float) Math.hypot(ex, ez) / (reach + 0.5f);
                if (near <= best[i]) continue;
                best[i] = near;
                src[i] = j;
            }
        }
        return src;
    }

    public static float loose(Layout l, byte[] view, int[] src, int i, float t) {
        int j = src[i];
        if (j < 0) return 0f;
        int h = (j * 0x9E3779B9) >>> 8;
        float rest = i == j ? 0.15f + (h & 15) / 60f : 0f, heat = heat(view, j);
        if (heat <= 0f) return rest;
        float d = (float) Math.hypot(l.DX[i] - l.DX[j], l.DZ[i] - l.DZ[j]);
        float near = i == j ? 1f : 1f - d / (2f + (SPREAD - 1.5f) * heat);
        float x = (t - 2.5f * d) / (12f + (h >> 4 & 63) / 8f) + (h >> 10 & 31) / 31f;
        x -= (float) Math.floor(x);
        return rest + near * (0.5f + 1.1f * heat) * (0.6f + (h >> 15 & 7) / 17f) * 4f * x * (1f - x);
    }

    private void rattle(ServerLevel level, java.util.function.IntFunction<BlockPos> cell) {
        int shown = 0;
        for (int k = 0; k < 8 * L.SIDE && shown < 1 + L.HALF / 4; k++) {
            int i = level.random.nextInt(N);
            if (type[i] != BROKEN || temp[i] <= SMOLDER) continue;
            Vec3 c = Vec3.atBottomCenterOf(cell.apply(i).above());
            for (ServerPlayer p : level.players())
                level.sendParticles(p, com.sqc.nuclearsq.registry.ModParticles.BLAST_STEAM.get(), true, c.x, c.y + 0.2, c.z, 0, 0, 0.1, 0, 1.0);
            if (shown++ == 0) level.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5f, 0.5f + level.random.nextFloat() * 0.5f);
        }
    }

    private void jump(ServerLevel level, java.util.function.IntFunction<BlockPos> cell) {
        if (jump == 1) dirty = true;
        BlockPos top = cell.apply(index(0, 0)).above();
        for (int k = 0; k < 2 + L.HALF / 4; k++) {
            int i = level.random.nextInt(N);
            if (hop(L, i, jump) <= 0f) continue;
            Vec3 c = Vec3.atBottomCenterOf(cell.apply(i).above());
            if (jump % 4 == 0) for (net.minecraft.server.level.ServerPlayer p : level.players())
                level.sendParticles(p, com.sqc.nuclearsq.registry.ModParticles.BLAST_STEAM.get(), true, c.x, c.y + 0.2, c.z, 0, 0, 0.12 + 0.2 * jump / JUMP_TICKS, 0, 1.0);
            if (k == 0) level.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.6f, 0.5f + level.random.nextFloat() * 0.5f);
        }
        if (jump % 20 == 1) {
            level.playSound(null, top, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1f + 2f * jump / JUMP_TICKS, 0.4f);
            RadiationManager.leak(level, top, 0.5 * count(BROKEN));
        }
        if (++jump > JUMP_TICKS) blowLid(level, top);
    }

    private void blowLid(ServerLevel level, BlockPos top) {
        jump = 0;
        destroyed = true;
        dirty = true;
        say(level, top, Component.translatable("message.nuclearsq.rbmk.lid").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        int r = Math.round(9f * L.HALF / SMALL.HALF);
        Vec3 at = Vec3.atBottomCenterOf(top);
        if (com.sqc.nuclearsq.explosion.NuclearExplosion.detonateSteam(level, Vec3.atCenterOf(top), r)) {
            com.sqc.nuclearsq.explosion.LidFlightJob.launch(level, at, L, type, r);
            for (int i = 0; i < N; i++) clear(i);
        }
        RadiationManager.leak(level, top, 200f * N / SMALL.N);
    }

    private static void say(ServerLevel level, BlockPos at, Component msg) {
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().distSqr(at) < 64 * 64) p.displayClientMessage(msg, true);
        }
    }

    public void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putByteArray("type", type.clone());
        int[] tt = new int[N], rr = new int[N];
        for (int i = 0; i < N; i++) {
            tt[i] = Math.round(temp[i] * 10);
            rr[i] = Math.round(rod[i] * 1000);
        }
        t.putIntArray("temp", tt);
        t.putIntArray("rod", rr);
        t.putIntArray("fuel", fuel.clone());
        byte[] sp = new byte[N];
        for (int i = 0; i < N; i++) sp[i] = (byte) (spent[i] ? 1 : 0);
        t.putByteArray("spent", sp);
        t.putByteArray("sort", sort.clone());
        t.putBoolean("started", started);
        t.putBoolean("az5", az5);
        t.putBoolean("destroyed", destroyed);
        t.putInt("jump", jump);
        t.putBoolean("auto", auto);
        t.putInt("rodTarget", rodTarget);
        t.putInt("powerTarget", powerTarget);
        t.putFloat("power", power);
        t.putLongArray("sink", sinkEnd.clone());
        t.putFloat("iodine", iodine);
        t.putFloat("xenon", xenon);
        tag.put("rbmk", t);
    }

    public void load(CompoundTag tag) {
        CompoundTag t = tag.getCompound("rbmk");
        byte[] ty = t.getByteArray("type");
        int[] tt = t.getIntArray("temp"), rr = t.getIntArray("rod"), fu = t.getIntArray("fuel");
        byte[] sp = t.getByteArray("spent");
        byte[] so = t.getByteArray("sort");
        for (int i = 0; i < N; i++) {
            type[i] = i < ty.length ? ty[i] : EMPTY;
            temp[i] = i < tt.length ? tt[i] / 10f : AMBIENT;
            rod[i] = i < rr.length ? rr[i] / 1000f : 0f;
            fuel[i] = i < fu.length ? fu[i] : 0;
            spent[i] = i < sp.length && sp[i] != 0;
            sort[i] = (byte) (i < so.length && so[i] >= 0 && so[i] < SORTS.length ? so[i] : 0);
        }
        long[] sk = t.getLongArray("sink");
        for (int i = 0; i < N; i++) sinkEnd[i] = i < sk.length ? sk[i] : 0;
        started = t.getBoolean("started");
        az5 = t.getBoolean("az5");
        destroyed = t.getBoolean("destroyed");
        jump = t.getInt("jump");
        auto = t.getBoolean("auto");
        rodTarget = t.contains("rodTarget") ? t.getInt("rodTarget") : 100;
        powerTarget = t.contains("powerTarget") ? t.getInt("powerTarget") : 50;
        power = t.getFloat("power");
        iodine = t.getFloat("iodine");
        xenon = t.getFloat("xenon");
        dirty = true;
    }

    public byte[] fuelView() {
        byte[] v = new byte[N];
        for (int i = 0; i < N; i++) v[i] = (byte) (type[i] == FUEL ? Mth.clamp(Math.round(fuel[i] * 100f / FUEL_UNIT), 0, 100) : 0);
        return v;
    }

    public byte[] view() {
        byte[] v = new byte[N * 3 + 8];
        for (int i = 0; i < N; i++) {
            v[i * 3] = (byte) (type[i] | (type[i] == FUEL && fuel[i] > 0 ? 8 : 0));
            v[i * 3 + 1] = (byte) Mth.clamp(Math.round(temp[i] / 8f), 0, 255);
            v[i * 3 + 2] = (byte) Mth.clamp(Math.round(rod[i] * 100), 0, 100);
        }
        int o = N * 3;
        v[o] = (byte) state();
        v[o + 1] = (byte) Mth.clamp(Math.round(power * 50), 0, 255);
        v[o + 2] = (byte) Mth.clamp(Math.round(waterRatio * 100), 0, 100);
        v[o + 3] = (byte) rodTarget;
        return v;
    }
}
