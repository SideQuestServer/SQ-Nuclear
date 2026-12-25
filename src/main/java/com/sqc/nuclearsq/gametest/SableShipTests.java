package com.sqc.nuclearsq.gametest;

import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.compat.sable.SableCompat;
import com.sqc.nuclearsq.data.DataControlBlockEntity;
import com.sqc.nuclearsq.data.DataGroups;
import com.sqc.nuclearsq.data.DataRegistry;
import com.sqc.nuclearsq.door.DoorBlockEntity;
import com.sqc.nuclearsq.door.DoorPanelBlock;
import com.sqc.nuclearsq.door.DoorRegistry;
import com.sqc.nuclearsq.power.SolarMath;
import com.sqc.nuclearsq.radiation.RadiationManager;
import com.sqc.nuclearsq.robotics.RobotArmBlockEntity;
import com.sqc.nuclearsq.robotics.RoboticsRegistry;
import com.sqc.nuclearsq.spent.LargeCastorBlock;
import com.sqc.nuclearsq.transport.BigPipeBlock;
import com.sqc.nuclearsq.transport.BigPipeBlockEntity;
import com.sqc.nuclearsq.transport.CableBlock;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.GridNode;
import com.sqc.nuclearsq.transport.GridNodeBlockEntity;
import com.sqc.nuclearsq.transport.GridRegistry;
import com.sqc.nuclearsq.transport.PowerMastBlock;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class SableShipTests {
    private SableShipTests() {}

    private static final String BATCH = "sable_ship";
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private static void check(boolean ok, String msg) {
        if (!ok) throw new GameTestAssertException(msg);
    }

    private static boolean noSable(GameTestHelper h) {
        if (SableCompat.hasPhysics()) return false;
        h.succeed();
        return true;
    }

    private static BlockPos base(GameTestHelper h) {
        return h.absolutePos(new BlockPos(4, 30, 4));
    }

    private static List<ItemEntity> items(ServerLevel level, BlockPos p) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(40));
    }

    private static List<BlockPos> solid(ServerLevel level, BlockPos lo, BlockPos hi) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(lo, hi)) if (!level.getBlockState(p).isAir()) out.add(p.immutable());
        return out;
    }

    private static void wipe(ServerLevel level, List<BlockPos> blocks) {
        for (BlockPos p : blocks) {
            level.removeBlockEntity(p);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
        }
    }

    private static boolean big(Block b) {
        String n = b.getClass().getName();
        return n.contains(".machine.") || n.contains(".turbine.") || n.contains(".crane.") || n.contains(".portal.") || n.contains(".lift.") || n.contains(".quarry.");
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 40)
    public static void movingKeepsContentsAndDropsNothing(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h), to = b.east(12);
        items(level, b).forEach(ItemEntity::discard);
        List<String> bad = new ArrayList<>();
        int filled = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            var id = BuiltInRegistries.BLOCK.getKey(block);
            if (!id.getNamespace().equals(NuclearSQ.MODID) || big(block) || block.asItem() == Items.AIR) continue;
            level.setBlock(b, block.defaultBlockState(), Block.UPDATE_ALL);
            block.setPlacedBy(level, b, level.getBlockState(b), null, new ItemStack(block));
            BlockEntity be = level.getBlockEntity(b);
            if (be != null && fill(level, b)) filled++;
            CompoundTag before = be == null ? null : be.saveCustomOnly(level.registryAccess());
            List<BlockPos> set = solid(level, b.offset(-3, -3, -3), b.offset(3, 28, 3)), moved = set.stream().map(p -> p.offset(12, 0, 0)).toList();
            List<BlockState> states = set.stream().map(level::getBlockState).toList();
            if (set.isEmpty()) continue;
            items(level, b).forEach(ItemEntity::discard);
            ShipRig.move(level, set, b, to, Rotation.NONE);
            for (ItemEntity e : items(level, b)) {
                bad.add(id.getPath() + " verliert " + e.getItem());
                e.discard();
            }
            for (int i = 0; i < set.size(); i++) if (!level.getBlockState(moved.get(i)).is(states.get(i).getBlock())) bad.add(id.getPath() + " Teil " + i + " fehlt");
            BlockEntity now = level.getBlockEntity(to);
            if (before != null && now == null) bad.add(id.getPath() + " ohne Daten");
            if (before != null && now != null && !same(before, now.saveCustomOnly(level.registryAccess()))) bad.add(id.getPath() + " anders: " + before + " -> " + now.saveCustomOnly(level.registryAccess()));
            wipe(level, set);
            wipe(level, moved);
            items(level, b).forEach(ItemEntity::discard);
        }
        for (String s : bad) System.out.println("SABLESHIP " + s);
        System.out.println("SABLESHIP gefuellt " + filled);
        check(bad.isEmpty(), bad.size() + " Bloecke: " + bad.stream().limit(5).toList());
        check(filled > 5, "nur " + filled + " Bloecke mit Inhalt");
        h.succeed();
    }

    private static boolean same(CompoundTag a, CompoundTag b) {
        for (String k : List.of("Panels", "Conn", "Hold", "hottest", "post")) {
            a.remove(k);
            b.remove(k);
        }
        return a.equals(b);
    }

    private static boolean fill(ServerLevel level, BlockPos p) {
        boolean any = false;
        for (Direction d : Direction.values()) {
            IItemHandler items = level.getCapability(Capabilities.ItemHandler.BLOCK, p, d);
            if (items != null && items.getSlots() > 0) any |= items.insertItem(0, new ItemStack(Items.IRON_INGOT, 7), false).getCount() < 7;
            IFluidHandler fluids = level.getCapability(Capabilities.FluidHandler.BLOCK, p, d);
            if (fluids != null) any |= fluids.fill(new FluidStack(Fluids.WATER, 500), IFluidHandler.FluidAction.EXECUTE) > 0;
            var energy = level.getCapability(Capabilities.EnergyStorage.BLOCK, p, d);
            if (energy != null) any |= energy.receiveEnergy(100, false) > 0;
        }
        if (level.getBlockEntity(p) instanceof RobotArmBlockEntity arm) arm.upgrades().setItem(0, new ItemStack(RoboticsRegistry.ARM_UPGRADE.get()));
        return any;
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 40)
    public static void robotArmKeepsItsLinks(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h), to = b.east(12);
        for (Rotation rot : Rotation.values()) {
            BlockPos src = b.north(2), dst = b.east(2);
            level.setBlock(src, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(dst, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(b, RoboticsRegistry.ARM.get().defaultBlockState(), Block.UPDATE_ALL);
            ((ChestBlockEntity) level.getBlockEntity(src)).setItem(0, new ItemStack(Items.IRON_INGOT, 9));
            RobotArmBlockEntity arm = (RobotArmBlockEntity) level.getBlockEntity(b);
            arm.setSource(src, Direction.SOUTH);
            arm.setTarget(dst, Direction.WEST);
            ShipRig.move(level, List.of(b, src, dst), b, to, rot);
            RobotArmBlockEntity now = (RobotArmBlockEntity) level.getBlockEntity(to);
            CompoundTag tag = now.saveCustomOnly(level.registryAccess());
            BlockPos s = ShipRig.at(level, src, b, to, rot), d = ShipRig.at(level, dst, b, to, rot);
            check(s.equals(now.source()) && d.equals(now.target()), rot + ": Quelle " + now.source() + " statt " + s + ", Ziel " + now.target() + " statt " + d);
            check(tag.getByte("srcSide") == rot.rotate(Direction.SOUTH).get3DDataValue() && tag.getByteArray("dstSides")[0] == rot.rotate(Direction.WEST).get3DDataValue(), rot + ": Seiten falsch");
            check(((ChestBlockEntity) level.getBlockEntity(s)).getItem(0).getCount() == 9, rot + ": Kisteninhalt fehlt");
            wipe(level, List.of(to, s, d));
        }
        h.succeed();
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 40)
    public static void mastWiresFollowOrAreCut(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h), to = b.above(20), two = b.east(5), land = b.south(5);
        List<BlockPos> set = new ArrayList<>();
        PowerMastBlock mast = GridRegistry.MAST_SMALL.get();
        for (BlockPos p : List.of(b, two, land)) {
            for (int i = 0; i < mast.height(); i++) {
                level.setBlock(p.above(i), mast.defaultBlockState().setValue(mast.part(), i), FLAGS);
                if (p != land) set.add(p.above(i));
            }
        }
        GridNode.link(GridNode.node(level, b), GridNode.node(level, two));
        GridNode.link(GridNode.node(level, b), GridNode.node(level, land));
        items(level, b).forEach(ItemEntity::discard);
        ShipRig.move(level, set, b, to, Rotation.CLOCKWISE_90);
        BlockPos other = ShipRig.at(level, two, b, to, Rotation.CLOCKWISE_90);
        check(level.getBlockEntity(to) instanceof GridNodeBlockEntity n && n.links().equals(List.of(other)), "Leitung an Bord fehlt");
        check(level.getBlockEntity(other) instanceof GridNodeBlockEntity n && n.links().equals(List.of(to)), "Gegenseite an Bord fehlt");
        check(level.getBlockEntity(land) instanceof GridNodeBlockEntity n && n.links().isEmpty(), "Leitung zum Land haengt noch");
        int wires = items(level, b).stream().mapToInt(e -> e.getItem().getCount()).sum();
        check(wires == GridNode.wireCost(b, land), "Leitungen gefallen: " + wires);
        items(level, b).forEach(ItemEntity::discard);
        wipe(level, solid(level, b.offset(-8, 0, -8), b.offset(8, 45, 8)));
        h.succeed();
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 60)
    public static void conduitSidesTurn(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h), to = b.east(12);
        var pipe = TransportRegistry.PIPES.values().iterator().next().get();
        for (BlockPos p : List.of(b, b.east(), b.south())) level.setBlock(p, pipe.defaultBlockState(), Block.UPDATE_ALL);
        ConduitBlockEntity be = (ConduitBlockEntity) level.getBlockEntity(b);
        while (be.mode(Direction.EAST) != ConduitBlockEntity.OFF) be.cycle(Direction.EAST, true);
        BlockPos c = b.above(3);
        level.setBlock(c, TransportRegistry.CABLES.get(TransportTier.HARDENED).get().defaultBlockState().setValue(CableBlock.MOUNT, Direction.EAST), Block.UPDATE_ALL);
        ShipRig.move(level, List.of(b, b.east(), b.south(), c), b, to, Rotation.CLOCKWISE_90);
        ConduitBlockEntity now = (ConduitBlockEntity) level.getBlockEntity(to);
        check(now.mode(Direction.SOUTH) == ConduitBlockEntity.OFF && now.mode(Direction.EAST) == ConduitBlockEntity.AUTO, "Seiten nicht gedreht");
        check(level.getBlockState(to.above(3)).getValue(CableBlock.MOUNT) == Direction.SOUTH, "Kabel haengt an falscher Seite");
        h.runAfterDelay(5, () -> {
            check(now.side(Direction.SOUTH) == com.sqc.nuclearsq.transport.ConduitSide.NONE && now.side(Direction.WEST) == com.sqc.nuclearsq.transport.ConduitSide.ON, "Rohr falsch verbunden");
            wipe(level, solid(level, to.offset(-3, 0, -3), to.offset(3, 5, 3)));
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 40)
    public static void multiPartBlocksTurn(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h), to = b.east(12);
        LargeCastorBlock castor = (LargeCastorBlock) BuiltInRegistries.BLOCK.stream().filter(x -> x instanceof LargeCastorBlock).findFirst().orElseThrow();
        for (Rotation rot : Rotation.values()) {
            level.setBlock(b, castor.defaultBlockState(), Block.UPDATE_ALL);
            castor.setPlacedBy(level, b, castor.defaultBlockState(), null, ItemStack.EMPTY);
            LargeCastorBlock.entity(level, b, level.getBlockState(b)).items().setStackInSlot(0, new ItemStack(Items.IRON_INGOT, 5));
            ShipRig.move(level, solid(level, b, b.offset(1, 2, 1)), b, to, rot);
            check(items(level, b).isEmpty(), rot + ": Castor laesst fallen " + items(level, b));
            var be = LargeCastorBlock.entity(level, to, level.getBlockState(to));
            check(be != null && be.items().getStackInSlot(0).getCount() == 5, rot + ": Castor-Inhalt fehlt");
            int parts = 0;
            for (BlockPos p : solid(level, to.offset(-2, 0, -2), to.offset(2, 3, 2))) if (LargeCastorBlock.master(p, level.getBlockState(p)).equals(be.getBlockPos())) parts++;
            check(parts == LargeCastorBlock.PARTS, rot + ": Castor hat " + parts + " Teile");
            wipe(level, solid(level, to.offset(-2, 0, -2), to.offset(2, 3, 2)));
            items(level, b).forEach(ItemEntity::discard);
            for (Direction.Axis axis : Direction.Axis.values()) {
                for (int q = 0; q < 4; q++) {
                    BlockPos p = BigPipeBlock.cell(b, axis, q);
                    level.setBlock(p, TransportRegistry.BIG_PIPE.get().defaultBlockState().setValue(BigPipeBlock.AXIS, axis).setValue(BigPipeBlock.QUAD, q), FLAGS);
                    ((BigPipeBlockEntity) level.getBlockEntity(p)).tank().fill(new FluidStack(Fluids.WATER, 100 + q), IFluidHandler.FluidAction.EXECUTE);
                }
                ShipRig.move(level, solid(level, b, b.offset(1, 1, 1)), b, to, rot);
                BlockState s = level.getBlockState(to);
                Direction.Axis a = s.getValue(BigPipeBlock.AXIS);
                BlockPos o = BigPipeBlock.origin(to, a, s.getValue(BigPipeBlock.QUAD));
                check(BigPipeBlock.slice(level, o, a), rot + " " + axis + ": grosses Rohr zerfallen");
                int water = 0;
                for (int q = 0; q < 4; q++) water += ((BigPipeBlockEntity) level.getBlockEntity(BigPipeBlock.cell(o, a, q))).tank().getFluidAmount();
                check(items(level, b).isEmpty(), rot + " " + axis + ": Rohr laesst fallen " + items(level, b));
                check(water == 406, rot + " " + axis + ": Wasser " + water);
                wipe(level, solid(level, to.offset(-2, -2, -2), to.offset(2, 3, 2)));
                items(level, b).forEach(ItemEntity::discard);
            }
        }
        h.succeed();
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 200)
    public static void turnedDoorStillOpens(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h), to = b.east(12);
        level.setBlock(b, DoorRegistry.CONTROLLER.get().defaultBlockState(), Block.UPDATE_ALL);
        for (int x = 0; x < 3; x++) for (int y = 1; y < 4; y++) {
            level.setBlock(b.offset(x, y, 0), DoorRegistry.HANGAR_PANEL.get().defaultBlockState().setValue(DoorPanelBlock.AXIS, Direction.Axis.Z), Block.UPDATE_ALL);
        }
        DoorBlockEntity door = (DoorBlockEntity) level.getBlockEntity(b);
        check(door.setOpen(true) == null, "Tor oeffnet an Land nicht");
        h.runAfterDelay(DoorBlockEntity.MIN_TRAVEL + 10, () -> {
            ShipRig.move(level, solid(level, b, b.offset(2, 3, 0)), b, to, Rotation.CLOCKWISE_90);
            DoorBlockEntity now = (DoorBlockEntity) level.getBlockEntity(to);
            check(now.open() && now.panels().size() == 9 && now.axis() == Direction.Axis.X, "Tor nach dem Drehen: " + now.open() + " " + now.panels().size() + " " + now.axis());
            check(now.panels().stream().allMatch(p -> level.getBlockState(p).getBlock() instanceof DoorPanelBlock
                    && level.getBlockState(p).getValue(DoorPanelBlock.PHASE) == DoorPanelBlock.Phase.OPEN), "Tor steht nicht mehr offen");
            check(now.setOpen(false) == null, "Tor schliesst nicht");
            h.runAfterDelay(DoorBlockEntity.MIN_TRAVEL + 30, () -> {
                check(now.closed() && now.panels().size() == 9, "Tor nicht zu: " + now.panels().size());
                wipe(level, solid(level, to.offset(-3, 0, -3), to.offset(3, 4, 3)));
                h.succeed();
            });
        });
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 200)
    public static void worldIsSeenFromTheShip(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h);
        level.setBlock(b, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.above(), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        BlockPos ship = ShipRig.assemble(level, b, List.of(b, b.above()), b, b.above());
        check(SableCompat.isOnSubLevel(level, ship) && !ship.closerThan(b, 1000), "kein Schiff");
        Vec3 there = Vec3.atCenterOf(ship.above()), here = SableCompat.toWorld(level, there);
        check(here.distanceTo(Vec3.atCenterOf(b.above())) < 1, "Schiff liegt bei " + here);
        check(SableCompat.toShip(level, ship, here).distanceTo(there) < 1e-3, "Rueckrechnung falsch");
        check(SableCompat.toShip(level, b, here) == here, "Land umgerechnet");
        check(SableCompat.distSqr(level, b, ship) < 4, "Abstand falsch");
        BlockPos at = BlockPos.containing(here);
        RadiationManager.emit(level, at.east(3), 50);
        double world = RadiationManager.rateAt(level, here), local = RadiationManager.rateAt(level, there);
        check(world > 0 && Math.abs(world - local) < 1e-6, "Strahlung an Bord " + local + " statt " + world);
        level.setDayTime(6000);
        float open = SolarMath.factor(level, ship.above(2));
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 6, -1), at.offset(1, 6, 1))) level.setBlock(p, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        h.runAfterDelay(20, () -> {
            float roof = SolarMath.factor(level, ship.above(2));
            ShipRig.scrap(level, ship);
            wipe(level, solid(level, at.offset(-1, 6, -1), at.offset(1, 6, 1)));
            check(open > 0 && roof == 0, "Sonne offen " + open + ", unter Dach " + roof);
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 200)
    public static void hopperOnTheShipPicksUpItems(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h).above(16);
        level.setBlock(b, com.sqc.nuclearsq.extractor.ExtractorRegistry.HOPPER.get().defaultBlockState(), Block.UPDATE_ALL);
        BlockPos ship = ShipRig.assemble(level, b, List.of(b), b, b);
        h.onEachTick(() -> {
            if (level.getGameTime() % 10 != 0 || !SableCompat.isOnSubLevel(level, ship)) return;
            Vec3 at = SableCompat.toWorld(level, Vec3.atCenterOf(ship).add(0, 0.6, 0));
            ItemEntity e = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(Items.IRON_INGOT), 0, 0, 0);
            e.setNoGravity(true);
            level.addFreshEntity(e);
        });
        h.runAfterDelay(80, () -> {
            int got = ((com.sqc.nuclearsq.extractor.VacuumHopperBlockEntity) level.getBlockEntity(ship)).buffer().countItem(Items.IRON_INGOT);
            ShipRig.scrap(level, ship);
            items(level, b).forEach(ItemEntity::discard);
            check(got > 0, "Trichter an Bord sammelt nichts ein");
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 40)
    public static void groupsAndSourcesFollow(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h), src = b.east(2), to = b.east(12);
        level.setBlock(b, DataRegistry.LEVER.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(src, DataRegistry.AREA_SENSOR.get().defaultBlockState(), Block.UPDATE_ALL);
        level.setBlock(b.east(), DataRegistry.CABLE.get().defaultBlockState(), Block.UPDATE_ALL);
        CompoundTag tag = level.getBlockEntity(b).saveWithFullMetadata(level.registryAccess());
        tag.put("source", net.minecraft.nbt.NbtUtils.writeBlockPos(src));
        level.getBlockEntity(b).loadWithComponents(tag, level.registryAccess());
        DataGroups.set(level, b.east(), "", "Bord", java.util.Set.of(src), null);
        check(DataGroups.of(level, src).equals("Bord"), "Gruppe an Land fehlt");
        ShipRig.move(level, List.of(b, b.east(), src), b, to, Rotation.CLOCKWISE_180);
        BlockPos now = ShipRig.at(level, src, b, to, Rotation.CLOCKWISE_180);
        check(now.equals(((DataControlBlockEntity) level.getBlockEntity(to)).source()), "Hebel verlor seine Quelle");
        check(DataGroups.of(level, now).equals("Bord") && DataGroups.of(level, src).isEmpty(), "Gruppe zog nicht mit");
        wipe(level, List.of(to, now, ShipRig.at(level, b.east(), b, to, Rotation.CLOCKWISE_180)));
        h.succeed();
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 40)
    public static void everySmallBlockTurns(GameTestHelper h) {
        List<String> bad = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(NuclearSQ.MODID) || big(block)) continue;
            for (BlockState s : block.getStateDefinition().getPossibleStates()) {
                boolean sided = s.getValues().entrySet().stream().anyMatch(e -> e.getValue() instanceof Direction d && d.getAxis().isHorizontal()
                        || e.getValue() instanceof Direction.Axis a && a.isHorizontal());
                BlockState once = s.rotate(Rotation.CLOCKWISE_90), round = once.rotate(Rotation.CLOCKWISE_90).rotate(Rotation.CLOCKWISE_180);
                if (round != s || !(block instanceof DoorPanelBlock) && sided && once == s) {
                    bad.add(BuiltInRegistries.BLOCK.getKey(block).getPath());
                    break;
                }
            }
        }
        for (String x : bad) System.out.println("SABLESHIP dreht nicht: " + x);
        check(bad.isEmpty(), "drehen nicht richtig: " + bad);
        h.succeed();
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 40)
    public static void partsHoldTogether(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos b = base(h);
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof LargeCastorBlock || block instanceof PowerMastBlock || block instanceof com.sqc.nuclearsq.power.RtgBlock
                    || block instanceof com.sqc.nuclearsq.tool.ToolbenchBlock)) continue;
            level.setBlock(b, block.defaultBlockState(), Block.UPDATE_ALL);
            block.setPlacedBy(level, b, block.defaultBlockState(), null, ItemStack.EMPTY);
            List<BlockPos> set = solid(level, b.offset(-2, 0, -2), b.offset(2, 110, 2)), seen = new ArrayList<>(List.of(b));
            for (int i = 0; i < seen.size(); i++) for (Direction d : Direction.values()) {
                BlockPos n = seen.get(i).relative(d);
                if (!seen.contains(n) && com.sqc.nuclearsq.compat.create.PartsAttachment.together(level.getBlockState(seen.get(i)), level, seen.get(i), d)) seen.add(n);
            }
            wipe(level, set);
            items(level, b).forEach(ItemEntity::discard);
            check(seen.size() == set.size() && set.size() > 1, block + " haelt nur " + seen.size() + " von " + set.size() + " Teilen zusammen");
        }
        h.succeed();
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 200)
    public static void cableCarriesPowerOnTheShip(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h).above(8);
        List<BlockPos> set = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            level.setBlock(b.east(i), TransportRegistry.CABLES.get(TransportTier.HARDENED).get().defaultBlockState(), Block.UPDATE_ALL);
            set.add(b.east(i));
        }
        level.setBlock(b.east(5), TransportRegistry.POWER_GATE.get().defaultBlockState().setValue(com.sqc.nuclearsq.transport.PowerGateBlock.FACING, Direction.EAST), Block.UPDATE_ALL);
        set.add(b.east(5));
        BlockPos ship = ShipRig.assemble(level, b, set, b, b.east(5));
        int[] t = {0};
        h.onEachTick(() -> {
            if (t[0]++ > 100 || !(level.getBlockEntity(ship) instanceof ConduitBlockEntity c)) return;
            c.energySide(Direction.WEST).receiveEnergy(1000, false);
        });
        h.runAfterDelay(100, () -> {
            int got = level.getBlockEntity(ship.east(5)).saveCustomOnly(level.registryAccess()).getInt("Stored");
            ShipRig.scrap(level, ship);
            check(got > 1000, "Am Ende der Leitung an Bord nur " + got + " FE");
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = BATCH, timeoutTicks = 40)
    public static void bigMachinesAreNotMovable(GameTestHelper h) {
        var tag = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, net.minecraft.resources.ResourceLocation.parse("create:non_movable"));
        List<String> bad = new ArrayList<>();
        for (Block block : BuiltInRegistries.BLOCK) {
            BlockState s = block.defaultBlockState();
            if ((com.sqc.nuclearsq.kit.MachineKits.isPart(s) || block instanceof com.sqc.nuclearsq.portal.PortalBlock) && !s.is(tag)) bad.add(BuiltInRegistries.BLOCK.getKey(block).toString());
        }
        check(bad.isEmpty(), "fehlt in data/create/tags/block/non_movable.json: " + bad);
        h.succeed();
    }

    @GameTest(template = "floor", batch = "sable_kits", timeoutTicks = 200)
    public static void movedMachineDropsOneKit(GameTestHelper h) {
        if (noSable(h)) return;
        ServerLevel level = h.getLevel();
        BlockPos b = base(h);
        List<BlockPos> all = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            BlockPos at = b.south(12 * i);
            var pl = com.sqc.nuclearsq.kit.MachineKits.placement(com.sqc.nuclearsq.kit.MachineKits.def(i == 0 ? "small_parts_assembler" : "greenhouse_mini"), at, Direction.SOUTH);
            com.sqc.nuclearsq.kit.MachineKits.place(level, pl);
            for (BlockPos p : pl.footprint()) if (!level.getBlockState(p).isAir()) all.add(p.immutable());
        }
        BlockPos gate = b.south(24);
        Block portal = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "portal_sqc"));
        level.setBlock(gate, portal.defaultBlockState(), Block.UPDATE_ALL);
        portal.setPlacedBy(level, gate, level.getBlockState(gate), null, new ItemStack(portal));
        all.addAll(solid(level, gate.offset(-2, 0, -2), gate.offset(2, 5, 2)));
        level.setBlock(b.above(20), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
        all.add(b.above(20));
        h.runAfterDelay(5, () -> {
            int[] put = {0};
            for (BlockPos p : all) for (Direction d : Direction.values()) {
                IItemHandler ih = level.getCapability(Capabilities.ItemHandler.BLOCK, p, d);
                if (ih != null) for (int i = 0; i < ih.getSlots(); i++) {
                    put[0] += 16 - ih.insertItem(i, new ItemStack(Items.IRON_INGOT, 16), false).getCount();
                    put[0] += 16 - ih.insertItem(i, new ItemStack(Items.WHEAT_SEEDS, 16), false).getCount();
                }
            }
            check(put[0] > 0, "Maschinen nehmen nichts an");
            items(level, b).forEach(ItemEntity::discard);
            ShipRig.move(level, all, b, b.east(24), Rotation.NONE);
            h.runAfterDelay(5, () -> {
                int kits = 0, portals = 0, goods = 0;
                for (ItemEntity e : items(level, b)) {
                    ItemStack st = e.getItem();
                    if (st.is(Items.IRON_INGOT) || st.is(Items.WHEAT_SEEDS)) goods += st.getCount();
                    else if (st.is(portal.asItem())) portals += st.getCount();
                    else kits += st.getCount();
                }
                List<BlockPos> left = all.stream().flatMap(p -> java.util.stream.Stream.of(p, p.east(24))).filter(p -> !level.getBlockState(p).isAir()).toList();
                check(left.size() == 1 && level.getBlockState(b.above(20).east(24)).is(Blocks.STONE), left.size() + " Bloecke statt 1 uebrig");
                check(kits == 2 && portals == 1 && goods == put[0], kits + " Kits, " + portals + " Portale, " + goods + " statt " + put[0] + " Items");
                wipe(level, left);
                items(level, b).forEach(ItemEntity::discard);
                h.succeed();
            });
        });
    }
}
