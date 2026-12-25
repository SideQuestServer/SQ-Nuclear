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
    private static final java.util.List<BlockPos> BUILT = new java.util.ArrayList<>();

    private static BigMachineBlockEntity build(GameTestHelper h, boolean power) {
        BigMachine m = BigMachine.QUARRY;
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 2, 1)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (BlockPos old : BUILT) if (h.getLevel().getBlockEntity(old) instanceof BigMachineBlockEntity) h.getLevel().setBlockAndUpdate(old, Blocks.AIR.defaultBlockState());
        BUILT.clear();
        BUILT.add(ctrl);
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
        var menu = new com.sqc.nuclearsq.quarry.QuarryMenu(1, player.getInventory(), be.getBlockPos(), q.chips(), be.items(), q.stock(), data);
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

    @GameTest(template = FLOOR, batch = "quarry_fill", timeoutTicks = 2400)
    public static void quarryRefillsWithDeliveredMaterialAndKeepsCaves(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, true);
        QuarryCore q0 = be.quarry();
        q0.chips().setItem(com.sqc.nuclearsq.quarry.QuarryModule.SPEED.ordinal(), new net.minecraft.world.item.ItemStack(QuarryRegistry.MODULES.get(com.sqc.nuclearsq.quarry.QuarryModule.SPEED).get(), 8));
        markers(h);
        h.setBlock(new BlockPos(3, 2, 7), Blocks.AIR);
        h.setBlock(new BlockPos(2, 3, 6), Blocks.DIRT);
        var port = be.itemsAt("item_in");
        if (!net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(be.itemsAt("item_out"), new net.minecraft.world.item.ItemStack(Items.COBBLESTONE, 4), false).is(Items.COBBLESTONE)) throw new GameTestAssertException("Ausgang nimmt Fuellmaterial an");
        if (!net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(port, new net.minecraft.world.item.ItemStack(Items.STONE, 4), false).is(Items.STONE)) throw new GameTestAssertException("Stein als Fuellmaterial angenommen");
        net.minecraft.server.level.ServerPlayer sp = net.neoforged.neoforge.common.util.FakePlayerFactory.get(h.getLevel(), new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("quarry_lock".getBytes()), "quarry_lock"));
        be.setOwner(sp.getUUID());
        boolean[] started = {false};
        net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(port, new net.minecraft.world.item.ItemStack(Items.COBBLESTONE, 5), false);
        boolean[] given = {false};
        h.succeedWhen(() -> {
            QuarryCore q = be.quarry();
            if (!started[0] && q.phase() == QuarryCore.DONE) {
                if (!q.canFill()) throw new GameTestAssertException("Auffuellen nach fertigem Lauf nicht waehlbar");
                if (!h.getBlockState(new BlockPos(3, 1, 7)).isAir()) throw new GameTestAssertException("ohne Auswahl aufgefuellt");
                var pl = new com.sqc.nuclearsq.kit.MachineKits.Placement(com.sqc.nuclearsq.kit.MachineKits.def("quarry"), be.getBlockPos(), 0);
                if (!com.sqc.nuclearsq.kit.MachineKits.mayTake(h.getLevel(), pl, sp)) throw new GameTestAssertException("fertiger Steinbruch nicht abbaubar");
                var menu = new com.sqc.nuclearsq.quarry.QuarryMenu(1, sp.getInventory(), be.getBlockPos(), q.chips(), be.items(), q.stock(), new net.minecraft.world.inventory.SimpleContainerData(com.sqc.nuclearsq.quarry.QuarryMenu.DATA));
                if (!menu.clickMenuButton(sp, 0) || q.phase() != QuarryCore.FILL) throw new GameTestAssertException("Programm Auffuellen startet nicht");
                started[0] = true;
            }
            if (q.phase() == QuarryCore.FILL) {
                boolean top = false, bottomOpen = false;
                for (int x = 2; x <= 4; x++) for (int z = 6; z <= 8; z++) {
                    top |= !h.getBlockState(new BlockPos(x, 3, z)).isAir();
                    bottomOpen |= h.getBlockState(new BlockPos(x, 1, z)).isAir();
                }
                if (top && bottomOpen) throw new GameTestAssertException("oben gefuellt bevor unten fertig");
            }
            if (!given[0] && q.phase() == QuarryCore.FILL && "no_material".equals(q.state())) {
                net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(port, new net.minecraft.world.item.ItemStack(Items.COBBLESTONE, 64), false);
                net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(port, new net.minecraft.world.item.ItemStack(Items.COBBLESTONE, 64), false);
                net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(port, new net.minecraft.world.item.ItemStack(Items.DIRT, 64), false);
                given[0] = true;
            }
            if (q.phase() != QuarryCore.DONE) throw new GameTestAssertException("noch nicht fertig (Phase " + q.phase() + ", " + q.state() + ")");
            if (!given[0]) throw new GameTestAssertException("ohne genug Material aufgefuellt");
            if (!started[0]) throw new GameTestAssertException("Auffuellen nie gestartet");
            if (q.canFill()) throw new GameTestAssertException("nach dem Auffuellen erneut waehlbar");
            if (!h.getBlockState(new BlockPos(2, 3, 6)).is(Blocks.DIRT)) throw new GameTestAssertException("Erde nicht wieder als Erde gesetzt");
            if (!h.getBlockState(new BlockPos(3, 2, 7)).isAir()) throw new GameTestAssertException("Hoehle zugeschuettet");
            for (int x = 2; x <= 4; x++) for (int z = 6; z <= 8; z++) {
                if (!h.getBlockState(new BlockPos(x, 4, z)).isAir()) throw new GameTestAssertException("ueber der Oberflaeche aufgefuellt bei " + x + "/" + z);
                for (int y = 1; y <= 3; y++) {
                    if (x == 3 && y == 2 && z == 7 || x == 2 && y == 3 && z == 6) continue;
                    if (!h.getBlockState(new BlockPos(x, y, z)).is(Blocks.COBBLESTONE)) throw new GameTestAssertException("kein Bruchstein bei " + x + "/" + y + "/" + z);
                }
            }
        });
    }

    @GameTest(template = FLOOR, batch = "quarry_travel", timeoutTicks = 600)
    public static void quarrySpeedChipsSpeedUpTravel(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, true);
        be.quarry().chips().setItem(com.sqc.nuclearsq.quarry.QuarryModule.SPEED.ordinal(), new net.minecraft.world.item.ItemStack(QuarryRegistry.MODULES.get(com.sqc.nuclearsq.quarry.QuarryModule.SPEED).get(), 8));
        for (BlockPos p : new BlockPos[] {new BlockPos(1, 2, 5), new BlockPos(9, 2, 5), new BlockPos(1, 2, 13), new BlockPos(9, 2, 13)}) h.setBlock(p, QuarryRegistry.MARKER.get());
        for (int x = 2; x <= 8; x++) for (int z = 6; z <= 12; z++) for (int y = 2; y <= 3; y++) h.setBlock(new BlockPos(x, y, z), Blocks.AIR);
        h.setBlock(new BlockPos(2, 2, 6), Blocks.STONE);
        h.setBlock(new BlockPos(8, 2, 12), Blocks.STONE);
        BlockPos far = h.absolutePos(new BlockPos(2, 2, 6));
        h.succeedWhen(() -> {
            QuarryCore q = be.quarry();
            net.minecraft.nbt.CompoundTag t = q == null ? new net.minecraft.nbt.CompoundTag() : q.syncTag();
            if (q == null || q.mined() < 1 || !t.contains("work") || t.getLong("work") != far.asLong()) throw new GameTestAssertException("faehrt noch nicht zum zweiten Stein");
            if (t.getInt("travel") > 15) throw new GameTestAssertException("Fahrt dauert " + t.getInt("travel") + " Ticks trotz 8 Tempo-Modulen");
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
        var markers = com.sqc.nuclearsq.quarry.QuarryMarkers.get(h.getLevel());
        var box = h.getBounds();
        for (BlockPos p : markers.all()) if (!box.contains(net.minecraft.world.phys.Vec3.atCenterOf(p))) markers.remove(p);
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
