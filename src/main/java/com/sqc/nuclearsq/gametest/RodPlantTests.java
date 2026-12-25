package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.RodPlant;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reactor.FuelRodBlockEntity;
import com.sqc.nuclearsq.reactor.FuelRodHeadBlock;
import com.sqc.nuclearsq.reactor.FuelSort;
import com.sqc.nuclearsq.reactor.ReactorProps;
import com.sqc.nuclearsq.registry.ModDataComponents;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RodPlantTests {
    private RodPlantTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 2, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein BlockEntity");
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        return be;
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
    }

    private static void insert(BigMachineBlockEntity be, String port, ItemStack st) {
        IItemHandler h = be.itemsAt(port);
        if (h == null) throw new GameTestAssertException(port + " fehlt");
        ItemStack left = ItemHandlerHelper.insertItem(h, st, false);
        if (!left.isEmpty()) throw new GameTestAssertException(port + " nimmt " + left + " nicht");
    }

    private static int count(BigMachineBlockEntity be, String port, Item it) {
        IItemHandler h = be.itemsAt(port);
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(it)) n += h.getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = FLOOR, batch = "rod_plants", timeoutTicks = 1200)
    public static void assemblyPlantBuildsMoxRodOnTheRoof(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.FUEL_ASSEMBLY_PLANT);
        ItemStack hull = new ItemStack(ReactorRegistry.FUEL_ROD_BLOCK_ITEM.get(), 4);
        hull.set(ModDataComponents.FUEL_CHARGE.get(), 0);
        hull.set(ModDataComponents.FUEL_UNLOADED.get(), net.minecraft.util.Unit.INSTANCE);
        ItemStack full = new ItemStack(ReactorRegistry.FUEL_ROD_BLOCK_ITEM.get());
        if (ItemHandlerHelper.insertItem(be.itemsAt("hull_in"), full, true).isEmpty()) throw new GameTestAssertException("volle Huelle wird angenommen");
        insert(be, "hull_in", hull);
        insert(be, "hull_in", new ItemStack(ReactorRegistry.FUEL_ROD_HEAD_ITEM.get()));
        insert(be, "core_in", new ItemStack(item("mox_core_sqc"), 60));
        h.succeedWhen(() -> {
            BlockPos base = be.rodBase(be.shafts()[0]);
            BlockState head = h.getLevel().getBlockState(base.above(9));
            if (!(head.getBlock() instanceof FuelRodHeadBlock) || !head.getValue(ReactorProps.ROD_FORMED)) throw new GameTestAssertException("noch kein Stab oben");
            if (head.getValue(ReactorProps.DRIVEN) || be.shafts()[0].locked()) throw new GameTestAssertException("Stab faehrt noch");
            for (int i = 5; i < 9; i++) {
                if (!(h.getLevel().getBlockEntity(base.above(i)) instanceof FuelRodBlockEntity f) || f.sort() != FuelSort.MOX || f.getRemaining() != FuelRodBlockEntity.UNIT)
                    throw new GameTestAssertException("Huelle " + i + " nicht mit MOX beladen");
            }
            if (count(be, "core_in", item("mox_core_sqc")) != 0) throw new GameTestAssertException("Kerne nicht verbraucht");
            if (be.plant().status() != RodPlant.BLOCKED) throw new GameTestAssertException("wartet nicht auf den Kran: " + be.plant().status());
        });
    }

    @GameTest(template = FLOOR, batch = "rod_plants", timeoutTicks = 1200)
    public static void disassemblyPlantRefusesHotRodsAndSplitsCooledOnes(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.FUEL_DISASSEMBLY_PLANT);
        h.runAfterDelay(25, () -> {
            BlockPos base = be.rodBase(be.shafts()[0]);
            for (int i = 5; i < 9; i++) {
                h.getLevel().setBlockAndUpdate(base.above(i), ReactorRegistry.FUEL_ROD_BLOCK.get().defaultBlockState().setValue(ReactorProps.ROD_FORMED, true));
                if (!(h.getLevel().getBlockEntity(base.above(i)) instanceof FuelRodBlockEntity f)) throw new GameTestAssertException("Huelle ohne BlockEntity");
                f.load(FuelSort.THORIUM, false);
                f.setRemaining(100);
            }
            h.getLevel().setBlockAndUpdate(base.above(9), ReactorRegistry.FUEL_ROD_HEAD.get().defaultBlockState().setValue(ReactorProps.ROD_FORMED, true));
        });
        h.runAfterDelay(40, () -> {
            be.pullRod();
            if (be.plant().pulling()) throw new GameTestAssertException("heisser Stab wird eingezogen");
            BlockPos base = be.rodBase(be.shafts()[0]);
            for (int i = 5; i < 9; i++) {
                FuelRodBlockEntity f = (FuelRodBlockEntity) h.getLevel().getBlockEntity(base.above(i));
                f.setRemaining(0);
                f.setCooled(true);
            }
            be.pullRod();
            if (!be.plant().pulling()) throw new GameTestAssertException("kalter Stab wird nicht eingezogen");
        });
        h.succeedWhen(() -> {
            BlockPos base = be.rodBase(be.shafts()[0]);
            for (int i = 5; i <= 9; i++) if (!h.getLevel().getBlockState(base.above(i)).isAir()) throw new GameTestAssertException("Stab steht noch");
            if (count(be, "scrap_out", ReactorRegistry.FUEL_ROD_HEAD_ITEM.get()) != 1) throw new GameTestAssertException("kein Docker zurueck");
            if (count(be, "scrap_out", item("zircaloy_scrap_sqc")) != 4) throw new GameTestAssertException("kein Zircaloy-Schrott");
            if (count(be, "fuel_out", item("spent_thorium_fuel_sqc")) != 4) throw new GameTestAssertException("kein abgeklungener Thorium-Brennstoff");
        });
    }
}
