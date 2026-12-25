package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.FlowUpgradeItem;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.registry.PowerRegistry;
import com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class FlowUpgradeTests {
    private FlowUpgradeTests() {}

    private static void same(String what, long got, long want) {
        if (got != want) throw new GameTestAssertException(what + ": " + got + " statt " + want);
    }

    private static MachineKits.Placement place(GameTestHelper h, String id, BlockPos at) {
        MachineKits.Placement pl = MachineKits.placement(MachineKits.def(id), h.absolutePos(at), Direction.SOUTH);
        MachineKits.place(h.getLevel(), pl);
        return pl;
    }

    private static BigMachineBlockEntity big(GameTestHelper h, MachineKits.Placement pl) {
        if (!(h.getLevel().getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("kein Controller");
        return be;
    }

    @GameTest(template = "floor", batch = "flow_upgrade_treatment", timeoutTicks = 100)
    public static void fourUpgradesGiveSixteenTimesTheFeedwater(GameTestHelper h) {
        BigMachineBlockEntity be = big(h, place(h, "water_treatment", new BlockPos(8, 2, 8)));
        be.setFlow(4);
        h.runAfterDelay(25, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("nicht aufgebaut");
            be.energy().setStored(5_000_000);
            be.tank("water_in").fill(new FluidStack(Fluids.WATER, 64000), IFluidHandler.FluidAction.EXECUTE);
            h.runAfterDelay(2, () -> {
                same("Durchsatz", be.lastMb(), 20480);
                same("Strom fuer 2 Ticks", 5_000_000 - be.energy().getEnergyStored(), 2 * 1440 * 16);
                same("Strom-Anschluss", be.energy().receiveEnergy(1_000_000, true), 6000 * 16);
                h.succeed();
            });
        });
    }

    @GameTest(template = "floor", batch = "flow_upgrade_separator", timeoutTicks = 100)
    public static void upgradedSeparatorDriesMoreSteam(GameTestHelper h) {
        BigMachineBlockEntity be = big(h, place(h, "steam_separator", new BlockPos(8, 2, 8)));
        be.setFlow(4);
        h.runAfterDelay(25, () -> {
            be.tank("wet_steam_in").fill(new FluidStack(com.sqc.nuclearsq.registry.ModFluids.WET_STEAM.source.get(), 200_000), IFluidHandler.FluidAction.EXECUTE);
            h.runAfterDelay(3, () -> {
                same("Durchsatz", be.lastMb(), 20480);
                same("Dampf je Tick", be.tank("steam_out").getFluidAmount() % 18432, 0);
                h.succeed();
            });
        });
    }

    @GameTest(template = "floor", batch = "flow_upgrade_pump", timeoutTicks = 100)
    public static void upgradedIntakePumpDeliversMore(GameTestHelper h) {
        BigMachine pump = BigMachine.INTAKE_PUMP;
        BlockPos pc = h.absolutePos(new BlockPos(3, 6, 3)).subtract(pump.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (int x : new int[] {2, 3, 5, 6}) for (int z : new int[] {1, 2}) {
            h.getLevel().setBlockAndUpdate(pump.structure.world(pc, 0, x, 0, z), Blocks.WATER.defaultBlockState());
        }
        for (var c : pump.structure.cells(pc, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(pc) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("keine Pumpe");
        be.setFlow(4);
        be.energy().setStored(be.energy().getMaxEnergyStored());
        int[] best = {0};
        h.onEachTick(() -> best[0] = Math.max(best[0], be.lastMb()));
        h.runAfterDelay(60, () -> {
            same("Foerdermenge", best[0], (8 * 640 + 2 * 100) * 16);
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "flow_upgrade_item", timeoutTicks = 100)
    public static void upgradeGoesInAnywhereAndDropsAgain(GameTestHelper h) {
        MachineKits.Placement pl = place(h, "steam_separator", new BlockPos(8, 2, 8));
        BigMachineBlockEntity be = big(h, pl);
        FakePlayer p = FakePlayerFactory.getMinecraft(h.getLevel());
        h.runAfterDelay(25, () -> {
            p.getInventory().clearContent();
            p.getAbilities().instabuild = false;
            ItemStack st = new ItemStack(PowerRegistry.FLOW_UPGRADE.get(), 6);
            p.setItemInHand(InteractionHand.MAIN_HAND, st);
            BlockPos part = pl.cells().stream().map(c -> c.pos()).filter(c -> !c.equals(pl.anchor())).findFirst().orElseThrow();
            for (int i = 0; i < 5; i++) use(h, p, st, part);
            same("Upgrades nach 5 Klicks", be.flow(), 4);
            same("Rest im Stapel", st.getCount(), 2);
            same("Tank", be.tank("wet_steam_in").getCapacity(), 64000 * 16);
            be.tank("wet_steam_in").fill(new FluidStack(com.sqc.nuclearsq.registry.ModFluids.WET_STEAM.source.get(), 1_000_000), IFluidHandler.FluidAction.EXECUTE);
            p.setShiftKeyDown(true);
            use(h, p, st, part);
            p.setShiftKeyDown(false);
            same("Upgrades nach dem Herausnehmen", be.flow(), 3);
            same("Tank gekappt", be.tank("wet_steam_in").getFluidAmount(), 64000 * 8);
            if (use(h, p, st, h.absolutePos(new BlockPos(0, 1, 0))) != InteractionResult.PASS) throw new GameTestAssertException("Boden nimmt das Upgrade");
            p.getInventory().clearContent();
            MachineKits.dismantle(h.getLevel(), pl, true);
            int n = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pl.anchor()).inflate(8), e -> e.getItem().is(PowerRegistry.FLOW_UPGRADE.get()))
                    .stream().mapToInt(e -> e.getItem().getCount()).sum();
            same("Upgrades beim Abbau", n, 3);
            h.succeed();
        });
    }

    private static InteractionResult use(GameTestHelper h, FakePlayer p, ItemStack st, BlockPos at) {
        return st.onItemUseFirst(new UseOnContext(h.getLevel(), p, InteractionHand.MAIN_HAND, st, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false)));
    }

    @GameTest(template = "floor", batch = "flow_upgrade_save", timeoutTicks = 40)
    public static void upgradesSurviveSaving(GameTestHelper h) {
        BigMachineBlockEntity be = big(h, place(h, "water_treatment", new BlockPos(8, 2, 8)));
        be.setFlow(3);
        be.energy().setStored(2_000_000);
        be.tank("water_in").fill(new FluidStack(Fluids.WATER, 30000), IFluidHandler.FluidAction.EXECUTE);
        var reg = h.getLevel().registryAccess();
        if (!(BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), be.saveWithFullMetadata(reg), reg) instanceof BigMachineBlockEntity copy))
            throw new GameTestAssertException("laedt nicht");
        same("Upgrades", copy.flow(), 3);
        same("Strom", copy.energy().getEnergyStored(), 2_000_000);
        same("Wasser", copy.tank("water_in").getFluidAmount(), 30000);
        same("Tank", copy.tank("water_in").getCapacity(), 32000);
        h.succeed();
    }

    @GameTest(template = "floor", batch = "flow_upgrade_turbine", timeoutTicks = 100)
    public static void upgradedTurbineTakesMoreSteam(GameTestHelper h) {
        BlockPos at = h.absolutePos(new BlockPos(8, 3, 8));
        h.getLevel().setBlockAndUpdate(at, com.sqc.nuclearsq.registry.MultiblockRegistry.TURBINE_CONTROLLER.get().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(at) instanceof TurbineControllerBlockEntity be)) throw new GameTestAssertException("keine Turbine");
        for (int i = 0; i <= FlowUpgradeItem.MAX; i++) {
            be.setFlow(i);
            same("Dampf bei " + i, be.maxMb(), 1000 << i);
            same("Ausgang bei " + i, be.maxOut(), 1_140_000 << i);
        }
        be.setTranslator(4);
        same("mit Uebersetzer", be.maxMb(), 48000);
        same("Strom", be.maxFe(), 48000L * 730 * 150 / 100);
        var reg = h.getLevel().registryAccess();
        if (!(BlockEntity.loadStatic(at, be.getBlockState(), be.saveWithFullMetadata(reg), reg) instanceof TurbineControllerBlockEntity copy) || copy.flow() != 4)
            throw new GameTestAssertException("Upgrades weg nach dem Laden");
        h.getLevel().removeBlock(at, false);
        int n = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(4), e -> e.getItem().is(PowerRegistry.FLOW_UPGRADE.get()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        same("Upgrades beim Abbau", n, 4);
        h.succeed();
    }
}
