package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.KitRegistry;
import com.sqc.nuclearsq.kit.LegacyFoundry;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.registry.ModFluids;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ChemiePaket1Tests {
    private ChemiePaket1Tests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 4, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein BlockEntity");
        return be;
    }

    private static void fill(BigMachineBlockEntity be, String port, Fluid f, int mb) {
        int n = be.tank(port).fill(new FluidStack(f, mb), IFluidHandler.FluidAction.EXECUTE);
        if (n != mb) throw new GameTestAssertException(be.machine().id + "." + port + " nimmt " + n + " statt " + mb + " mB an");
    }

    private static void feedPower(GameTestHelper h, BigMachineBlockEntity be) {
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
    }

    private static void formed(BigMachineBlockEntity be) {
        if (!be.isFormed()) throw new GameTestAssertException(be.machine().id + " nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
    }

    private static Item item(String id) {
        Item it = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
        if (it == net.minecraft.world.item.Items.AIR) throw new GameTestAssertException("Item " + id + " nicht registriert");
        return it;
    }

    private static int count(BigMachineBlockEntity be, Item it) {
        int n = 0;
        for (int i = 1; i <= 4; i++) if (be.items().getStackInSlot(i).is(it)) n += be.items().getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = FLOOR, batch = "air_separation", timeoutTicks = 200)
    public static void airSeparationMakesThreeGases(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.AIR_SEPARATION);
        feedPower(h, be);
        h.runAfterDelay(110, () -> {
            formed(be);
            int n2 = be.tank("nitrogen_out").getFluidAmount(), o2 = be.tank("oxygen_out").getFluidAmount(), ar = be.tank("argon_out").getFluidAmount();
            if (n2 < 320 || o2 < 80 || ar < 4) throw new GameTestAssertException("Luftzerlegung: N2 " + n2 + ", O2 " + o2 + ", Ar " + ar);
            if (n2 != 4 * o2 || o2 != 20 * ar) throw new GameTestAssertException("Verhaeltnis falsch: N2 " + n2 + ", O2 " + o2 + ", Ar " + ar);
            if (!be.tank("nitrogen_out").getFluid().is(ModFluids.NITROGEN.source.get()) || !be.tank("argon_out").getFluid().is(ModFluids.ARGON.source.get())
                    || !be.tank("oxygen_out").getFluid().is(ModFluids.OXYGEN.source.get())) throw new GameTestAssertException("Falsche Gase in den Tanks");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "ammonia_plant", timeoutTicks = 200)
    public static void ammoniaPlantMakesAmmoniaAndNitricAcid(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.AMMONIA_PLANT);
        feedPower(h, be);
        fill(be, "hydrogen_in", ModFluids.HYDROGEN.source.get(), 3000);
        fill(be, "nitrogen_in", ModFluids.NITROGEN.source.get(), 1000);
        fill(be, "oxygen_in", ModFluids.OXYGEN.source.get(), 4000);
        h.runAfterDelay(110, () -> {
            formed(be);
            int h2 = 3000 - be.tank("hydrogen_in").getFluidAmount(), n2 = 1000 - be.tank("nitrogen_in").getFluidAmount();
            int hno3 = be.tank("nitric_out").getFluidAmount();
            if (h2 < 600 || h2 != 3 * n2) throw new GameTestAssertException("Synthese: H2 " + h2 + ", N2 " + n2);
            if (hno3 < 400 || !be.tank("nitric_out").getFluid().is(ModFluids.NITRIC_ACID.source.get())) throw new GameTestAssertException("Salpetersaeure " + hno3);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "ammonia_plant", timeoutTicks = 300)
    public static void ammoniaPlantMakesFertilizer(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.AMMONIA_PLANT);
        feedPower(h, be);
        fill(be, "ammonia_out", ModFluids.AMMONIA.source.get(), 200);
        be.items().setStackInSlot(0, new ItemStack(item("compost_sqc"), 1));
        h.runAfterDelay(220, () -> {
            formed(be);
            int f = count(be, item("ammonia_fertilizer_sqc"));
            if (f != 6) throw new GameTestAssertException("Duenger " + f + " (Zustand " + be.crafter().status() + ")");
            if (be.tank("ammonia_out").getFluidAmount() != 100) throw new GameTestAssertException("Ammoniak uebrig " + be.tank("ammonia_out").getFluidAmount());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "foundry_argon", timeoutTicks = 400)
    public static void foundryArgonGivesOneMoreIngot(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.FOUNDRY);
        feedPower(h, be);
        fill(be, "argon_in", ModFluids.ARGON.source.get(), 50);
        be.items().setStackInSlot(0, new ItemStack(item("titanium_ingot_sqc"), 4));
        be.items().setStackInSlot(ReprocessingRecipe.AUX_SLOT, new ItemStack(item("aluminum_ingot_sqc"), 1));
        h.runAfterDelay(300, () -> {
            formed(be);
            int n = count(be, item("titanium_alloy_ingot_sqc"));
            if (n != 5) throw new GameTestAssertException("Titanlegierung mit Argon: " + n + " (Zustand " + be.crafter().status() + ")");
            if (be.tank("argon_in").getFluidAmount() != 0) throw new GameTestAssertException("Argon nicht verbraucht");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "legacy_foundry", timeoutTicks = 60)
    public static void oldFoundryBecomesKitInChest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MachineKits.Placement pl = MachineKits.placement(LegacyFoundry.oldDef(), h.absolutePos(new BlockPos(2, 2, 2)), Direction.SOUTH);
        MachineKits.place(level, pl);
        BlockPos ctrl = pl.anchor();
        if (!LegacyFoundry.convert(level, ctrl)) throw new GameTestAssertException("Giesserei nicht umgewandelt");
        for (MultiblockStructure.Cell c : pl.cells()) {
            if (c.ok(level.getBlockState(c.pos()))) throw new GameTestAssertException("Bauteil bleibt bei " + c.pos());
        }
        for (BlockPos p : BlockPos.betweenClosed(ctrl.offset(-4, -1, -4), ctrl.offset(4, 6, 4))) {
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest && chest.getItem(0).is(KitRegistry.KITS.get(BigMachine.FOUNDRY.id).get())) {
                h.succeed();
                return;
            }
        }
        throw new GameTestAssertException("Keine Kiste mit Giesserei-Kit");
    }
}
