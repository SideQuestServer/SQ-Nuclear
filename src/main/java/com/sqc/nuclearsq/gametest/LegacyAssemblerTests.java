package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.KitRegistry;
import com.sqc.nuclearsq.kit.LegacyAssembler;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class LegacyAssemblerTests {
    private LegacyAssemblerTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "legacy_assembler", timeoutTicks = 60)
    public static void oldAssemblerBecomesKitInChest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MachineKits.Placement pl = MachineKits.placement(MachineKits.def(BigMachine.EQUIPMENT_ASSEMBLER.id), h.absolutePos(new BlockPos(2, 2, 2)), Direction.SOUTH);
        MachineKits.place(level, pl);
        BlockPos ctrl = pl.anchor();
        if (!LegacyAssembler.convert(level, ctrl)) throw new GameTestAssertException("Assembler nicht umgewandelt");
        for (MultiblockStructure.Cell c : pl.cells()) {
            if (c.ok(level.getBlockState(c.pos()))) throw new GameTestAssertException("Bauteil bleibt bei " + c.pos());
        }
        for (BlockPos p : pl.shellCells()) {
            if (pl.def().shell() != null && level.getBlockState(p).is(pl.def().shell())) throw new GameTestAssertException("Huelle bleibt bei " + p);
        }
        for (BlockPos p : BlockPos.betweenClosed(ctrl.offset(-3, -1, -3), ctrl.offset(3, 6, 3))) {
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest
                    && chest.getItem(0).is(KitRegistry.KITS.get(BigMachine.EQUIPMENT_ASSEMBLER.id).get())) {
                h.succeed();
                return;
            }
        }
        throw new GameTestAssertException("Keine Kiste mit Assembler-Kit");
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldCoalGeneratorBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.COAL_GENERATOR);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldOreMillBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.ORE_MILL);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldHammerMillBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.HAMMER_MILL);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldPlateMillBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.PLATE_MILL);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldFuelCellBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.FUEL_CELL);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldGasGeneratorBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.GAS_GENERATOR);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldShaftGeneratorBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.SHAFT_GENERATOR);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldAcidPlantBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.ACID_PLANT);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldChemicalLabBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.CHEMICAL_LAB);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldHeavyWaterPlantBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.HEAVY_WATER_PLANT);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldPolymerPlantBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.POLYMER_PLANT);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldVitrificationPlantBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.VITRIFICATION_PLANT);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldElectrolyzerBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.ELECTROLYZER);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldDeuteriumSeparatorBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.DEUTERIUM_SEPARATOR);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldCrackerBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.CRACKER);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldKilnBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.KILN);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldBlastFurnaceBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.BLAST_FURNACE);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldFoundryBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.FOUNDRY);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldSlagCrusherBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.SLAG_CRUSHER);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldCncMillBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.CNC_MILL);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldSolderMachineBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.SOLDER_MACHINE);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldLeachingPlantBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.LEACHING_PLANT);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldUf6ConverterBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.UF6_CONVERTER);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldEnrichmentCentrifugeBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.ENRICHMENT_CENTRIFUGE);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldPelletFactoryBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.PELLET_FACTORY);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldBoricAcidPlantBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.BORIC_ACID_PLANT);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldCondenserBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.CONDENSER);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldEmergencyCoolingBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.EMERGENCY_COOLING);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldFeedwaterHeaterBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.FEEDWATER_HEATER);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldFeedwaterPumpBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.FEEDWATER_PUMP);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldHighPressureInjectionBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.HIGH_PRESSURE_INJECTION);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldHighPressurePumpBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.HIGH_PRESSURE_PUMP);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldIonExchangerBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.ION_EXCHANGER);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldMainCoolantPumpBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.MAIN_COOLANT_PUMP);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldPressurizerBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.PRESSURIZER);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldReheaterBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.REHEATER);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldSteamPurifierBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.STEAM_PURIFIER);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldSteamSeparatorBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.STEAM_SEPARATOR);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldCleanRoomBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.CLEAN_ROOM);
    }
    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldQuantumComputerBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.QUANTUM_COMPUTER);
    }

    @GameTest(template = FLOOR, batch = "legacy_machines", timeoutTicks = 60)
    public static void oldSubstationBecomesKitInChest(GameTestHelper h) {
        oldMachine(h, BigMachine.SUBSTATION);
    }

    @GameTest(template = FLOOR, batch = "legacy_turbine_never", timeoutTicks = 100)
    public static void neverFormedOldTurbineStaysStanding(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MultiblockStructure s = MultiblockStructure.TURBINE_PORTS1;
        BlockPos ctrl = h.absolutePos(new BlockPos(1, 2, 1)).subtract(s.world(BlockPos.ZERO, 0, 0, 0, 0));
        java.util.List<MultiblockStructure.Cell> cells = s.cells(ctrl, 0);
        for (MultiblockStructure.Cell c : cells) level.setBlock(c.pos(), c.block().defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(ctrl) instanceof com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity be))
            throw new GameTestAssertException("Turbinen-Controller fehlt");
        net.minecraft.nbt.CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
        tag.putInt("model", 2);
        tag.putInt("hiddenRot", -1);
        be.loadWithComponents(tag, level.registryAccess());
        h.runAfterDelay(20, () -> {
            if (!(level.getBlockEntity(ctrl) instanceof com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity)) throw new GameTestAssertException("Nie fertig gebaute Turbine abgebaut");
            for (BlockPos p : BlockPos.betweenClosed(ctrl.offset(-20, -1, -43), ctrl.offset(20, 10, 43))) {
                if (level.getBlockEntity(p) instanceof ChestBlockEntity chest && chest.getItem(0).is(KitRegistry.KITS.get("turbine").get()))
                    throw new GameTestAssertException("Geschenktes Turbinen-Kit");
            }
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "legacy_turbine", timeoutTicks = 100)
    public static void oldTurbinePortsBecomeKitInChest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MultiblockStructure s = MultiblockStructure.TURBINE_PORTS1;
        BlockPos ctrl = h.absolutePos(new BlockPos(1, 2, 1)).subtract(s.world(BlockPos.ZERO, 0, 0, 0, 0));
        java.util.List<MultiblockStructure.Cell> cells = s.cells(ctrl, 0);
        for (MultiblockStructure.Cell c : cells) level.setBlock(c.pos(), c.block().defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(ctrl) instanceof com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity be))
            throw new GameTestAssertException("Turbinen-Controller fehlt");
        net.minecraft.nbt.CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
        tag.putInt("model", 2);
        tag.putInt("hiddenRot", 0);
        be.loadWithComponents(tag, level.registryAccess());
        h.runAfterDelay(20, () -> {
            for (MultiblockStructure.Cell c : cells) {
                if (c.c() != '@' && c.ok(level.getBlockState(c.pos()))) throw new GameTestAssertException("Altes Turbinenteil bleibt bei " + c.pos());
            }
            for (BlockPos p : BlockPos.betweenClosed(ctrl.offset(-20, -1, -43), ctrl.offset(20, 10, 43))) {
                if (level.getBlockEntity(p) instanceof ChestBlockEntity chest && chest.getItem(0).is(KitRegistry.KITS.get("turbine").get())) {
                    h.succeed();
                    return;
                }
            }
            throw new GameTestAssertException("Keine Kiste mit Turbinen-Kit");
        });
    }

    private static void oldMachine(GameTestHelper h, BigMachine m) {
        ServerLevel level = h.getLevel();
        MachineKits.Def old = LegacyAssembler.oldDef(m);
        if (old == null) throw new GameTestAssertException("Kein altes Muster fuer " + m.id);
        MachineKits.Placement pl = MachineKits.placement(old, h.absolutePos(new BlockPos(7, 2, 5)), Direction.SOUTH);
        MachineKits.place(level, pl);
        BlockPos ctrl = pl.anchor();
        java.util.Set<BlockPos> mine = new java.util.HashSet<>(pl.footprint());
        java.util.List<BlockPos> others = new java.util.ArrayList<>();
        for (MultiblockStructure.Cell c : new MachineKits.Placement(MachineKits.def(m.id), ctrl, pl.rot()).cells()) {
            BlockPos p = c.pos();
            if (mine.contains(p) || !level.getBlockState(p).isAir()) continue;
            level.setBlock(p, ReactorRegistry.CASING.get().defaultBlockState(), Block.UPDATE_ALL);
            others.add(p);
        }
        if (!LegacyAssembler.convert(level, ctrl)) throw new GameTestAssertException(m.id + " nicht umgewandelt");
        for (MultiblockStructure.Cell c : pl.cells()) {
            if (c.ok(level.getBlockState(c.pos()))) throw new GameTestAssertException("Altes Bauteil bleibt bei " + c.pos());
        }
        for (BlockPos p : others) {
            if (!level.getBlockState(p).is(ReactorRegistry.CASING.get())) throw new GameTestAssertException("Fremder Block entfernt bei " + p);
        }
        for (BlockPos p : BlockPos.betweenClosed(ctrl.offset(-4, -1, -6), ctrl.offset(4, 6, 6))) {
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest && chest.getItem(0).is(KitRegistry.KITS.get(m.id).get())) {
                h.succeed();
                return;
            }
        }
        throw new GameTestAssertException("Keine Kiste mit Kit fuer " + m.id);
    }
}
