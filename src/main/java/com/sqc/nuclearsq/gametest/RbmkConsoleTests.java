package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkDesk;
import com.sqc.nuclearsq.machine.big.RbmkDeskReach;
import com.sqc.nuclearsq.machine.big.RbmkLayout;
import com.sqc.nuclearsq.machine.big.RbmkMenu;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RbmkConsoleTests {
    private RbmkConsoleTests() {}

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m, BlockPos at) {
        BlockPos ctrl = h.absolutePos(at).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m + ": kein BlockEntity");
        return be;
    }

    private static BlockPos port(BigMachineBlockEntity be, String name) {
        for (BigMachine.Port p : be.machine().ports) if (p.name().equals(name)) return be.machine().structure.world(be.getBlockPos(), 0, p.x(), p.y(), p.z());
        throw new GameTestAssertException("kein Port " + name);
    }

    private static void cable(GameTestHelper h, BlockPos a, BlockPos b) {
        Block cable = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "data_cable_sqc"));
        BlockPos p = a.relative(net.minecraft.core.Direction.SOUTH);
        java.util.List<BlockPos> path = new java.util.ArrayList<>();
        BlockPos end = b.relative(net.minecraft.core.Direction.NORTH);
        while (p.getY() != end.getY()) { path.add(p); p = p.above(Integer.signum(end.getY() - p.getY())); }
        while (p.getX() != end.getX()) { path.add(p); p = p.east(Integer.signum(end.getX() - p.getX())); }
        while (p.getZ() != end.getZ()) { path.add(p); p = p.south(Integer.signum(end.getZ() - p.getZ())); }
        path.add(end);
        for (BlockPos c : path) h.getLevel().setBlockAndUpdate(c, cable.defaultBlockState());
    }

    private static RbmkDesk.View view(GameTestHelper h, BigMachineBlockEntity be) {
        CompoundTag g = be.getUpdateTag(h.getLevel().registryAccess()).getCompound("geo");
        return g.contains("rbmkd") ? new RbmkDesk.View(g.getCompound("rbmkd")) : null;
    }

    private static void picks(BigMachineBlockEntity be) {
        RbmkLayout L = RbmkLayout.of(be.machine());
        BlockPos c = be.getBlockPos();
        StringBuilder bad = new StringBuilder();
        int miss = 0;
        float[] bx = L.box;
        for (int i = 0; i < L.size(); i++) {
            double x = (bx[i * 6] + bx[i * 6 + 3]) / 2, y = (bx[i * 6 + 1] + bx[i * 6 + 4]) / 2, z = (bx[i * 6 + 2] + bx[i * 6 + 5]) / 2;
            int rg = Math.max(0, L.region[i]);
            double[] w = RbmkDesk.tilted(L, rg, x, y, z);
            Vec3 at = new Vec3(c.getX() + w[0], c.getY() + w[1], c.getZ() + w[2]);
            boolean ok = false;
            for (double[] e : new double[][] {RbmkDesk.tilted(L, rg, x, y, z - 0.6), RbmkDesk.tilted(L, rg, x, y + 0.6, z)}) {
                ok |= RbmkDesk.pick(be, new Vec3(c.getX() + e[0], c.getY() + e[1], c.getZ() + e[2]), at, null) == L.ids[i];
            }
            if (!ok) {
                miss++;
                if (bad.length() < 300) bad.append(RbmkDesk.IDS[L.ids[i]]).append(' ');
            }
            if (RbmkDeskReach.center(be, L.ids[i]).distanceTo(at) > 1e-3) throw new GameTestAssertException(be.machine() + ": Mitte falsch fuer " + RbmkDesk.IDS[L.ids[i]]);
        }
        if (miss > 0) throw new GameTestAssertException(be.machine() + ": " + miss + " Bedienteile nicht treffbar: " + bad);
    }

    @GameTest(template = "floor", batch = "rbmk_modules", timeoutTicks = 400)
    public static void rbmkModulesShareHullDesk(GameTestHelper h) {
        BigMachineBlockEntity hull = build(h, BigMachine.RBMK, new BlockPos(2, 2, 12));
        BigMachineBlockEntity main = build(h, BigMachine.RBMK_MAIN_DESK, new BlockPos(2, 2, 2));
        BigMachineBlockEntity rods = build(h, BigMachine.RBMK_ROD_DESK, new BlockPos(7, 2, 2));
        BigMachineBlockEntity screen = build(h, BigMachine.RBMK_SCREEN_DESK, new BlockPos(12, 2, 2));
        BlockPos b = port(hull, "data");
        cable(h, port(main, "data"), b);
        cable(h, port(rods, "data"), b);
        h.runAfterDelay(80, () -> {
            if (main.rbmkHull() != hull || rods.rbmkHull() != hull) throw new GameTestAssertException("Modul findet die Huelle nicht");
            if (screen.rbmkHull() != null || view(h, screen) != null) throw new GameTestAssertException("Modul ohne Kabel hat einen Zustand");
            if (main.rbmkPanelDesk() != hull.rbmkDesk() || rods.rbmkPanelDesk() != hull.rbmkDesk()) throw new GameTestAssertException("Modul nutzt nicht das Pult der Huelle");
            if (!"running".equals(main.stateKey()) || !"unconnected".equals(screen.stateKey())) throw new GameTestAssertException("Modulstatus falsch");
            picks(main);
            picks(rods);
            picks(screen);
            ServerPlayer sp = FakePlayerFactory.getMinecraft(h.getLevel());
            double[] at = new double[3];
            RbmkDesk d = hull.rbmkDesk();
            int v0 = d.version();
            d.click(sp, main, RbmkDesk.index("az5"), false, at);
            if (hull.rbmk() == null || !hull.rbmk().az5()) throw new GameTestAssertException("AZ-5 am Modul wirkt nicht");
            if (d.version() == v0) throw new GameTestAssertException("Pultversion steigt nicht");
            d.click(sp, rods, RbmkDesk.index("rot.0.3"), false, at);
            if (d.pos("rot.0.3") != 2) throw new GameTestAssertException("Drehwaehler am Stabpult dreht nicht");
            RbmkDesk.View vm = view(h, main), vr = view(h, rods);
            if (vm == null || vr == null) throw new GameTestAssertException("Modul sendet keinen Pultzustand");
            if (vm.pos("rot.0.3") != 2 || vr.pos("rot.0.3") != 2 || !java.util.Arrays.equals(vm.log, vr.log))
                throw new GameTestAssertException("Module zeigen nicht denselben Zustand");
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "rbmk_marks", timeoutTicks = 400)
    public static void rbmkMarksFromMapAndTerminal(GameTestHelper h) {
        BigMachineBlockEntity hull = build(h, BigMachine.RBMK, new BlockPos(2, 2, 12));
        BigMachineBlockEntity map = build(h, BigMachine.RBMK_CORE_MAP_PANEL, new BlockPos(2, 2, 2));
        cable(h, port(map, "data"), port(hull, "data"));
        h.runAfterDelay(80, () -> {
            if (map.rbmkHull() != hull) throw new GameTestAssertException("Kernkarte findet die Huelle nicht");
            picks(map);
            ServerPlayer sp = FakePlayerFactory.getMinecraft(h.getLevel());
            RbmkDesk d = hull.rbmkDesk();
            int a = RbmkCore.SMALL.index(1, 0), b = RbmkCore.SMALL.index(-2, 3);
            d.click(sp, map, RbmkDesk.index("mk." + a), false, new double[3]);
            if (!d.marked().get(a) || d.marked().cardinality() != 1) throw new GameTestAssertException("Kernkarte markiert nicht");
            RbmkMenu.command(sp, hull, RbmkMenu.MARK, b * 2);
            RbmkMenu.command(sp, hull, RbmkMenu.MARK, RbmkCore.SMALL.N * 2);
            RbmkMenu.command(sp, hull, RbmkMenu.MARK, -1);
            if (!d.marked().get(b) || d.marked().cardinality() != 2) throw new GameTestAssertException("Terminal markiert nicht");
            RbmkDesk.View v = view(h, map);
            if (v == null || !v.sel.get(a) || !v.sel.get(b)) throw new GameTestAssertException("Kernkarte zeigt die Markierung nicht");
            RbmkMenu.command(sp, hull, RbmkMenu.MARK, a * 2);
            RbmkMenu.command(sp, hull, RbmkMenu.MARK, b * 2);
            if (!d.marked().isEmpty()) throw new GameTestAssertException("Markierung geht nicht weg");
            h.succeed();
        });
    }
}
