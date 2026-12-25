package com.sqc.nuclearsq.gametest;

import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkDock;
import com.sqc.nuclearsq.machine.big.RbmkInsert;
import com.sqc.nuclearsq.machine.big.RbmkInsertBlock;
import com.sqc.nuclearsq.machine.big.RbmkPlant;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reactor.FuelSort;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RbmkPlantTests {
    private RbmkPlantTests() {}

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 2, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be) || be.rbmkPlant() == null) throw new GameTestAssertException(m + ": kein BlockEntity");
        return be;
    }

    private static void check(boolean ok, String msg) {
        if (!ok) throw new GameTestAssertException(msg);
    }

    @GameTest(template = "floor", batch = "rbmk_plant_1", timeoutTicks = 1100)
    public static void rbmkAssemblyPlantBuildsFuelChannel(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.RBMK_ASSEMBLY_PLANT);
        RbmkPlant p = be.rbmkPlant();
        for (int i = 0; i < RbmkInsert.CELLS; i++) h.getLevel().setBlockAndUpdate(RbmkPlant.spot(be).above(i), Blocks.AIR.defaultBlockState());
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        p.input().setStackInSlot(4, new ItemStack(RbmkCore.item(RbmkCore.FUEL)));
        p.input().setStackInSlot(0, new ItemStack(FuelSort.URANIUM.core(), FuelSort.CORES_PER_HULL));
        h.runAfterDelay(40, () -> check(be.isFormed(), "Montage nicht aufgebaut (" + be.matched() + "/" + be.total() + ")"));
        h.runAfterDelay(900, () -> {
            BlockPos head = RbmkPlant.spot(be).above(RbmkInsert.CELLS - 1);
            check(RbmkInsertBlock.column(h.getLevel(), head), "kein Einsatz an der Kran-Stelle (Status " + p.status() + ")");
            RbmkInsert ins = RbmkInsertBlock.read(h.getLevel(), head);
            check(ins != null && ins.fuelKind() && ins.fuel() == RbmkCore.FUEL_UNIT, "Brennkanal nicht beladen");
            check(p.input().getStackInSlot(0).isEmpty() && p.input().getStackInSlot(4).isEmpty(), "Zutaten nicht verbraucht");
            check(p.status() == RbmkPlant.PICKUP, "Montage wartet nicht auf den Kran");
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "rbmk_plant_2", timeoutTicks = 1000)
    public static void rbmkDisassemblyPlantScrapsSpentChannel(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.RBMK_DISASSEMBLY_PLANT);
        RbmkPlant p = be.rbmkPlant();
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        h.runAfterDelay(40, () -> {
            check(be.isFormed(), "Zerlegung nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            RbmkInsertBlock.place(h.getLevel(), RbmkPlant.spot(be), new RbmkInsert(RbmkCore.FUEL, 0, FuelSort.URANIUM, true, false, 0));
        });
        h.runAfterDelay(800, () -> {
            check(RbmkInsertBlock.free(h.getLevel(), RbmkPlant.spot(be)), "Einsatz nicht eingezogen (Status " + p.status() + ")");
            int n = 0;
            boolean channel = false;
            for (int i = 0; i < 8; i++) {
                ItemStack st = p.output().getStackInSlot(i);
                n += st.getCount();
                if (RbmkCore.typeOf(st) == RbmkCore.FUEL) channel = true;
            }
            check(channel, "kein leerer Brennkanal ausgegeben");
            check(n == 1 + RbmkPlant.SCRAP, "falsche Teile (" + n + ")");
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "rbmk_plant_3", timeoutTicks = 800)
    public static void rbmkPoolCoolsInsertFromCrane(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.RBMK_POOL);
        RbmkPlant p = be.rbmkPlant();
        h.runAfterDelay(40, () -> {
            check(be.isFormed(), "Becken nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            BlockPos cell = RbmkPlant.slotCell(be, be.formedRot(), 7);
            List<BlockState> load = new ArrayList<>(RbmkInsertBlock.states(RbmkCore.FUEL));
            List<CompoundTag> tags = new ArrayList<>();
            tags.add(RbmkInsertBlock.headTag(new RbmkInsert(RbmkCore.FUEL, 0, FuelSort.URANIUM, true, false, 200)));
            while (tags.size() < load.size()) tags.add(new CompoundTag());
            check("".equals(RbmkDock.give(h.getLevel(), cell, load, tags)), "Kran kann nicht ins Becken setzen");
            check(load.isEmpty() && p.slot(7) != null && p.slot(7).hot(), "Einsatz nicht im Becken");
        });
        h.runAfterDelay(200, () -> {
            check(p.slot(7).hot(), "Becken kuehlt ohne Wasser");
            be.tank("water_in").fill(new FluidStack(Fluids.WATER, 16000), IFluidHandler.FluidAction.EXECUTE);
        });
        h.runAfterDelay(560, () -> {
            check(!p.slot(7).hot(), "Einsatz nicht abgeklungen (" + p.slot(7).decay() + ")");
            List<BlockState> load = new ArrayList<>();
            List<CompoundTag> tags = new ArrayList<>();
            check("".equals(RbmkDock.take(h.getLevel(), RbmkPlant.slotCell(be, be.formedRot(), 7), load, tags)), "Kran kann nicht aus dem Becken nehmen");
            check(load.size() == RbmkInsert.CELLS && p.slot(7) == null, "Einsatz nicht am Haken");
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "rbmk_pool_medium", timeoutTicks = 800)
    public static void rbmkPoolMediumCoolsInsertFromCrane(GameTestHelper h) {
        poolCools(h, BigMachine.RBMK_POOL_MEDIUM, "water_in");
    }

    @GameTest(template = "floor", batch = "rbmk_pool_large", timeoutTicks = 800)
    public static void rbmkPoolLargeCoolsInsertFromSecondPort(GameTestHelper h) {
        poolCools(h, BigMachine.RBMK_POOL_LARGE, "water_in_2");
    }

    private static void poolCools(GameTestHelper h, BigMachine m, String port) {
        BigMachineBlockEntity be = build(h, m);
        List<net.minecraft.world.level.ChunkPos> forced = new ArrayList<>();
        for (MultiblockStructure.Cell c : m.structure.cells(be.getBlockPos(), 0)) {
            net.minecraft.world.level.ChunkPos cp = new net.minecraft.world.level.ChunkPos(c.pos());
            if (!forced.contains(cp) && h.getLevel().setChunkForced(cp.x, cp.z, true)) forced.add(cp);
        }
        RbmkPlant p = be.rbmkPlant();
        int last = RbmkPlant.slots(m) - 1;
        check(p.poolView().length == RbmkPlant.slots(m), "falsche Platzzahl");
        h.runAfterDelay(40, () -> {
            check(be.isFormed(), m + " nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            BlockPos cell = RbmkPlant.slotCell(be, be.formedRot(), last);
            check(RbmkPlant.findPool(h.getLevel(), cell) != null, "Platz " + last + " nicht gefunden");
            List<BlockState> load = new ArrayList<>(RbmkInsertBlock.states(RbmkCore.FUEL));
            List<CompoundTag> tags = new ArrayList<>();
            tags.add(RbmkInsertBlock.headTag(new RbmkInsert(RbmkCore.FUEL, 0, FuelSort.URANIUM, true, false, 200)));
            while (tags.size() < load.size()) tags.add(new CompoundTag());
            check("".equals(RbmkDock.give(h.getLevel(), cell, load, tags)), "Kran kann nicht ins Becken setzen");
            check(load.isEmpty() && p.slot(last) != null && p.slot(last).hot(), "Einsatz nicht im Becken");
        });
        h.runAfterDelay(200, () -> {
            check(p.slot(last).hot(), "Becken kuehlt ohne Wasser");
            be.tank(port).fill(new FluidStack(Fluids.WATER, 16000), IFluidHandler.FluidAction.EXECUTE);
        });
        h.runAfterDelay(560, () -> {
            check(!p.slot(last).hot(), "Einsatz nicht abgeklungen (" + p.slot(last).decay() + ")");
            for (net.minecraft.world.level.ChunkPos cp : forced) h.getLevel().setChunkForced(cp.x, cp.z, false);
            h.succeed();
        });
    }
}
