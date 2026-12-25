package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.registry.ModFluids;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RbmkTests {
    private RbmkTests() {}

    private static BigMachineBlockEntity build(GameTestHelper h) {
        return build(h, BigMachine.RBMK);
    }

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 4, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be) || be.rbmk() == null) throw new GameTestAssertException("RBMK: kein BlockEntity");
        return be;
    }

    private static int typ(int dx, int dz) {
        if (Math.hypot(dx, dz) > 5.5) return RbmkCore.GRAPHITE;
        if (Math.floorMod(dx, 4) == 0 && Math.floorMod(dz, 4) == 0) return RbmkCore.CONTROL;
        if (Math.floorMod(dx, 4) == 2 && Math.floorMod(dz, 4) == 2) return RbmkCore.SCRAM;
        if (Math.floorMod(dx, 4) == 2 && Math.floorMod(dz, 4) == 0) return RbmkCore.SENSOR;
        return RbmkCore.FUEL;
    }

    private static void check(boolean ok, String msg) {
        if (!ok) throw new GameTestAssertException(msg);
    }

    @GameTest(template = "floor", batch = "rbmk", timeoutTicks = 1400)
    public static void rbmkMakesSteamAndScrams(GameTestHelper h) {
        steamAndScram(h, BigMachine.RBMK);
    }

    @GameTest(template = "floor", batch = "rbmk_medium", timeoutTicks = 1400)
    public static void rbmkMediumMakesSteamAndScrams(GameTestHelper h) {
        steamAndScram(h, BigMachine.RBMK_MEDIUM);
    }

    @GameTest(template = "floor", batch = "rbmk_large", timeoutTicks = 1400)
    public static void rbmkLargeMakesSteamAndScrams(GameTestHelper h) {
        steamAndScram(h, BigMachine.RBMK_LARGE);
    }

    private static void steamAndScram(GameTestHelper h, BigMachine m) {
        BigMachineBlockEntity be = build(h, m);
        java.util.List<net.minecraft.world.level.ChunkPos> forced = new java.util.ArrayList<>();
        for (MultiblockStructure.Cell c : m.structure.cells(be.getBlockPos(), 0)) {
            net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(c.pos());
            if (!forced.contains(cp) && h.getLevel().setChunkForced(cp.x, cp.z, true)) forced.add(cp);
        }
        RbmkCore core = be.rbmk();
        check(core.N == RbmkCore.layout(m).N, "falsches Raster");
        check(core.start() != null, "Start mit leeren Schaechten gesperrt");
        for (int i = 0; i < core.L.N; i++) {
            int t = typ(core.L.DX[i], core.L.DZ[i]);
            check(core.use(i, new ItemStack(RbmkCore.item(t)), false).consume() == 1, "Einsatz " + i + " nicht gesetzt");
            if (t == RbmkCore.FUEL) check(core.use(i, new ItemStack(ReactorRegistry.FUEL_ROD.get()), false).consume() == 1, "Brennkanal " + i + " nicht beladen");
        }
        check(core.filled() == core.L.N, "nicht alle Schaechte belegt");
        check(core.use(0, new ItemStack(RbmkCore.item(RbmkCore.GRAPHITE)), false).consume() == 0, "belegter Schacht nimmt zweiten Einsatz");
        for (String p : core.L.WATER_IN) {
            check(be.tank(p).fill(new FluidStack(ModFluids.FEEDWATER.source.get(), 32000), IFluidHandler.FluidAction.EXECUTE) == 32000, p + " nimmt kein Speisewasser");
        }
        h.runAfterDelay(40, () -> {
            check(be.isFormed(), "RBMK nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            check(core.start() == null, "Start trotz voller Schaechte gesperrt");
            core.setRodTarget(0);
        });
        h.runAfterDelay(500, () -> {
            check(core.power() > 0.005f && core.steamRate() > 0, "kein Dampf (Leistung " + core.power() + ", Reaktivitaet " + core.reactivity() + ")");
            int steam = 0;
            for (String p : core.L.STEAM_OUT) steam += be.tank(p).getFluidAmount();
            check(steam > 0 && be.tank(core.L.STEAM_OUT[0]).getFluid().is(ModFluids.WET_STEAM.source.get()), "kein Nassdampf in den Ausgaengen");
            check(core.rodAverage(RbmkCore.SCRAM) < 0.01f, "Notstaebe nicht draussen");
            core.scram();
        });
        h.runAfterDelay(1000, () -> {
            check(core.rodAverage(RbmkCore.SCRAM) > 0.99f && core.rodAverage(RbmkCore.CONTROL) > 0.99f, "AZ-5: Staebe nicht drin");
            check(core.reactivity() < 0, "AZ-5: Reaktivitaet nicht negativ (" + core.reactivity() + ")");
            check(!core.destroyed() && core.maxTemp() < RbmkCore.RUPTURE, "Kanal gerissen");
            for (net.minecraft.world.level.ChunkPos cp : forced) h.getLevel().setChunkForced(cp.x, cp.z, false);
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "rbmk_sink", timeoutTicks = 400)
    public static void rbmkInsertSinksOnlyOnClick(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        RbmkCore core = be.rbmk();
        h.runAfterDelay(40, () -> {
            check(be.isFormed(), "RBMK nicht aufgebaut");
            BlockPos cell = be.rbmkCell(0);
            java.util.List<net.minecraft.world.level.block.state.BlockState> load = new java.util.ArrayList<>(com.sqc.nuclearsq.machine.big.RbmkInsertBlock.states(RbmkCore.GRAPHITE));
            java.util.List<net.minecraft.nbt.CompoundTag> tags = new java.util.ArrayList<>();
            check(com.sqc.nuclearsq.machine.big.RbmkDock.give(h.getLevel(), cell, load, tags) == null, "Kran legt Einsatz sofort in den Kanal");
            check(core.type(0) == RbmkCore.EMPTY, "Kanal schon belegt");
            com.sqc.nuclearsq.machine.big.RbmkInsertBlock.place(h.getLevel(), cell.above(), com.sqc.nuclearsq.machine.big.RbmkInsert.fresh(RbmkCore.GRAPHITE));
            BlockPos head = cell.above(com.sqc.nuclearsq.machine.big.RbmkInsert.CELLS);
            check(com.sqc.nuclearsq.machine.big.RbmkDock.lower(h.getLevel(), head), "Einziehen nicht gestartet");
            check(core.type(0) == RbmkCore.GRAPHITE && core.sinking(0, h.getLevel().getGameTime()), "Einsatz faehrt nicht ein");
            check(h.getLevel().getBlockState(head).isAir(), "Saeule steht noch");
        });
        h.runAfterDelay(40 + RbmkCore.SINK_TICKS + 5, () -> {
            check(!core.sinking(0, h.getLevel().getGameTime()), "Einsatz faehrt noch");
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "rbmk_melt", timeoutTicks = 200)
    public static void rbmkWithoutWaterBlowsItsLid(GameTestHelper h) {
        melts(h, BigMachine.RBMK);
    }

    @GameTest(template = "floor", batch = "rbmk_melt_medium", timeoutTicks = 200)
    public static void rbmkMediumWithoutWaterBlowsItsLid(GameTestHelper h) {
        melts(h, BigMachine.RBMK_MEDIUM);
    }

    @GameTest(template = "floor", batch = "rbmk_melt_large", timeoutTicks = 200)
    public static void rbmkLargeWithoutWaterBlowsItsLid(GameTestHelper h) {
        melts(h, BigMachine.RBMK_LARGE);
    }

    @GameTest(template = "floor", batch = "rbmk_rescue", timeoutTicks = 200)
    public static void rbmkWaterStopsTheMeltdown(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        RbmkCore core = hot(be);
        int t = 0;
        while (core.count(RbmkCore.BROKEN) < 5 && t < 72000) run(h, be, core, t++, false);
        check(core.count(RbmkCore.BROKEN) >= 5, "kein Kanal gerissen");
        core.scram();
        for (int k = 0; k < 24000; k++) run(h, be, core, k, true);
        check(core.jumping() == 0 && !core.destroyed(), "Deckel fliegt trotz Wasser");
        check(core.avgTemp() < RbmkCore.SMOLDER, "Kern kuehlt mit Wasser nicht ab (" + core.avgTemp() + ")");
        remove(h, be);
        h.succeed();
    }

    @GameTest(template = "floor", batch = "rbmk_partial", timeoutTicks = 200)
    public static void rbmkPartialRuptureBurnsThrough(GameTestHelper h) {
        partial(h, BigMachine.RBMK, false);
    }

    @GameTest(template = "floor", batch = "rbmk_partial_large", timeoutTicks = 200)
    public static void rbmkLargePartialRuptureBurnsThrough(GameTestHelper h) {
        partial(h, BigMachine.RBMK_LARGE, false);
    }

    @GameTest(template = "floor", batch = "rbmk_partial_rescue", timeoutTicks = 200)
    public static void rbmkPartialRuptureCoolsWithWater(GameTestHelper h) {
        partial(h, BigMachine.RBMK, true);
    }

    private static void partial(GameTestHelper h, BigMachine m, boolean rescue) {
        BigMachineBlockEntity be = build(h, m);
        RbmkCore core = hot(be);
        core.setAuto(true);
        core.setPowerTarget(100);
        java.util.Map<String, net.neoforged.neoforge.fluids.capability.templates.FluidTank> tanks = new java.util.HashMap<>();
        for (String p : core.L.WATER_IN) tanks.put(p, new net.neoforged.neoforge.fluids.capability.templates.FluidTank(32000));
        for (String p : core.L.STEAM_OUT) tanks.put(p, new net.neoforged.neoforge.fluids.capability.templates.FluidTank(32000));
        int full = 0, t = 0, end = -1, fuel = core.count(RbmkCore.FUEL);
        for (; t < 16000 && core.jumping() == 0; t++) {
            for (String p : core.L.STEAM_OUT) tanks.get(p).setFluid(FluidStack.EMPTY);
            if (end < 0 && core.count(RbmkCore.BROKEN) > 0 && core.power() < 0.01f) {
                end = t;
                check(core.count(RbmkCore.FUEL) > fuel / 10, "alle Kanaele gerissen");
            }
            if (t == 4000) for (String p : core.L.WATER_IN) tanks.get(p).setFluid(FluidStack.EMPTY);
            int left = t < 4000 ? 32000 * core.L.WATER_IN.length : end < 0 || rescue ? full * 3 / 10 : 0;
            for (String p : core.L.WATER_IN) if (left > 0) left -= tanks.get(p).fill(new FluidStack(ModFluids.FEEDWATER.source.get(), left), IFluidHandler.FluidAction.EXECUTE);
            int made = core.tick(h.getLevel(), be::rbmkCell, tanks, be.machine().extra("fe_per_channel"), null);
            if (t < 4000) full = made;
        }
        NuclearSQ.LOGGER.info("{} teilweise gerissen, Wasser {}: Leistung weg nach {} s, Ende {} s, Mittel {}, gerissen {}/{}", m, rescue, end / 20, t / 20, core.avgTemp(), core.count(RbmkCore.BROKEN), fuel);
        check(end > 0, "kein teilweiser Riss");
        check(rescue ? core.jumping() == 0 && core.maxTemp() < RbmkCore.SMOLDER : core.jumping() > 0, "falsches Ende (Mittel " + core.avgTemp() + ")");
        remove(h, be);
        h.succeed();
    }

    private static void melts(GameTestHelper h, BigMachine m) {
        BigMachineBlockEntity be = build(h, m);
        RbmkCore core = hot(be);
        int t = 0, first = -1;
        while (core.jumping() == 0 && t < 72000) {
            run(h, be, core, t++, false);
            if (first < 0 && core.count(RbmkCore.BROKEN) > 0) first = t;
            if (first > 0 && t % 20 == 0) check(springs(core), "gerissene Staebe springen nach " + (t - first) + " Ticks nicht");
        }
        NuclearSQ.LOGGER.info("{}: erster Riss {} s, Staebe springen {} s, Mittel {}, Hoechstwert {}, gerissen {}", m, first / 20, t / 20, core.avgTemp(), core.maxTemp(), core.count(RbmkCore.BROKEN));
        check(first > 0, "kein Kanal gerissen");
        check(core.jumping() > 0, "Deckel fliegt nie (Mittel " + core.avgTemp() + ")");
        check(t - first > 200, "vom ersten Riss bis zum Springen nur " + (t - first) + " Ticks");
        check(core.start() != null, "Start waehrend die Staebe springen");
        for (int k = 2; k < RbmkCore.JUMP_TICKS; k++) run(h, be, core, k, false);
        check(!core.destroyed(), "Deckel fliegt zu frueh");
        float in = RbmkCore.hop(core.L, core.L.index(0, 0), 10f), out = RbmkCore.hop(core.L, 0, 10f);
        check(in > 0f && out == 0f, "Staebe springen nicht zuerst in der Mitte");
        remove(h, be);
        h.succeed();
    }

    private static boolean springs(RbmkCore core) {
        byte[] v = core.view();
        int[] src = RbmkCore.sources(core.L, v);
        for (int i = 0; i < core.N; i++) {
            if (core.type(i) != RbmkCore.BROKEN) continue;
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int n = core.L.index(core.L.DX[i] + o[0], core.L.DZ[i] + o[1]);
                if (n >= 0 && src[n] < 0) return false;
            }
            float lo = 99f, hi = 0f;
            for (int t = 0; t < 20; t++) {
                float up = RbmkCore.loose(core.L, v, src, i, t);
                lo = Math.min(lo, up);
                hi = Math.max(hi, up);
            }
            if (lo <= 0f || hi - lo < 0.2f) return false;
        }
        return true;
    }

    private static void remove(GameTestHelper h, BigMachineBlockEntity be) {
        java.util.List<MultiblockStructure.Cell> cells = be.machine().structure.cells(be.getBlockPos(), 0);
        h.getLevel().removeBlock(be.getBlockPos(), false);
        for (MultiblockStructure.Cell c : cells) h.getLevel().removeBlock(c.pos(), false);
    }

    private static RbmkCore hot(BigMachineBlockEntity be) {
        RbmkCore core = be.rbmk();
        for (int i = 0; i < core.L.N; i++) {
            int t = Math.hypot(core.L.DX[i], core.L.DZ[i]) > core.L.HALF - 1.5 ? RbmkCore.GRAPHITE : typ(core.L.DX[i] % 4, core.L.DZ[i] % 4);
            core.use(i, new ItemStack(RbmkCore.item(t)), false);
            if (t == RbmkCore.FUEL) core.use(i, new ItemStack(ReactorRegistry.FUEL_ROD.get()), false);
        }
        check(core.start() == null, "Start gesperrt");
        core.setRodTarget(0);
        return core;
    }

    private static void run(GameTestHelper h, BigMachineBlockEntity be, RbmkCore core, int t, boolean water) {
        java.util.Map<String, net.neoforged.neoforge.fluids.capability.templates.FluidTank> tanks = new java.util.HashMap<>();
        for (String p : core.L.WATER_IN) {
            var tank = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(32000);
            if (water) tank.setFluid(new FluidStack(ModFluids.FEEDWATER.source.get(), 32000));
            tanks.put(p, tank);
        }
        for (String p : core.L.STEAM_OUT) tanks.put(p, new net.neoforged.neoforge.fluids.capability.templates.FluidTank(32000));
        core.tick(h.getLevel(), be::rbmkCell, tanks, be.machine().extra("fe_per_channel"), null);
    }
}
