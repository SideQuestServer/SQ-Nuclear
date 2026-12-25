package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ConcreteMixerTests {
    private ConcreteMixerTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h) {
        BigMachine m = BigMachine.CONCRETE_MIXER;
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 4, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein BlockEntity");
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        return be;
    }

    private static Item concrete(DyeColor c) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(c.getSerializedName() + "_concrete"));
    }

    private static Item own(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
    }

    private static void run(GameTestHelper h, ItemStack main, ItemStack aux, ItemStack extra, int water, DyeColor color, int delay) {
        BigMachineBlockEntity be = build(h);
        int n = be.tank("water_in").fill(new FluidStack(Fluids.WATER, water), IFluidHandler.FluidAction.EXECUTE);
        if (n != water) throw new GameTestAssertException("Wasser: " + n + " statt " + water);
        be.items().setStackInSlot(0, main);
        be.items().setStackInSlot(ReprocessingRecipe.AUX_SLOT, aux);
        be.items().setStackInSlot(ReprocessingRecipe.EXTRA_SLOT, extra);
        h.runAfterDelay(delay, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("Betonmischer nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            int got = 0;
            for (int i = 1; i < be.items().getSlots(); i++)
                if (i < ReprocessingRecipe.AUX_SLOT && be.items().getStackInSlot(i).is(concrete(color))) got += be.items().getStackInSlot(i).getCount();
            if (got != 8) throw new GameTestAssertException(color + ": " + got + " statt 8 (Zustand " + be.crafter().status() + ")");
            if (!be.items().getStackInSlot(0).isEmpty() || !be.items().getStackInSlot(ReprocessingRecipe.AUX_SLOT).isEmpty()
                    || !be.items().getStackInSlot(ReprocessingRecipe.EXTRA_SLOT).isEmpty())
                throw new GameTestAssertException("Zutaten uebrig");
            if (be.tank("water_in").getFluidAmount() != 0) throw new GameTestAssertException("Wasser uebrig " + be.tank("water_in").getFluidAmount());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "concrete_base", timeoutTicks = 400)
    public static void sandAndGravelBecomeConcrete(GameTestHelper h) {
        run(h, new ItemStack(Items.SAND, 4), new ItemStack(Items.GRAVEL, 4), new ItemStack(own("cement_sqc")), 1000, DyeColor.LIGHT_GRAY, 280);
    }

    @GameTest(template = FLOOR, batch = "concrete_dye", timeoutTicks = 300)
    public static void dyeColorsConcrete(GameTestHelper h) {
        run(h, new ItemStack(Items.LIGHT_GRAY_CONCRETE, 8), new ItemStack(Items.BLUE_DYE), ItemStack.EMPTY, 250, DyeColor.BLUE, 180);
    }

    @GameTest(template = FLOOR, batch = "concrete_colors")
    public static void everyColorHasARecipe(GameTestHelper h) {
        var all = h.getLevel().getRecipeManager().getAllRecipesFor(ReprocessingRecipe.Kind.CONCRETE_MIXING.type());
        for (DyeColor c : DyeColor.values()) {
            ItemStack aux = c == DyeColor.LIGHT_GRAY ? new ItemStack(Items.GRAVEL) : new ItemStack(DyeItem.byColor(c));
            long n = all.stream().filter(r -> r.value().acceptsAux(aux) && r.value().results().get(0).stack().is(concrete(c))).count();
            if (n != 1) throw new GameTestAssertException(c + ": " + n + " Rezepte statt 1");
        }
        if (all.size() != DyeColor.values().length) throw new GameTestAssertException(all.size() + " Rezepte statt 16");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "concrete_no_cement", timeoutTicks = 200)
    public static void noConcreteWithoutCement(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        be.tank("water_in").fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
        be.items().setStackInSlot(0, new ItemStack(Items.SAND, 4));
        be.items().setStackInSlot(ReprocessingRecipe.AUX_SLOT, new ItemStack(Items.GRAVEL, 4));
        h.runAfterDelay(60, () -> {
            if (be.crafter().status() != BigCrafter.NO_AUX) throw new GameTestAssertException("Zustand " + be.crafter().status() + " statt Zusatz fehlt");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "concrete_ports")
    public static void portSortsIngredients(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        var in = be.itemsAt("item_in");
        Item[] want = {Items.SAND, Items.GRAVEL, own("cement_sqc")};
        for (Item it : want) for (int s = 0; s < in.getSlots(); s++) if (in.insertItem(s, new ItemStack(it), false).isEmpty()) break;
        int[] slots = {0, ReprocessingRecipe.AUX_SLOT, ReprocessingRecipe.EXTRA_SLOT};
        for (int i = 0; i < 3; i++)
            if (!be.items().getStackInSlot(slots[i]).is(want[i])) throw new GameTestAssertException(want[i] + " nicht in Platz " + slots[i]);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "concrete_cement")
    public static void limestoneBecomesCement(GameTestHelper h) {
        for (Item it : new Item[] {Items.CALCITE, Items.DRIPSTONE_BLOCK}) {
            var r = BigCrafter.findReprocessing(h.getLevel(), BigMachine.KILN, new ItemStack(it));
            if (r == null || !r.acceptsAux(new ItemStack(Items.CLAY_BALL)) || !r.results().get(0).stack().is(own("cement_clinker_sqc")))
                throw new GameTestAssertException("Kein Klinker aus " + it);
        }
        var m = BigCrafter.findReprocessing(h.getLevel(), BigMachine.HAMMER_MILL, new ItemStack(own("cement_clinker_sqc")));
        if (m == null || !m.results().get(0).stack().is(own("cement_sqc"))) throw new GameTestAssertException("Kein Zement aus Klinker");
        h.succeed();
    }
}
