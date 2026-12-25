package com.sqc.nuclearsq.gametest;

import java.util.UUID;
import java.util.function.Consumer;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.SingleSources;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.lift.LiftDriveBlock;
import com.sqc.nuclearsq.lift.LiftDriveBlockEntity;
import com.sqc.nuclearsq.lift.LiftRegistry;
import com.sqc.nuclearsq.lift.LiftStopBlock;
import com.sqc.nuclearsq.lift.LiftStopBlockEntity;
import com.sqc.nuclearsq.lift.LiftStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import com.sqc.nuclearsq.lift.LiftPlatformEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class LiftTests {
    private LiftTests() {}

    private static final String FLOOR = "floor";
    private static final BlockPos POWER = new BlockPos(4, 3, 4), LOW = new BlockPos(4, 4, 4), HIGH = new BlockPos(4, 7, 4), CAR = LOW.above();

    private static LiftDriveBlockEntity build(GameTestHelper h, boolean power, Direction side, BlockPos high) {
        h.setBlock(POWER, LiftRegistry.DRIVE.get().defaultBlockState().setValue(LiftDriveBlock.FACING, side));
        LiftDriveBlockEntity drive = (LiftDriveBlockEntity) h.getBlockEntity(POWER);
        if (drive.id() == null) throw new GameTestAssertException("Stromschiene ohne Kennung");
        for (BlockPos p : new BlockPos[] { LOW, high }) {
            h.setBlock(p, LiftRegistry.STOP.get().defaultBlockState().setValue(LiftStopBlock.FACING, side));
            ((LiftStopBlockEntity) h.getBlockEntity(p)).attach(drive.id());
        }
        if (drive.stops().size() != 2) throw new GameTestAssertException("Portschienen nicht verknuepft");
        BlockPos car = LOW.above();
        h.setBlock(car, LiftRegistry.FLOOR.get());
        h.setBlock(car.relative(side), LiftRegistry.FLOOR.get());
        h.setBlock(car.above(), Blocks.CHEST);
        if (h.getBlockEntity(car.above()) instanceof ChestBlockEntity c) c.setItem(0, new ItemStack(Items.DIAMOND, 3));
        if (power) drive.energy().receiveEnergy(LiftDriveBlockEntity.MAX_IN, false);
        return drive;
    }

    private static LiftDriveBlockEntity build(GameTestHelper h, boolean power) {
        return build(h, power, Direction.EAST, HIGH);
    }

    private static void arrived(GameTestHelper h, BlockPos floor) {
        h.assertBlockPresent(LiftRegistry.FLOOR.get(), floor);
        h.assertBlockPresent(Blocks.CHEST, floor.above());
        if (!(h.getBlockEntity(floor.above()) instanceof ChestBlockEntity c) || c.getItem(0).getCount() != 3)
            throw new GameTestAssertException("Kisteninhalt fehlt");
    }

    private static void rideFast(GameTestHelper h, Direction side, BlockPos high, boolean down) {
        LiftDriveBlockEntity drive = build(h, true, side, high);
        drive.setSpeed(LiftDriveBlockEntity.MAX_SPEED);
        BlockPos seat = LOW.above().relative(side), end = high.above().relative(side);
        Pig pig = h.spawn(EntityType.PIG, Vec3.atBottomCenterOf(seat.above()));
        pig.setNoAi(true);
        int[] ticks = { 0 };
        h.onEachTick(() -> {
            for (LiftPlatformEntity e : h.getLevel().getEntitiesOfClass(LiftPlatformEntity.class, new AABB(h.absolutePos(POWER)).inflate(16))) {
                AABB top = e.getBoundingBox().move(0, 0.5, 0).deflate(0.1);
                if (!h.getLevel().getEntityCollisions(null, top).isEmpty())
                    throw new GameTestAssertException("Kabine stoesst Spieler auf dem Server weg");
            }
        });
        h.startSequence()
                .thenExecute(() -> drive.go(1))
                .thenWaitUntil(() -> arrived(h, high.above()))
                .thenExecute(() -> {
                    if (down) drive.go(0);
                })
                .thenWaitUntil(() -> arrived(h, down ? LOW.above() : high.above()))
                .thenIdle(5)
                .thenExecute(() -> {
                    BlockPos want = (down ? seat : end).above();
                    Vec3 at = pig.position().subtract(Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO)));
                    if (!pig.isAlive() || Math.abs(at.y - want.getY()) > 0.1 || Math.floor(at.x) != want.getX() || Math.floor(at.z) != want.getZ())
                        throw new GameTestAssertException("Schwein faellt von der Kabine: " + at + " statt " + want);
                    if (pig.getHealth() < pig.getMaxHealth()) throw new GameTestAssertException("Schwein hat Fallschaden");
                })
                .thenSucceed();
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 20)
    public static void fallGuardOnlyInsideCabin(GameTestHelper h) {
        AABB area = new AABB(0, 0.5, 0, 3, 4, 3);
        double pad = 2.5 + LiftDriveBlockEntity.MAX_SPEED / 20.0 * 8;
        Vec3 up = new Vec3(0, 1, 0), down = new Vec3(0, -1, 0);
        AABB beside = new AABB(5, 1, 1, 5.6, 2.8, 1.6), inside = new AABB(1, 1, 1, 1.6, 2.8, 1.6);
        if (LiftPlatformEntity.shield(area, up, pad).intersects(beside) || LiftPlatformEntity.shield(area, down, pad).intersects(beside))
            throw new GameTestAssertException("Fallschutz neben der Kabine");
        if (!LiftPlatformEntity.shield(area, up, pad).intersects(inside.move(0, -pad + 1, 0)))
            throw new GameTestAssertException("Kein Fallschutz fuer nachhaengende Mitfahrer bei der Fahrt nach oben");
        if (LiftPlatformEntity.shield(area, down, pad).intersects(inside.move(0, -3, 0)))
            throw new GameTestAssertException("Fallschutz unter der Kabine bei der Fahrt nach unten");
        if (!LiftPlatformEntity.shield(area, down, pad).intersects(inside.move(0, pad, 0)))
            throw new GameTestAssertException("Kein Fallschutz fuer nachhaengende Mitfahrer bei der Fahrt nach unten");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 100)
    public static void riderStaysOnFastLiftUp(GameTestHelper h) {
        rideFast(h, Direction.EAST, HIGH, false);
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 100)
    public static void riderStaysOnFastLiftDown(GameTestHelper h) {
        rideFast(h, Direction.EAST, HIGH, true);
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 100)
    public static void riderStaysOnFastLiftDiagonal(GameTestHelper h) {
        rideFast(h, Direction.SOUTH, new BlockPos(7, 7, 4), true);
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 120)
    public static void wallBesideCabinStays(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        BlockPos ground = CAR.south(), wall = CAR.south().above();
        h.setBlock(ground, Blocks.STONE);
        h.setBlock(wall, Blocks.STONE);
        Component msg = drive.go(1);
        if (!h.getLevel().getBlockState(h.absolutePos(CAR)).isAir()) throw new GameTestAssertException("Plattform faehrt nicht los: " + (msg == null ? "" : msg.getString()));
        h.succeedWhen(() -> {
            arrived(h, HIGH.above());
            h.assertBlockPresent(Blocks.STONE, ground);
            h.assertBlockPresent(Blocks.STONE, wall);
            h.assertBlockNotPresent(Blocks.STONE, HIGH.above().south().above());
        });
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 200)
    public static void cabinPassesOwnPortCrossways(GameTestHelper h) {
        BlockPos far = new BlockPos(4, 4, 10);
        LiftDriveBlockEntity drive = build(h, true, Direction.SOUTH, far);
        BlockPos mid = new BlockPos(4, 4, 7);
        h.setBlock(mid, LiftRegistry.STOP.get().defaultBlockState().setValue(LiftStopBlock.FACING, Direction.SOUTH));
        ((LiftStopBlockEntity) h.getBlockEntity(mid)).attach(drive.id());
        drive.go(2);
        h.succeedWhen(() -> {
            arrived(h, far.above());
            h.assertBlockPresent(LiftRegistry.STOP.get(), mid);
        });
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 200)
    public static void wholeCabinRidesDiagonalThenLevel(GameTestHelper h) {
        BlockPos mid = new BlockPos(7, 7, 4), end = new BlockPos(10, 7, 4);
        LiftDriveBlockEntity drive = build(h, true, Direction.SOUTH, mid);
        h.setBlock(end, LiftRegistry.STOP.get().defaultBlockState().setValue(LiftStopBlock.FACING, Direction.SOUTH));
        ((LiftStopBlockEntity) h.getBlockEntity(end)).attach(drive.id());
        BlockPos[] extra = { LOW.offset(1, 1, 1), LOW.offset(1, 1, 2) };
        for (BlockPos p : extra) h.setBlock(p, LiftRegistry.FLOOR.get());
        h.setBlock(LOW.offset(1, 2, 2), Blocks.STONE_BRICKS);
        h.setBlock(LOW.offset(1, 3, 2), Blocks.STONE_BRICKS);
        h.setBlock(LOW.offset(1, 3, 3), Blocks.STONE_BRICKS);
        if (drive.stops().size() != 3 || !drive.stops().get(2).equals(h.absolutePos(end))) throw new GameTestAssertException("Reihenfolge der Portschienen falsch");
        BlockPos shift = end.subtract(LOW);
        h.startSequence()
                .thenExecute(() -> drive.go(2))
                .thenWaitUntil(() -> arrived(h, LOW.above().offset(shift)))
                .thenExecute(() -> {
                    for (BlockPos p : extra) h.assertBlockPresent(LiftRegistry.FLOOR.get(), p.offset(shift));
                    h.assertBlockPresent(Blocks.STONE_BRICKS, LOW.offset(1, 3, 2).offset(shift));
                    h.assertBlockPresent(Blocks.STONE_BRICKS, LOW.offset(1, 3, 3).offset(shift));
                    for (BlockPos p : extra) h.assertBlockNotPresent(LiftRegistry.FLOOR.get(), p);
                    drive.go(0);
                })
                .thenWaitUntil(() -> arrived(h, LOW.above()))
                .thenExecute(() -> h.assertBlockPresent(Blocks.STONE_BRICKS, LOW.offset(1, 3, 2)))
                .thenSucceed();
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 120)
    public static void onlyFloorOnTopOfPortCounts(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        BlockPos side = LOW.west();
        h.setBlock(side, LiftRegistry.FLOOR.get());
        h.setBlock(side.north(), LiftRegistry.FLOOR.get());
        drive.go(1);
        h.succeedWhen(() -> {
            arrived(h, HIGH.above());
            h.assertBlockPresent(LiftRegistry.FLOOR.get(), side);
            h.assertBlockPresent(LiftRegistry.FLOOR.get(), side.north());
            h.assertBlockNotPresent(LiftRegistry.FLOOR.get(), HIGH.west());
        });
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 20)
    public static void floorBesidePortIsNoCabin(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        h.setBlock(CAR, Blocks.AIR);
        h.setBlock(CAR.east(), Blocks.AIR);
        h.setBlock(CAR.above(), Blocks.AIR);
        h.setBlock(LOW.east(), LiftRegistry.FLOOR.get());
        if (!LiftStructure.collect(h.getLevel(), h.absolutePos(LOW)).noFloor()) throw new GameTestAssertException("Boden neben der Portschiene zaehlt noch als Kabine");
        h.succeed();
    }

    private static void railStays(GameTestHelper h) {
        h.assertBlockPresent(LiftRegistry.DRIVE.get(), POWER);
        h.assertBlockPresent(LiftRegistry.STOP.get(), LOW);
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 80)
    public static void platformCarriesChestUp(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        Component msg = drive.go(1);
        if (!h.getLevel().getBlockState(h.absolutePos(CAR)).isAir()) throw new GameTestAssertException("Plattform faehrt nicht los: " + (msg == null ? "" : msg.getString()));
        h.succeedWhen(() -> {
            arrived(h, HIGH.above());
            h.assertBlockNotPresent(Blocks.CHEST, CAR.above());
            railStays(h);
            if (drive.at() != 1) throw new GameTestAssertException("Halt nach der Fahrt falsch: " + drive.at());
        });
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 200)
    public static void platformComesBackDown(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        drive.go(1);
        h.startSequence()
                .thenWaitUntil(() -> arrived(h, HIGH.above()))
                .thenExecute(() -> drive.next(1))
                .thenWaitUntil(() -> arrived(h, CAR))
                .thenExecute(() -> {
                    railStays(h);
                    if (drive.at() != 0) throw new GameTestAssertException("Nicht unten");
                })
                .thenSucceed();
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 120)
    public static void diagonalRailWorks(GameTestHelper h) {
        BlockPos high = new BlockPos(7, 7, 4);
        LiftDriveBlockEntity drive = build(h, true, Direction.SOUTH, high);
        drive.go(1);
        h.succeedWhen(() -> {
            arrived(h, high.above());
            railStays(h);
        });
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 60)
    public static void fasterSpeedArrivesSooner(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        drive.setSpeed(LiftDriveBlockEntity.MAX_SPEED);
        if (drive.speed() != LiftDriveBlockEntity.MAX_SPEED) throw new GameTestAssertException("Tempo nicht gesetzt");
        drive.go(1);
        h.runAfterDelay(10, () -> {
            arrived(h, HIGH.above());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 40)
    public static void blockedPathKeepsPlatform(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        h.setBlock(CAR.above(3), Blocks.STONE);
        drive.go(1);
        h.assertBlockPresent(Blocks.CHEST, CAR.above());
        if (!drive.problem().equals("blocked")) throw new GameTestAssertException("Kein Blockiert-Zustand: " + drive.problem());
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 80)
    public static void unbreakableTargetDropsChestContents(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        drive.go(1);
        BlockPos chest = HIGH.above().above();
        h.setBlock(chest, Blocks.BEDROCK);
        h.succeedWhen(() -> {
            h.assertBlockPresent(LiftRegistry.FLOOR.get(), HIGH.above());
            h.assertBlockPresent(Blocks.BEDROCK, chest);
            var area = new net.minecraft.world.phys.AABB(h.absolutePos(chest)).inflate(2);
            int diamonds = 0, chests = 0;
            for (net.minecraft.world.entity.item.ItemEntity e : h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area)) {
                if (e.getItem().is(Items.DIAMOND)) diamonds += e.getItem().getCount();
                if (e.getItem().is(Items.CHEST)) chests += e.getItem().getCount();
            }
            if (diamonds != 3 || chests != 1) throw new GameTestAssertException("Kiste vor Grundgestein: " + chests + " Kisten, " + diamonds + " Diamanten");
        });
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 40)
    public static void noPowerKeepsPlatform(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, false);
        drive.go(1);
        h.assertBlockPresent(Blocks.CHEST, CAR.above());
        if (!drive.problem().equals("power")) throw new GameTestAssertException("Kein Strom-Zustand: " + drive.problem());
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "lift", timeoutTicks = 80)
    public static void portDataCallsPlatform(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        DataSource src = SingleSources.of(drive);
        if (src == null || src.value("energy") == null || src.value("speed") == null) throw new GameTestAssertException("Werte fehlen");
        DataSource port = SingleSources.of(h.getBlockEntity(HIGH));
        if (port == null || !port.settable().contains("call")) throw new GameTestAssertException("Portschiene ohne Datenanschluss");
        port.set("call", 1);
        h.succeedWhen(() -> {
            arrived(h, HIGH.above());
            if (port.value("call").value() != 1) throw new GameTestAssertException("Port meldet Kabine nicht");
        });
    }

    @GameTest(template = FLOOR, batch = "lift_claim", timeoutTicks = 100)
    public static void foreignClaimStopsCabin(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        UUID mine = UUID.nameUUIDFromBytes("lift_claim_owner".getBytes()), other = UUID.nameUUIDFromBytes("lift_claim_other".getBytes());
        BlockPos claimed = h.absolutePos(HIGH.above());
        Consumer<BlockEvent.EntityPlaceEvent> claim = e -> {
            if (e.getLevel() == h.getLevel() && e.getPos().equals(claimed) && (e.getEntity() == null || !e.getEntity().getUUID().equals(mine))) e.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, claim);
        try {
            drive.setOwner(other);
            drive.go(1);
            h.assertBlockPresent(Blocks.CHEST, CAR.above());
            if (!drive.problem().equals("blocked")) throw new GameTestAssertException("Fremder Claim nicht beachtet: " + drive.problem());
            drive.setOwner(mine);
            drive.go(1);
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
        }
        h.succeedWhen(() -> arrived(h, HIGH.above()));
    }

    @GameTest(template = FLOOR, batch = "lift_kit", timeoutTicks = 120)
    public static void kitMachineInCabinStays(GameTestHelper h) {
        LiftDriveBlockEntity drive = build(h, true);
        MachineKits.Placement pl = MachineKits.placement(MachineKits.def("storage_tank_small"), h.absolutePos(new BlockPos(7, 6, 3)), Direction.SOUTH);
        int maxX = 0;
        for (var c : pl.cells()) {
            BlockPos r = h.relativePos(c.pos());
            maxX = Math.max(maxX, r.getX());
            if (r.getY() == LOW.getY() + 2) h.setBlock(r.below(), LiftRegistry.FLOOR.get());
        }
        for (int x = CAR.getX(); x <= maxX; x++) h.setBlock(new BlockPos(x, LOW.getY() + 1, CAR.getZ()), LiftRegistry.FLOOR.get());
        MachineKits.place(h.getLevel(), pl);
        h.runAfterDelay(30, () -> {
            Component msg = drive.go(1);
            if (msg == null || !(msg.getContents() instanceof TranslatableContents t) || !t.getKey().equals("message.nuclearsq.lift.immovable"))
                throw new GameTestAssertException("Kit-Anlage nicht als unbeweglich erkannt: " + (msg == null ? "" : msg.getString()));
            h.assertBlockPresent(LiftRegistry.FLOOR.get(), CAR);
            if (!MachineKits.isPart(h.getLevel().getBlockState(pl.anchor()))) throw new GameTestAssertException("Kit-Anlage wurde bewegt");
            h.succeed();
        });
    }
}
