package com.sqc.nuclearsq.gametest;

import java.util.HashSet;
import java.util.Set;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.LoopTestBuild;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RbmkExamplePlantTests {
    private RbmkExamplePlantTests() {}

    private static final String[] MODULES = {"map", "gauge", "rec", "alarm", "mon1", "mon2", "rods", "main", "pumps", "aux", "screen"};
    private static final int START = 600, SETTLE = 6000, WATCH = 1200;

    private static BigMachineBlockEntity machine(GameTestHelper h, LoopTestBuild.Result r, String key) {
        BlockPos p = r.anchors().get(key);
        if (p == null || !(h.getLevel().getBlockEntity(p) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("Anlage fehlt: " + key);
        if (!be.isFormed()) throw new GameTestAssertException("Anlage nicht aufgebaut: " + key);
        return be;
    }

    @GameTest(template = "floor", batch = "rbmk_plant", timeoutTicks = START + SETTLE + WATCH + 800)
    public static void rbmkExamplePlantRunsSteady(GameTestHelper h) {
        steady(h, "rbmk", RbmkCore.SMALL, "tur_w0");
    }

    @GameTest(template = "floor", batch = "rbmk_plant_medium", timeoutTicks = START + SETTLE + WATCH + 800)
    public static void rbmkMediumPlantRunsSteady(GameTestHelper h) {
        steady(h, "rbmk_medium", RbmkCore.MEDIUM, "tur_w0");
    }

    @GameTest(template = "floor", batch = "rbmk_plant_large", timeoutTicks = START + SETTLE + WATCH + 800)
    public static void rbmkLargePlantRunsSteady(GameTestHelper h) {
        steady(h, "rbmk_large", RbmkCore.LARGE, "tur_w0", "tur_w1", "tur_e0", "tur_e1");
    }

    private static void steady(GameTestHelper h, String name, RbmkCore.Layout layout, String... turbines) {
        BlockPos origin = h.absolutePos(new BlockPos(80, 60, 40));
        BlockPos[] box = LoopTestBuild.bounds(name, origin);
        Set<Long> chunks = new HashSet<>();
        for (int x = (box[0].getX() - 2) >> 4; x <= (box[1].getX() + 2) >> 4; x++) {
            for (int z = (box[0].getZ() - 2) >> 4; z <= (box[1].getZ() + 2) >> 4; z++) chunks.add(ChunkPos.asLong(x, z));
        }
        for (long c : chunks) h.getLevel().setChunkForced(ChunkPos.getX(c), ChunkPos.getZ(c), true);
        LoopTestBuild.Result r = LoopTestBuild.build(h.getLevel(), origin, name);
        Runnable release = () -> {
            LoopTestBuild.remove(h.getLevel(), origin, name, r);
            for (long c : chunks) h.getLevel().setChunkForced(ChunkPos.getX(c), ChunkPos.getZ(c), false);
        };
        float[] band = {Float.MAX_VALUE, 0f, 0f, 1f, 0f};
        int[] tick = {0};
        int[] turb = new int[turbines.length];
        h.onEachTick(() -> {
            ++tick[0];
            for (var a : r.anchors().entrySet()) {
                if (a.getKey().startsWith("akku") && h.getLevel().getBlockEntity(a.getValue()) instanceof BigMachineBlockEntity b && b.energy() != null)
                    b.energy().setStored(Math.min(b.energy().getEnergyStored(), b.energy().getMaxEnergyStored() / 2));
            }
            if (!(h.getLevel().getBlockEntity(r.anchors().get("hull")) instanceof BigMachineBlockEntity hull) || hull.rbmk() == null) return;
            RbmkCore core = hull.rbmk();
            for (int k = 0; k < turbines.length; k++) {
                if (h.getLevel().getBlockEntity(r.anchors().get(turbines[k])) instanceof TurbineControllerBlockEntity t) turb[k] = Math.max(turb[k], t.lastMb());
            }
            if (tick[0] < START + SETTLE || tick[0] > START + SETTLE + WATCH) return;
            band[0] = Math.min(band[0], core.power());
            band[1] = Math.max(band[1], core.power());
            band[2] = Math.max(band[2], core.maxTemp());
            band[3] = Math.min(band[3], core.waterRatio());
            band[4] = Math.max(band[4], core.dumped());
        });
        h.runAfterDelay(START, () -> {
            try {
                BigMachineBlockEntity hull = machine(h, r, "hull");
                RbmkCore core = hull.rbmk();
                if (core.started() || core.state() != RbmkCore.STANDBY) throw new GameTestAssertException("RBMK steht nicht bereit: " + core.stateKey());
                for (String m : MODULES) if (machine(h, r, m).rbmkHull() != hull) throw new GameTestAssertException("Modul " + m + " haengt nicht am RBMK");
                int feed = 0;
                for (String p : layout.WATER_IN) feed += hull.tank(p).getFluidAmount();
                if (feed <= 0) throw new GameTestAssertException("kein Speisewasser am RBMK");
                core.setPowerTarget(100);
                core.setAuto(true);
                if (core.start() != null) throw new GameTestAssertException("Start gesperrt");
            } catch (RuntimeException e) {
                release.run();
                throw e;
            }
        });
        h.runAfterDelay(START + SETTLE + WATCH + 1, () -> {
            try {
                BigMachineBlockEntity hull = machine(h, r, "hull");
                RbmkCore core = hull.rbmk();
                if (core.destroyed() || core.count(RbmkCore.BROKEN) > 0) throw new GameTestAssertException("Kanal gerissen");
                if (band[0] < 0.9f || band[1] > 1.1f) throw new GameTestAssertException("Leistung schwankt zwischen " + band[0] + " und " + band[1]);
                if (band[2] > 450f) throw new GameTestAssertException("Kanal zu heiss: " + band[2]);
                if (band[3] < 0.95f) throw new GameTestAssertException("Speisewasser reicht nicht: " + band[3]);
                if (band[4] > 0f) throw new GameTestAssertException("Turbinen schaffen den Dampf nicht: " + band[4]);
                for (int k = 0; k < turbines.length; k++) {
                    String t = turbines[k];
                    if (!(h.getLevel().getBlockEntity(r.anchors().get(t)) instanceof TurbineControllerBlockEntity tur) || !tur.isFormed())
                        throw new GameTestAssertException("Turbine nicht aufgebaut: " + t);
                    if (turb[k] < 500) throw new GameTestAssertException("Turbine bekommt zu wenig Dampf: " + t);
                }
                hull.rbmkDesk().click(net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(h.getLevel()), machine(h, r, "main"),
                        com.sqc.nuclearsq.machine.big.RbmkDesk.index("btn.2"), false, new double[3]);
            } catch (RuntimeException e) {
                release.run();
                throw e;
            }
        });
        h.runAfterDelay(START + SETTLE + WATCH + 500, () -> {
            try {
                BigMachineBlockEntity hull = machine(h, r, "hull");
                RbmkCore core = hull.rbmk();
                if (core.count(RbmkCore.BROKEN) > 0 || core.maxTemp() > 450f) throw new GameTestAssertException("nach Turbinen-Schnellschluss zu heiss: " + core.maxTemp());
                if (core.waterRatio() < 0.95f) throw new GameTestAssertException("nach Turbinen-Schnellschluss fehlt Speisewasser: " + core.waterRatio());
                if (core.dumped() <= 0) throw new GameTestAssertException("Abblasventil-Automatik blaest nicht ab");
                core.scram();
                h.succeed();
            } finally {
                release.run();
            }
        });
    }
}
