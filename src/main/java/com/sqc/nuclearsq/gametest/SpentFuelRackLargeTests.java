package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigCrafterMenu;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RodShaft;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reactor.FuelRodBlockEntity;
import com.sqc.nuclearsq.reactor.FuelRodHeadBlock;
import com.sqc.nuclearsq.reactor.ReactorProps;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class SpentFuelRackLargeTests {
    private SpentFuelRackLargeTests() {}

    private static final int HEAD = 10, DRIVE_WAIT = 380;

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m, int water) {
        return build(h, m, water, new BlockPos(2, 1, 2));
    }

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m, int water, BlockPos min) {
        BlockPos ctrl = h.absolutePos(min).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein Controller");
        BlockPos top = h.absolutePos(min.above(m.structure.height()));
        for (int x = 0; x < m.structure.width(); x++)
            for (int z = 0; z < m.structure.depth(); z++)
                for (int y = 0; y < water; y++) h.getLevel().setBlock(top.offset(x, y, z), Blocks.WATER.defaultBlockState(), 2);
        return be;
    }

    private static void placeRod(GameTestHelper h, BigMachineBlockEntity be, int shaft) {
        BlockPos head = be.rodBase(be.shafts()[shaft]).above(HEAD);
        for (int i = 1; i <= FuelRodHeadBlock.ROD_BLOCKS; i++) {
            h.getLevel().setBlockAndUpdate(head.below(i), ReactorRegistry.FUEL_ROD_BLOCK.get().defaultBlockState()
                    .setValue(ReactorProps.ROD_FORMED, true).setValue(com.sqc.nuclearsq.multiblock.Waterlog.WATERLOGGED, true));
            if (h.getLevel().getBlockEntity(head.below(i)) instanceof FuelRodBlockEntity f) f.setRemaining(0);
        }
        h.getLevel().setBlockAndUpdate(head, ReactorRegistry.FUEL_ROD_HEAD.get().defaultBlockState()
                .setValue(ReactorProps.ROD_FORMED, true).setValue(com.sqc.nuclearsq.multiblock.Waterlog.WATERLOGGED, true));
    }

    private static void setCooling(GameTestHelper h, BigMachineBlockEntity be, int ticks) {
        var reg = h.getLevel().registryAccess();
        CompoundTag tag = be.saveWithoutMetadata(reg);
        int[] c = new int[be.machine().rackShafts()];
        java.util.Arrays.fill(c, ticks);
        tag.getCompound("crafter").putIntArray("cool", c);
        be.loadWithComponents(tag, reg);
    }

    @GameTest(template = "floor", batch = "rack_large", timeoutTicks = 500)
    public static void craneSeesBothRacks(GameTestHelper h) {
        BigMachineBlockEntity large = build(h, BigMachine.SPENT_FUEL_RACK_LARGE, 0, new BlockPos(2, 1, 2));
        BigMachineBlockEntity small = build(h, BigMachine.SPENT_FUEL_RACK, 0, new BlockPos(9, 1, 2));
        BlockPos a = h.absolutePos(new BlockPos(0, 1, 0)), b = h.absolutePos(new BlockPos(14, 1, 10));
        int x0 = Math.min(a.getX(), b.getX()), z0 = Math.min(a.getZ(), b.getZ()), x1 = Math.max(a.getX(), b.getX()), z1 = Math.max(a.getZ(), b.getZ());
        h.succeedWhen(() -> {
            var found = BigMachineBlockEntity.racksIn(h.getLevel(), x0, z0, x1, z1);
            if (!found.contains(large) || !found.contains(small)) throw new GameTestAssertException("Kran sieht " + found.size() + " Gestelle");
            if (large.shafts().length != 36 || small.shafts().length != 9) throw new GameTestAssertException("Schachtzahlen falsch");
            var far = BigMachineBlockEntity.racksIn(h.getLevel(), x0 + 500, z0, x1 + 500, z1);
            if (far.contains(large) || far.contains(small)) throw new GameTestAssertException("Gestell ausser Reichweite gefunden");
        });
    }

    @GameTest(template = "floor", batch = "rack_large", timeoutTicks = 500)
    public static void craneFieldFindsLateRackAtEdgeAndDeep(GameTestHelper h) {
        BigMachine m = BigMachine.SPENT_FUEL_RACK;
        BlockPos min = new BlockPos(3, 1, 3);
        BlockPos lo = h.absolutePos(min), hi = h.absolutePos(min.offset(m.w - 1, 0, m.d - 1));
        int rx0 = Math.min(lo.getX(), hi.getX()), rz0 = Math.min(lo.getZ(), hi.getZ());
        int rx1 = Math.max(lo.getX(), hi.getX()), rz1 = Math.max(lo.getZ(), hi.getZ());
        int x0 = rx1, x1 = rx1 + 60, z0 = rz0 - 66, z1 = rz0;
        BlockPos ctrl = lo.subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (BigMachineBlockEntity r : BigMachineBlockEntity.racksIn(h.getLevel(), x0, z0, x1, z1))
            if (r.getBlockPos().equals(ctrl)) throw new GameTestAssertException("Gestell vor dem Bau gefunden");
        BigMachineBlockEntity be = build(h, m, 0, min);
        int longZ0 = rz0 - 200;
        BlockPos hookFar = new BlockPos(x1, lo.getY() + 60, longZ0);
        h.succeedWhen(() -> {
            int[] f = be.footprint();
            if (f[0] != rx0 || f[1] != rz0 || f[2] != rx1 || f[3] != rz1) throw new GameTestAssertException("Grundflaeche falsch");
            if (!BigMachineBlockEntity.racksIn(h.getLevel(), x0, z0, x1, z1).contains(be)) throw new GameTestAssertException("Spaet gebautes Gestell am Feldrand fehlt");
            int range = com.sqc.nuclearsq.crane.CraneEndBlockEntity.RANGE;
            if (hookFar.distSqr(BlockPos.containing(be.coreCenter())) <= (long) range * range) throw new GameTestAssertException("Haken zu nah fuer den Test");
            if (!BigMachineBlockEntity.racksIn(h.getLevel(), x0, longZ0, x1, z1).contains(be)) throw new GameTestAssertException("Gestell tief und weit vom Haken fehlt");
            if (BigMachineBlockEntity.racksIn(h.getLevel(), x0 + 1, z0, x1 + 1, z1).contains(be)
                    || BigMachineBlockEntity.racksIn(h.getLevel(), x0, z0 - 1, x1, z1 - 1).contains(be))
                throw new GameTestAssertException("Gestell ausserhalb des Feldes gefunden");
        });
    }

    @GameTest(template = "floor", batch = "rack_large", timeoutTicks = 1000)
    public static void largeRackHas36ShaftsAndCoolsARod(GameTestHelper h) {
        BigMachine m = BigMachine.SPENT_FUEL_RACK_LARGE;
        BigMachineBlockEntity be = build(h, m, 5);
        if (be.shafts().length != 36 || m.rackShafts() != 36) throw new GameTestAssertException("Grosses Gestell hat " + be.shafts().length + " Schaechte");
        int filled = be.tank("water_in").fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
        if (filled != 8000) throw new GameTestAssertException("Zulauf nimmt " + filled + " mB");
        int shaft = 35;
        placeRod(h, be, shaft);
        h.runAfterDelay(DRIVE_WAIT, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("Grosses Gestell nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            RodShaft s = be.shafts()[shaft];
            if (s.headY() != HEAD) throw new GameTestAssertException("Stab nicht erkannt: " + s.headY());
            if (!s.locked() || !be.rackInPlace(shaft)) throw new GameTestAssertException("Stab nicht eingefahren: " + s.shown());
            for (int i = 0; i < 36; i++) {
                if (i != shaft && be.rackState(i) != BigCrafter.RackView.EMPTY) throw new GameTestAssertException("Schacht " + i + " nicht leer");
            }
            if (be.rackState(shaft) != BigCrafter.RackView.HOT) throw new GameTestAssertException("Stab nicht heiss");
            BigCrafter c = be.crafter();
            if (c.status() != BigCrafter.OK) throw new GameTestAssertException("Zustand " + c.status() + ", Saeule " + c.column());
            setCooling(h, be, c.coolTicks() - 3);
            h.runAfterDelay(40, () -> {
                if (be.rackState(shaft) != BigCrafter.RackView.COOLED) throw new GameTestAssertException("Stab nicht abgeklungen (" + be.crafter().status() + ")");
                if (!be.rackReleased(shaft)) throw new GameTestAssertException("Abgeklungener Stab nicht freigegeben");
                if (be.crafter().waterAmount() >= 8000) throw new GameTestAssertException("Kein Wasser verbraucht");
                if (be.tank("wastewater_out").getFluidAmount() <= 0 || !be.tank("wastewater_out").getFluid().is(com.sqc.nuclearsq.registry.ModFluids.WASTEWATER.source.get())) throw new GameTestAssertException("Kein Abwasser");
                h.succeed();
            });
        });
    }

    @GameTest(template = "floor", batch = "rack_large", timeoutTicks = 60)
    public static void smallRackKeepsNineShaftsAndOldSaves(GameTestHelper h) {
        BigMachine small = BigMachine.SPENT_FUEL_RACK, large = BigMachine.SPENT_FUEL_RACK_LARGE;
        if (!small.isSpentFuelRack() || !large.isSpentFuelRack()) throw new GameTestAssertException("Gestell nicht erkannt");
        if (small.rackShafts() != BigCrafter.SHAFTS || large.rackShafts() > BigCrafter.MAX_SHAFTS) throw new GameTestAssertException("Schachtzahlen falsch");
        BigMachineBlockEntity be = build(h, small, 0);
        if (be.shafts().length != 9) throw new GameTestAssertException("Kleines Gestell hat " + be.shafts().length + " Schaechte");
        var reg = h.getLevel().registryAccess();
        CompoundTag tag = be.saveWithoutMetadata(reg);
        tag.getCompound("crafter").putIntArray("cool", new int[]{1, 2, 3, 4, 5, 6, 7, 8, 9});
        be.loadWithComponents(tag, reg);
        int[] back = be.saveWithoutMetadata(reg).getCompound("crafter").getIntArray("cool");
        if (back.length != 9) throw new GameTestAssertException("Kleines Gestell speichert " + back.length + " Werte");
        int lastRow = BigCrafterMenu.SHAFT_Y + (large.rackSide() - 1) * BigCrafterMenu.shaftDy(large) + BigCrafterMenu.shaftH(large);
        if (BigCrafterMenu.rackInvY(large) <= lastRow) throw new GameTestAssertException("Inventar ueberdeckt die Schaechte");
        if (BigCrafterMenu.rackInvY(small) != BigCrafterMenu.RACK_INV_Y) throw new GameTestAssertException("Kleines Menue verschoben");
        if (8 + large.rackSide() * (BigCrafterMenu.shaftW(large) + 4) - 4 > BigCrafterMenu.W - 8) throw new GameTestAssertException("Schaechte zu breit");
        for (BigMachine r : new BigMachine[] {small, large})
            if (BigCrafterMenu.rackBarX(r) < 8 + 100 + 6 + 44 + 4) throw new GameTestAssertException("Rechte-Knopf ueberdeckt den Fortschritt: " + r.id);
        if (BigCrafterMenu.W - 8 - BigCrafterMenu.rackBarX(small) - 24 < 20) throw new GameTestAssertException("Fortschritt im kleinen Menue zu schmal");
        h.succeed();
    }
}
