package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.QuarryCore;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.quarry.QuarryFrameBlock;
import com.sqc.nuclearsq.quarry.QuarryRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class QuarryTests {
    private QuarryTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h, boolean power) {
        BigMachine m = BigMachine.QUARRY;
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 2, 1)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("kein BlockEntity");
        var markers = com.sqc.nuclearsq.quarry.QuarryMarkers.get(h.getLevel());
        for (BlockPos p : markers.all()) markers.remove(p);
        if (power) h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        return be;
    }

    private static void markers(GameTestHelper h) {
        for (BlockPos p : new BlockPos[] {new BlockPos(1, 2, 5), new BlockPos(5, 2, 5), new BlockPos(1, 2, 9), new BlockPos(5, 2, 9)}) {
            h.setBlock(p, QuarryRegistry.MARKER.get());
        }
    }

    private static int count(BigMachineBlockEntity be, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < be.items().getSlots(); i++) if (be.items().getStackInSlot(i).is(item)) n += be.items().getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = FLOOR, batch = "quarry_chips", timeoutTicks = 40)
    public static void quarryTakesUpToEightChipsPerKind(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, false);
        QuarryCore q = be.quarry();
        var speed = com.sqc.nuclearsq.quarry.QuarryModule.SPEED;
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var data = new net.minecraft.world.inventory.SimpleContainerData(com.sqc.nuclearsq.quarry.QuarryMenu.DATA);
        data.set(10, 8);
        var menu = new com.sqc.nuclearsq.quarry.QuarryMenu(1, player.getInventory(), be.getBlockPos(), q.chips(), be.items(), data);
        int hotbar = com.sqc.nuclearsq.quarry.QuarryMenu.OWN + 27;
        player.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(QuarryRegistry.MODULES.get(speed).get(), 16));
        menu.quickMoveStack(player, hotbar);
        if (q.chip(speed) != 8 || player.getInventory().getItem(0).getCount() != 8) throw new GameTestAssertException(q.chip(speed) + " Chips eingebaut, " + player.getInventory().getItem(0).getCount() + " uebrig");
        player.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(Items.DIAMOND));
        menu.quickMoveStack(player, hotbar + 1);
        for (int i = 0; i < com.sqc.nuclearsq.quarry.QuarryMenu.CHIP_SLOTS; i++) if (q.chips().getItem(i).is(Items.DIAMOND)) throw new GameTestAssertException("Diamant als Chip angenommen");
        menu.quickMoveStack(player, speed.ordinal());
        if (q.chip(speed) != 0) throw new GameTestAssertException("Chips nicht ausgebaut");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "quarry_orphan", timeoutTicks = 400)
    public static void orphanFrameRemovesItself(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, true);
        markers(h);
        BlockPos lone = new BlockPos(12, 2, 12);
        h.setBlock(lone, QuarryRegistry.FRAME.get());
        h.succeedWhen(() -> {
            QuarryCore q = be.quarry();
            if (q == null || q.phase() < QuarryCore.MINE) throw new GameTestAssertException("Rahmen noch nicht fertig");
            var level = h.getLevel();
            BlockPos held = h.absolutePos(new BlockPos(3, 6, 5)), free = h.absolutePos(lone);
            level.getBlockState(held).randomTick(level, held, level.random);
            level.getBlockState(free).randomTick(level, free, level.random);
            if (!(level.getBlockState(held).getBlock() instanceof QuarryFrameBlock)) throw new GameTestAssertException("Rahmen eines laufenden Steinbruchs entfernt");
            if (!level.getBlockState(free).isAir()) throw new GameTestAssertException("verwaister Rahmen blieb stehen");
        });
    }

    @GameTest(template = FLOOR, batch = "quarry_big", timeoutTicks = 100)
    public static void quarryAcceptsHugeArea(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, false);
        for (BlockPos p : new BlockPos[] {new BlockPos(1, 2, 5), new BlockPos(201, 2, 5), new BlockPos(1, 2, 205), new BlockPos(201, 2, 205)}) {
            h.setBlock(p, QuarryRegistry.MARKER.get());
        }
        h.runAfterDelay(80, () -> {
            QuarryCore q = be.quarry();
            if (q == null || q.min() == null) throw new GameTestAssertException("grosse Zone nicht gefunden");
            if (q.max().getX() - q.min().getX() != 200 || q.max().getZ() - q.min().getZ() != 200) throw new GameTestAssertException("Zone " + q.min() + " bis " + q.max());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "quarry_1", timeoutTicks = 600)
    public static void quarryBuildsFrameAndMines(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, true);
        markers(h);
        BlockPos[] stones = {new BlockPos(2, 2, 6), new BlockPos(3, 2, 7), new BlockPos(4, 2, 8)};
        for (BlockPos p : stones) h.setBlock(p, Blocks.STONE);
        h.succeedWhen(() -> {
            QuarryCore q = be.quarry();
            if (q == null || q.min() == null) throw new GameTestAssertException("keine Zone gefunden (Zustand " + be.stateKey() + ")");
            if (!(h.getBlockState(new BlockPos(5, 6, 9)).getBlock() instanceof QuarryFrameBlock)) throw new GameTestAssertException("Rahmen fehlt auf dem Eckmarker");
            if (!(h.getBlockState(new BlockPos(3, 6, 5)).getBlock() instanceof QuarryFrameBlock)) throw new GameTestAssertException("Rahmenbalken fehlt");
            if (!(h.getBlockState(new BlockPos(3, 2, 5)).getBlock() instanceof QuarryFrameBlock)) throw new GameTestAssertException("unterer Rahmenbalken fehlt");
            for (BlockPos p : new BlockPos[] {new BlockPos(1, 2, 5), new BlockPos(5, 2, 9)}) if (!(h.getBlockState(p).getBlock() instanceof QuarryFrameBlock)) throw new GameTestAssertException("Marker bei " + p + " nicht durch Rahmen ersetzt");
            if (count(be, QuarryRegistry.MARKER_ITEM.get()) != 4) throw new GameTestAssertException(count(be, QuarryRegistry.MARKER_ITEM.get()) + " Marker im Ausgang statt 4");
            for (BlockPos p : stones) if (!h.getBlockState(p).isAir()) throw new GameTestAssertException("Stein bei " + p + " noch da");
            if (count(be, Items.COBBLESTONE) < stones.length) throw new GameTestAssertException("nur " + count(be, Items.COBBLESTONE) + " Bruchstein im Ausgang");
        });
    }

    @GameTest(template = FLOOR, batch = "quarry_2", timeoutTicks = 100)
    public static void quarryIgnoresStrayMarker(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, false);
        markers(h);
        h.setBlock(new BlockPos(3, 2, 5), QuarryRegistry.MARKER.get());
        h.setBlock(new BlockPos(1, 2, 7), QuarryRegistry.MARKER.get());
        h.runAfterDelay(80, () -> {
            QuarryCore q = be.quarry();
            if (q == null || q.min() == null) throw new GameTestAssertException("keine Zone trotz vier Eckmarkern");
            if (!q.min().equals(h.absolutePos(new BlockPos(1, 2, 5))) || !q.max().equals(h.absolutePos(new BlockPos(5, 2, 9)))) throw new GameTestAssertException("falsche Zone " + q.min() + " bis " + q.max());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "quarry_3", timeoutTicks = 100)
    public static void quarryNeedsFourMarkers(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, true);
        for (BlockPos p : new BlockPos[] {new BlockPos(1, 2, 5), new BlockPos(5, 2, 5), new BlockPos(1, 2, 9)}) h.setBlock(p, QuarryRegistry.MARKER.get());
        h.runAfterDelay(80, () -> {
            if (be.quarry() == null || be.quarry().min() != null) throw new GameTestAssertException("Zone aus drei Markern angenommen");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "quarry_4", timeoutTicks = 100)
    public static void quarryWithoutMarkersWaits(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, true);
        h.runAfterDelay(80, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("nicht aufgebaut");
            if (!"no_area".equals(be.stateKey())) throw new GameTestAssertException("Zustand " + be.stateKey() + " statt no_area");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "quarry_5", timeoutTicks = 200)
    public static void quarryWithoutPowerBuildsNothing(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, false);
        markers(h);
        h.runAfterDelay(160, () -> {
            if (h.getBlockState(new BlockPos(1, 3, 5)).getBlock() instanceof QuarryFrameBlock) throw new GameTestAssertException("Rahmen ohne Strom gebaut");
            if (!"no_power".equals(be.stateKey())) throw new GameTestAssertException("Zustand " + be.stateKey() + " statt no_power");
            h.succeed();
        });
    }
}
