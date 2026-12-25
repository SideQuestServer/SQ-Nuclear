package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.LegacyPorts;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.machine.big.CoreChemistry;
import com.sqc.nuclearsq.registry.ModFluids;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class NeueFluessigkeitenTests {
    private NeueFluessigkeitenTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m, BlockPos min) {
        BlockPos ctrl = h.absolutePos(min).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein BlockEntity");
        return be;
    }

    private static void fill(BigMachineBlockEntity be, String port, Fluid f, int mb) {
        int n = be.tank(port).fill(new FluidStack(f, mb), IFluidHandler.FluidAction.EXECUTE);
        if (n != mb) throw new GameTestAssertException(be.machine().id + "." + port + " nimmt " + n + " statt " + mb + " mB an");
    }

    private static void power(GameTestHelper h, BigMachineBlockEntity be) {
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
    }

    private static void formed(BigMachineBlockEntity be) {
        if (!be.isFormed()) throw new GameTestAssertException(be.machine().id + " nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
    }

    private static Item item(String id) {
        Item it = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
        if (it == Items.AIR) throw new GameTestAssertException("Item " + id + " nicht registriert");
        return it;
    }

    private static int out(BigMachineBlockEntity be, Item it) {
        int n = 0;
        for (int i = 1; i <= 4; i++) if (be.items().getStackInSlot(i).is(it)) n += be.items().getStackInSlot(i).getCount();
        return n;
    }

    private static BigMachineBlockEntity drive(GameTestHelper h) {
        BigMachineBlockEntity d = build(h, BigMachine.CONTROL_ROD_DRIVE, new BlockPos(2, 4, 2));
        d.energy().receiveEnergy(d.energy().getMaxEnergyStored(), false);
        fill(d, "hydraulic_in", Fluids.WATER, 4000);
        return d;
    }

    @GameTest(template = FLOOR, batch = "fluids_new_ports", timeoutTicks = 20)
    public static void newPortsTakeOnlyTheirFluid(GameTestHelper h) {
        BigMachineBlockEntity ex = build(h, BigMachine.ION_EXCHANGER, new BlockPos(2, 4, 2));
        BigMachineBlockEntity cf = build(h, BigMachine.ENRICHMENT_CENTRIFUGE, new BlockPos(2, 4, 10));
        if (ex.tank("wastewater_in").fill(new FluidStack(ModFluids.SULFURIC_ACID.source.get(), 100), IFluidHandler.FluidAction.SIMULATE) != 0) {
            throw new GameTestAssertException("Abwasser-Eingang nimmt Schwefelsaeure");
        }
        if (cf.tank("uf6_in").fill(new FluidStack(ModFluids.HELIUM.source.get(), 100), IFluidHandler.FluidAction.SIMULATE) != 0) {
            throw new GameTestAssertException("UF6-Eingang nimmt Helium");
        }
        fill(ex, "wastewater_in", ModFluids.WASTEWATER.source.get(), 100);
        fill(cf, "uf6_in", ModFluids.UF6.source.get(), 100);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "fluids_uf6_gas", timeoutTicks = 400)
    public static void centrifugeEnrichesUf6Gas(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.ENRICHMENT_CENTRIFUGE, new BlockPos(2, 4, 2));
        power(h, be);
        fill(be, "uf6_in", ModFluids.UF6.source.get(), 1500);
        h.runAfterDelay(300, () -> {
            formed(be);
            int enriched = out(be, ReactorRegistry.ENRICHED_URANIUM.get()), depleted = out(be, item("depleted_uranium_sqc"));
            if (enriched != 2 || depleted != 1) throw new GameTestAssertException("Erwartet 2 + 1, ist " + enriched + " + " + depleted + " (Zustand " + be.crafter().status() + ")");
            if (be.tank("uf6_in").getFluidAmount() != 500) throw new GameTestAssertException("UF6 " + be.tank("uf6_in").getFluidAmount() + " statt 500 mB");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "fluids_wastewater", timeoutTicks = 600)
    public static void ionExchangerCleansWastewater(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.ION_EXCHANGER, new BlockPos(2, 4, 2));
        power(h, be);
        fill(be, "wastewater_in", ModFluids.WASTEWATER.source.get(), 1000);
        be.itemsAt("item_in").insertItem(0, new ItemStack(item("ion_resin_sqc")), false);
        h.runAfterDelay(460, () -> {
            formed(be);
            if (be.tank("water_out").getFluidAmount() != 900 || !be.tank("water_out").getFluid().is(Fluids.WATER)) {
                throw new GameTestAssertException("Erwartet 900 mB Wasser, ist " + be.tank("water_out").getFluid() + " (Zustand " + be.crafter().status() + ")");
            }
            if (be.tank("wastewater_in").getFluidAmount() != 0) throw new GameTestAssertException("Abwasser nicht verbraucht");
            if (out(be, item("spent_resin_sqc")) != 1) throw new GameTestAssertException("Kein verbrauchtes Harz");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "fluids_pressurizer", timeoutTicks = 400)
    public static void pressurizerDosesBoronToTarget(GameTestHelper h) {
        BigMachineBlockEntity d = drive(h);
        BigMachineBlockEntity pz = build(h, BigMachine.PRESSURIZER, new BlockPos(11, 4, 4));
        power(h, pz);
        fill(pz, "primary_in", ModFluids.PRIMARY_WATER.source.get(), 16000);
        fill(pz, "boric_in", ModFluids.BORIC_ACID.source.get(), 1000);
        pz.setBoronTarget(250);
        if (pz.boronTarget() != 250) throw new GameTestAssertException("Sollwert nicht gesetzt");
        pz.setBoronTarget(5000);
        if (pz.boronTarget() != CoreChemistry.BORON_MAX) throw new GameTestAssertException("Sollwert nicht begrenzt: " + pz.boronTarget());
        pz.setBoronTarget(250);
        h.runAfterDelay(5, () -> PipeLink.connect(h.getLevel(), pz, "primary_in", d, "primary_hot_out", com.sqc.nuclearsq.transport.TransportTier.REINFORCED));
        h.runAfterDelay(300, () -> {
            formed(pz);
            int ppm = d.core().chem().boron();
            if (ppm != 3 * CoreChemistry.BORON_PER_ITEM) throw new GameTestAssertException("Bor " + ppm + " ppm statt 300 (Sollwert 250)");
            if (pz.tank("boric_in").getFluidAmount() != 1000 - 3 * BigMachineBlockEntity.BORON_DOSE_MB) {
                throw new GameTestAssertException("Borsaeure " + pz.tank("boric_in").getFluidAmount() + " mB uebrig");
            }
            if (pz.coreBoron() != ppm) throw new GameTestAssertException("Anzeige " + pz.coreBoron() + " statt " + ppm);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "fluids_emergency", timeoutTicks = 200)
    public static void emergencyCoolingDosesFromTank(GameTestHelper h) {
        BigMachineBlockEntity d = build(h, BigMachine.CONTROL_ROD_DRIVE, new BlockPos(2, 4, 2));
        BigMachineBlockEntity ec = build(h, BigMachine.EMERGENCY_COOLING, new BlockPos(2, 4, 12));
        ec.setManual(true);
        power(h, ec);
        fill(ec, "water_in", Fluids.WATER, 2000);
        fill(ec, "boric_in", ModFluids.BORIC_ACID.source.get(), 800);
        h.runAfterDelay(5, () -> PipeLink.connect(h.getLevel(), ec, "primary_out", d, "primary_cold_in", com.sqc.nuclearsq.transport.TransportTier.REINFORCED));
        h.runAfterDelay(100, () -> {
            formed(ec);
            int ppm = d.core().chem().boron();
            if (ppm < 2 * CoreChemistry.BORON_PER_ITEM || ppm > 3 * CoreChemistry.BORON_PER_ITEM) throw new GameTestAssertException("Bor " + ppm + " ppm statt 200 bis 300");
            int left = ec.tank("boric_in").getFluidAmount();
            if (left != 800 - ppm / CoreChemistry.BORON_PER_ITEM * BigMachineBlockEntity.BORON_DOSE_MB) throw new GameTestAssertException("Tank " + left + " mB bei " + ppm + " ppm");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "fluids_legacy_ports", timeoutTicks = 40)
    public static void oldLayoutGetsMissingPort(GameTestHelper h) {
        BigMachine m = BigMachine.PRESSURIZER;
        BigMachineBlockEntity be = build(h, m, new BlockPos(2, 4, 2));
        var p = m.port("boric_in");
        BlockPos at = m.structure.world(be.getBlockPos(), 0, p.x(), p.y(), p.z());
        h.getLevel().setBlockAndUpdate(at, Blocks.AIR.defaultBlockState());
        if (LegacyPorts.convert(h.getLevel(), be.getBlockPos()) != 1) throw new GameTestAssertException("Port nicht gesetzt");
        if (LegacyPorts.convert(h.getLevel(), be.getBlockPos()) != 0) throw new GameTestAssertException("Port doppelt gesetzt");
        h.getLevel().setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
        if (LegacyPorts.convert(h.getLevel(), be.getBlockPos()) != 0 || !h.getLevel().getBlockState(at).is(Blocks.STONE)) throw new GameTestAssertException("Fremder Block ersetzt");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "fluids_data", timeoutTicks = 20)
    public static void oldItemsStillWork(GameTestHelper h) {
        item("boric_acid_sqc");
        item("uf6_cylinder_sqc");
        for (String id : new String[] {"boric_acid", "wastewater", "uf6"}) {
            if (BuiltInRegistries.FLUID.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id)) == Fluids.EMPTY) throw new GameTestAssertException(id + " nicht registriert");
        }
        h.succeed();
    }
}
