package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.CreativeConsumerBlockEntity;
import com.sqc.nuclearsq.machine.CreativeSourceBlockEntity;
import com.sqc.nuclearsq.machine.CreativeSourceMenu;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.registry.ModFluids;
import com.sqc.nuclearsq.registry.TestSourceRegistry;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class CreativeConsumerTests {
    private CreativeConsumerTests() {}

    private static final String FLOOR = "floor", BATCH = "creative_consumer";
    private static final BlockPos SRC = new BlockPos(2, 4, 7), END = new BlockPos(6, 4, 7);

    private static CreativeConsumerBlockEntity line(GameTestHelper h, Block source, Block conduit, Block consumer) {
        h.setBlock(SRC, source);
        for (int x = 3; x <= 5; x++) h.setBlock(new BlockPos(x, 4, 7), conduit);
        h.setBlock(END, consumer);
        return h.getBlockEntity(END);
    }

    private static Fluid steam() {
        return ModFluids.STEAM.source.get();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 200)
    public static void energyConsumerDrainsCable(GameTestHelper h) {
        CreativeConsumerBlockEntity c = line(h, TestSourceRegistry.ENERGY_SOURCE.get(), TransportRegistry.CABLES.get(TransportTier.BASIC).get(),
                TestSourceRegistry.ENERGY_CONSUMER.get());
        int rate = TransportTier.BASIC.cableRate;
        h.runAfterDelay(100, () -> {
            if (c.energyRate() < rate * 9L / 10) throw new GameTestAssertException("Verbraucher nimmt nur " + c.energyRate() + " von " + rate + " FE/t");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 200)
    public static void fluidConsumerDrainsSteamPipe(GameTestHelper h) {
        CreativeConsumerBlockEntity c = line(h, TestSourceRegistry.FLUID_SOURCE.get(), TransportRegistry.PIPES.get(TransportTier.BASIC).get(),
                TestSourceRegistry.FLUID_CONSUMER.get());
        ((CreativeSourceBlockEntity) h.getBlockEntity(SRC)).setFluid(steam());
        h.runAfterDelay(100, () -> {
            if (c.fluidRate(steam()) < 100) throw new GameTestAssertException("Verbraucher nimmt nur " + c.fluidRate(steam()) + " mB/t Dampf");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 200)
    public static void fluidConsumerEmptiesStorageTank(GameTestHelper h) {
        BigMachine m = BigMachine.STORAGE_TANK_SMALL;
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 4, 2)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        m.structure.cells(ctrl, 0).forEach(c -> h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState()));
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("Lagertank ohne Controller");
        BigMachine.Port p = m.port("fluid_out");
        BlockPos out = m.structure.world(ctrl, 0, p.x(), p.y(), p.z());
        be.tank("fluid_in").fill(new FluidStack(steam(), 100_000), IFluidHandler.FluidAction.EXECUTE);
        for (Direction d : Direction.values()) {
            if (h.getLevel().isEmptyBlock(out.relative(d))) h.getLevel().setBlockAndUpdate(out.relative(d), TestSourceRegistry.FLUID_CONSUMER.get().defaultBlockState());
        }
        h.succeedWhen(() -> {
            if (!be.tank("fluid_in").isEmpty()) throw new GameTestAssertException("Lagertank nicht leer: " + be.tank("fluid_in").getFluidAmount());
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 100)
    public static void energyConsumerPullsFromNeighbour(GameTestHelper h) {
        h.setBlock(END, TestSourceRegistry.ENERGY_SOURCE.get());
        h.setBlock(END.west(), TestSourceRegistry.ENERGY_CONSUMER.get());
        CreativeConsumerBlockEntity e = h.getBlockEntity(END.west());
        h.runAfterDelay(50, () -> {
            if (e.energyRate() < Integer.MAX_VALUE) throw new GameTestAssertException("Strom direkt nur " + e.energyRate());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 20)
    public static void consumersGiveNothingBack(GameTestHelper h) {
        h.setBlock(SRC, TestSourceRegistry.ENERGY_CONSUMER.get());
        h.setBlock(END, TestSourceRegistry.FLUID_CONSUMER.get());
        for (Direction d : Direction.values()) {
            var e = h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, h.absolutePos(SRC), d);
            var f = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, h.absolutePos(END), d);
            if (e == null || e.receiveEnergy(5_000_000, false) != 5_000_000 || e.extractEnergy(1000, false) != 0 || e.receiveEnergy(-5, false) != 0) {
                throw new GameTestAssertException("Strom-Verbraucher falsch an " + d);
            }
            if (f == null || f.fill(new FluidStack(steam(), 500_000), IFluidHandler.FluidAction.EXECUTE) != 500_000
                    || !f.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty()) {
                throw new GameTestAssertException("Flüssigkeits-Verbraucher falsch an " + d);
            }
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 20)
    public static void fluidSourceOffersEveryFluid(GameTestHelper h) {
        h.setBlock(SRC, TestSourceRegistry.FLUID_SOURCE.get());
        CreativeSourceBlockEntity be = h.getBlockEntity(SRC);
        CreativeSourceMenu menu = CreativeSourceMenu.of(1, be);
        var creative = h.makeMockPlayer(GameType.CREATIVE);
        var fluids = CreativeSourceMenu.fluids();
        for (ModFluids.Entry e : ModFluids.ALL) {
            Fluid f = e.source.get();
            if (!fluids.contains(f)) throw new GameTestAssertException(e.id + " fehlt in der Auswahl");
            if (!menu.clickMenuButton(creative, BuiltInRegistries.FLUID.getId(f)) || be.fluid() != f || menu.fluid() != f
                    || be.tank.drain(1000, IFluidHandler.FluidAction.EXECUTE).getFluid() != f) throw new GameTestAssertException(e.id + " wird nicht geliefert");
        }
        Fluid last = be.fluid();
        int water = BuiltInRegistries.FLUID.getId(Fluids.WATER);
        if (menu.clickMenuButton(h.makeMockPlayer(GameType.SURVIVAL), water) || be.fluid() != last) throw new GameTestAssertException("Umstellen geht ohne Kreativmodus");
        if (menu.clickMenuButton(creative, BuiltInRegistries.FLUID.getId(Fluids.EMPTY)) || menu.clickMenuButton(creative, BuiltInRegistries.FLUID.getId(Fluids.FLOWING_WATER))
                || menu.clickMenuButton(creative, -1) || be.fluid() != last) throw new GameTestAssertException("Ungueltige Sorte angenommen");
        h.succeed();
    }
}
