package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.conveyor.Conveyor;
import com.sqc.nuclearsq.conveyor.ConveyorBeltBlock;
import com.sqc.nuclearsq.conveyor.ConveyorBlockEntity;
import com.sqc.nuclearsq.conveyor.ConveyorRegistry;
import com.sqc.nuclearsq.conveyor.ItemLiftBlock;
import com.sqc.nuclearsq.extractor.ExtractorRegistry;
import com.sqc.nuclearsq.extractor.ItemExtractorBlock;
import com.sqc.nuclearsq.extractor.ItemExtractorBlockEntity;
import com.sqc.nuclearsq.kit.BlockPlacePayload;
import com.sqc.nuclearsq.transport.TransportRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ConveyorTests {
    private ConveyorTests() {}

    private static final String FLOOR = "floor", BATCH = "conveyor";

    private static void belt(GameTestHelper h, BlockPos p, Direction d, int n) {
        for (int i = 0; i < n; i++) h.setBlock(p.relative(d, i), ConveyorRegistry.BELT.get().defaultBlockState().setValue(Conveyor.FACING, d));
    }

    private static ChestBlockEntity end(GameTestHelper h, BlockPos p, Direction facing, boolean output) {
        h.setBlock(p.relative(facing.getOpposite()), Blocks.CHEST);
        h.setBlock(p, ExtractorRegistry.EXTRACTOR.get().defaultBlockState().setValue(ItemExtractorBlock.FACING, facing));
        if (output) ((ItemExtractorBlockEntity) h.getBlockEntity(p)).toggleMode();
        return h.getBlockEntity(p.relative(facing.getOpposite()));
    }

    private static int count(ChestBlockEntity c) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) n += c.getItem(i).getCount();
        return n;
    }

    private static void fill(ChestBlockEntity c, int stacks) {
        for (int i = 0; i < stacks; i++) c.setItem(i, new ItemStack(Items.IRON_INGOT, 64));
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }

    private static ConveyorBeltBlock.Shape shape(GameTestHelper h, BlockPos p) {
        return h.getBlockState(p).getValue(ConveyorBeltBlock.SHAPE);
    }

    private static int riding(GameTestHelper h, Iterable<BlockPos> all) {
        int n = 0;
        for (BlockPos p : all) if (h.getLevel().getBlockEntity(h.absolutePos(p)) instanceof ConveyorBlockEntity be) for (ConveyorBlockEntity.Load l : be.loads()) {
            check(l.stack.getCount() == 1, "Stapel auf dem Band: " + l.stack);
            n++;
        }
        return n;
    }

    private static void wrench(GameTestHelper h, BlockPos p, boolean sneak) {
        Player player = h.makeMockPlayer(GameType.CREATIVE);
        player.setShiftKeyDown(sneak);
        ItemStack wrench = new ItemStack(TransportRegistry.WRENCH.get());
        BlockPos abs = h.absolutePos(p);
        check(!sneak || wrench.doesSneakBypassUse(h.getLevel(), abs, player), "Schleichen erreicht den Block nicht");
        h.getLevel().getBlockState(abs).useItemOn(wrench, h.getLevel(), player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs), Direction.NORTH, abs, false));
    }

    private static Iterable<BlockPos> room() {
        return BlockPos.betweenClosed(0, 4, 0, 14, 11, 14);
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 400)
    public static void beltCarriesSingleItems(GameTestHelper h) {
        ChestBlockEntity from = end(h, new BlockPos(1, 4, 2), Direction.EAST, true), to = end(h, new BlockPos(6, 5, 8), Direction.NORTH, false);
        fill(from, 10);
        belt(h, new BlockPos(2, 4, 2), Direction.EAST, 4);
        belt(h, new BlockPos(6, 4, 2), Direction.SOUTH, 4);
        belt(h, new BlockPos(6, 5, 6), Direction.SOUTH, 2);
        check(shape(h, new BlockPos(6, 4, 2)) == ConveyorBeltBlock.Shape.RIGHT || shape(h, new BlockPos(6, 4, 2)) == ConveyorBeltBlock.Shape.LEFT, "keine Kurve");
        check(shape(h, new BlockPos(6, 4, 5)) == ConveyorBeltBlock.Shape.UP, "keine Schraege hoch");
        int[] at = new int[1];
        h.runAfterDelay(140, () -> at[0] = count(to));
        h.runAfterDelay(240, () -> {
            int n = count(to) - at[0];
            check(at[0] > 0 && n >= 9 && n <= 11, "falsch: " + n + " Items in 5 s, vorher " + at[0]);
        });
        h.runAfterDelay(370, () -> {
            int all = count(from) + count(to) + riding(h, room());
            check(all == 640, "Items verloren oder doppelt: " + all);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 300)
    public static void beltGoesDownAndJams(GameTestHelper h) {
        ChestBlockEntity from = end(h, new BlockPos(1, 5, 2), Direction.EAST, true), to = end(h, new BlockPos(8, 4, 2), Direction.WEST, false);
        fill(from, 4);
        for (int i = 0; i < 27; i++) to.setItem(i, new ItemStack(Items.DIRT, 64));
        belt(h, new BlockPos(2, 5, 2), Direction.EAST, 2);
        belt(h, new BlockPos(4, 4, 2), Direction.EAST, 4);
        check(shape(h, new BlockPos(4, 4, 2)) == ConveyorBeltBlock.Shape.DOWN, "keine Schraege runter");
        h.runAfterDelay(150, () -> {
            int ride = riding(h, room());
            check(ride >= 6 && ride + count(from) == 256, "Stau falsch: " + ride + " auf dem Band, " + count(from) + " in der Kiste");
            to.clearContent();
        });
        h.runAfterDelay(280, () -> {
            check(count(to) + count(from) + riding(h, room()) == 256 && count(to) >= 10, "nach dem Stau: " + count(to));
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 500)
    public static void liftGoesUpAndDown(GameTestHelper h) {
        ChestBlockEntity low = end(h, new BlockPos(1, 4, 2), Direction.EAST, true), high = end(h, new BlockPos(8, 8, 2), Direction.WEST, false);
        low.setItem(0, new ItemStack(Items.IRON_INGOT, 5));
        belt(h, new BlockPos(2, 4, 2), Direction.EAST, 2);
        for (int y = 4; y < 9; y++) h.setBlock(new BlockPos(4, y, 2), ConveyorRegistry.LIFT.get().defaultBlockState().setValue(Conveyor.FACING, Direction.EAST));
        belt(h, new BlockPos(5, 8, 2), Direction.EAST, 3);
        check(h.getBlockState(new BlockPos(4, 4, 2)).getValue(ItemLiftBlock.LOW) && !h.getBlockState(new BlockPos(4, 6, 2)).getValue(ItemLiftBlock.LOW), "Aufzug nicht verbunden");
        h.runAfterDelay(220, () -> {
            check(count(high) == 5, "oben angekommen: " + count(high));
            ((ItemExtractorBlockEntity) h.getBlockEntity(new BlockPos(1, 4, 2))).toggleMode();
            ((ItemExtractorBlockEntity) h.getBlockEntity(new BlockPos(8, 8, 2))).toggleMode();
            belt(h, new BlockPos(3, 4, 2), Direction.WEST, 2);
            belt(h, new BlockPos(7, 8, 2), Direction.WEST, 3);
            wrench(h, new BlockPos(4, 6, 2), true);
            for (int y = 4; y < 9; y++) check(h.getBlockState(new BlockPos(4, y, 2)).getValue(ItemLiftBlock.DOWNWARD), "nicht umgeschaltet: " + y);
        });
        h.runAfterDelay(460, () -> {
            check(count(low) == 5, "unten angekommen: " + count(low));
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 200)
    public static void redstoneStopsAndOpenEndDrops(GameTestHelper h) {
        ChestBlockEntity from = end(h, new BlockPos(1, 4, 2), Direction.EAST, true);
        from.setItem(0, new ItemStack(Items.IRON_INGOT, 2));
        belt(h, new BlockPos(2, 4, 2), Direction.EAST, 4);
        BlockPos stop = new BlockPos(4, 4, 3);
        h.setBlock(stop, Blocks.REDSTONE_BLOCK);
        AABB end = new AABB(h.absolutePos(new BlockPos(6, 4, 2)));
        h.runAfterDelay(70, () -> {
            check(riding(h, room()) == 2 && h.getLevel().getEntitiesOfClass(ItemEntity.class, end).isEmpty(), "Redstone haelt nicht an");
            h.setBlock(stop, Blocks.AIR);
        });
        h.runAfterDelay(130, () -> {
            int n = h.getLevel().getEntitiesOfClass(ItemEntity.class, end.inflate(1)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            check(n == 2 && riding(h, room()) == 0, "am offenen Ende " + n);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 120)
    public static void beltMovesMobsAndPicksUpItems(GameTestHelper h) {
        belt(h, new BlockPos(2, 4, 2), Direction.EAST, 8);
        belt(h, new BlockPos(2, 4, 6), Direction.EAST, 8);
        var pig = h.spawnWithNoFreeWill(EntityType.PIG, new Vec3(2.5, 4.3, 2.5));
        h.spawnItem(Items.DIAMOND, new Vec3(3.5, 4.5, 6.5)).setItem(new ItemStack(Items.DIAMOND, 4));
        double x = pig.getX();
        h.runAfterDelay(10, () -> check(riding(h, room()) == 1, "Item nicht aufs Band genommen"));
        h.runAfterDelay(50, () -> {
            double d = pig.getX() - x;
            check(d > 3.5 && d < 6, "Schwein faehrt " + d + " Bloecke in 2,5 s");
            check(riding(h, room()) == 4, "Stapel nicht einzeln aufgenommen: " + riding(h, room()));
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 100)
    public static void sideBeltsMergeAndBreakingDrops(GameTestHelper h) {
        belt(h, new BlockPos(2, 4, 4), Direction.EAST, 6);
        belt(h, new BlockPos(4, 4, 2), Direction.SOUTH, 2);
        check(shape(h, new BlockPos(4, 4, 4)) == ConveyorBeltBlock.Shape.STRAIGHT, "Einmuendung wird Kurve");
        h.setBlock(new BlockPos(7, 4, 4), Blocks.STONE);
        ConveyorBlockEntity side = h.getBlockEntity(new BlockPos(4, 4, 2)), main = h.getBlockEntity(new BlockPos(2, 4, 4));
        side.put(new ItemStack(Items.IRON_INGOT), Direction.SOUTH, 0);
        main.put(new ItemStack(Items.GOLD_INGOT), Direction.EAST, 0);
        h.runAfterDelay(80, () -> {
            check(riding(h, BlockPos.betweenClosed(4, 4, 4, 6, 4, 4)) == 2, "nicht zusammengelaufen");
            for (int i = 4; i < 7; i++) h.setBlock(new BlockPos(i, 4, 4), Blocks.AIR);
            int n = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(5, 4, 4))).inflate(3)).stream().mapToInt(e -> e.getItem().getCount()).sum();
            check(n == 2, "beim Abbauen gefallen: " + n);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void wrenchTurnsBeltsAndLift(GameTestHelper h) {
        BlockPos straight = new BlockPos(2, 4, 2), curve = new BlockPos(6, 4, 2), slope = new BlockPos(10, 4, 2), lift = new BlockPos(4, 4, 8);
        belt(h, straight, Direction.EAST, 1);
        belt(h, curve.west(), Direction.EAST, 1);
        belt(h, curve, Direction.SOUTH, 1);
        belt(h, slope, Direction.EAST, 1);
        belt(h, slope.east().above(), Direction.EAST, 1);
        for (int y = 0; y < 3; y++) h.setBlock(lift.above(y), ConveyorRegistry.LIFT.get().defaultBlockState().setValue(Conveyor.FACING, Direction.EAST));
        belt(h, lift.above(2).south(), Direction.EAST, 1);
        h.runAfterDelay(3, () -> {
            check(shape(h, curve) == ConveyorBeltBlock.Shape.LEFT || shape(h, curve) == ConveyorBeltBlock.Shape.RIGHT, "keine Kurve");
            check(shape(h, slope) == ConveyorBeltBlock.Shape.UP, "keine Schraege");
            for (BlockPos p : new BlockPos[] {straight, curve, slope, lift.above()}) wrench(h, p, false);
        });
        h.runAfterDelay(6, () -> {
            check(h.getBlockState(straight).getValue(Conveyor.FACING) == Direction.SOUTH, "Gerade nicht gedreht");
            check(h.getBlockState(curve).getValue(Conveyor.FACING) == Direction.WEST && shape(h, curve) == ConveyorBeltBlock.Shape.STRAIGHT, "Kurve nicht gedreht");
            check(h.getBlockState(slope).getValue(Conveyor.FACING) == Direction.SOUTH && shape(h, slope) == ConveyorBeltBlock.Shape.STRAIGHT, "Schraege nicht gedreht");
            for (int y = 0; y < 3; y++) {
                var s = h.getBlockState(lift.above(y));
                check(s.getValue(Conveyor.FACING) == Direction.SOUTH && !s.getValue(ItemLiftBlock.DOWNWARD) && s.getValue(ItemLiftBlock.LOW) == (y == 0) && s.getValue(ItemLiftBlock.HIGH) == (y == 2), "Aufzug nicht gedreht: " + s);
            }
            check(shape(h, lift.above(2).south()) != ConveyorBeltBlock.Shape.STRAIGHT, "Band am Aufzug nicht angeschlossen");
            for (int i = 0; i < 3; i++) for (BlockPos p : new BlockPos[] {straight, curve, slope, lift}) wrench(h, p, false);
        });
        h.runAfterDelay(9, () -> {
            check(h.getBlockState(straight).getValue(Conveyor.FACING) == Direction.EAST && h.getBlockState(lift).getValue(Conveyor.FACING) == Direction.EAST, "volle Drehung falsch");
            check(shape(h, curve) != ConveyorBeltBlock.Shape.STRAIGHT && shape(h, slope) == ConveyorBeltBlock.Shape.UP, "Kurve oder Schraege kommt nicht zurueck");
            check(shape(h, lift.above(2).south()) == ConveyorBeltBlock.Shape.STRAIGHT, "Band am Aufzug noch angeschlossen");
            h.succeed();
        });
    }

    private static void tier(GameTestHelper h, ConveyorBeltBlock belt, ItemLiftBlock lift, int speed) {
        ChestBlockEntity from = end(h, new BlockPos(1, 4, 2), Direction.EAST, true), to = end(h, new BlockPos(9, 8, 5), Direction.NORTH, false);
        fill(from, 10);
        for (int x = 2; x < 6; x++) h.setBlock(new BlockPos(x, 4, 2), belt.defaultBlockState().setValue(Conveyor.FACING, Direction.EAST));
        for (int x = 6; x < 8; x++) h.setBlock(new BlockPos(x, 5, 2), belt.defaultBlockState().setValue(Conveyor.FACING, Direction.EAST));
        for (int y = 5; y < 9; y++) h.setBlock(new BlockPos(8, y, 2), lift.defaultBlockState().setValue(Conveyor.FACING, Direction.EAST));
        for (int z = 2; z < 5; z++) h.setBlock(new BlockPos(9, 8, z), belt.defaultBlockState().setValue(Conveyor.FACING, Direction.SOUTH));
        int[] at = new int[1];
        h.runAfterDelay(200, () -> {
            check(shape(h, new BlockPos(5, 4, 2)) == ConveyorBeltBlock.Shape.UP && shape(h, new BlockPos(9, 8, 2)) != ConveyorBeltBlock.Shape.STRAIGHT, "Schraege oder Kurve fehlt");
            at[0] = count(to);
        });
        h.runAfterDelay(300, () -> {
            int n = count(to) - at[0], want = 10 * speed;
            check(at[0] > 0 && Math.abs(n - want) <= 1, n + " Items in 5 s statt " + want + ", vorher " + at[0]);
            int all = count(from) + count(to) + riding(h, room());
            check(all == 640, "Items verloren oder doppelt: " + all);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH + "_fast", timeoutTicks = 320)
    public static void fastBeltCarriesFourPerSecond(GameTestHelper h) {
        tier(h, ConveyorRegistry.FAST_BELT.get(), ConveyorRegistry.FAST_LIFT.get(), 2);
    }

    @GameTest(template = FLOOR, batch = BATCH + "_fast", timeoutTicks = 320)
    public static void expressBeltCarriesEightPerSecond(GameTestHelper h) {
        tier(h, ConveyorRegistry.EXPRESS_BELT.get(), ConveyorRegistry.EXPRESS_LIFT.get(), 4);
    }

    @GameTest(template = FLOOR, batch = BATCH + "_fast", timeoutTicks = 420)
    public static void mixedTiersKeepAllItems(GameTestHelper h) {
        ChestBlockEntity from = end(h, new BlockPos(1, 4, 2), Direction.EAST, true), to = end(h, new BlockPos(11, 4, 2), Direction.WEST, false);
        fill(from, 1);
        ConveyorBeltBlock[] all = {ConveyorRegistry.EXPRESS_BELT.get(), ConveyorRegistry.BELT.get(), ConveyorRegistry.FAST_BELT.get()};
        for (int x = 2; x < 11; x++) h.setBlock(new BlockPos(x, 4, 2), all[(x - 2) / 3].defaultBlockState().setValue(Conveyor.FACING, Direction.EAST));
        int[] at = new int[1];
        h.runAfterDelay(200, () -> at[0] = count(to));
        h.runAfterDelay(300, () -> {
            int n = count(to) - at[0];
            check(n >= 9 && n <= 11, n + " Items in 5 s auf gemischten Baendern");
        });
        h.runAfterDelay(400, () -> {
            int sum = count(from) + count(to) + riding(h, room());
            check(sum == 64, "Items verloren oder doppelt: " + sum);
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH + "_wheel", timeoutTicks = 40)
    public static void wheelPlacesTurnedBlocks(GameTestHelper h) {
        FakePlayer p = FakePlayerFactory.getMinecraft(h.getLevel());
        BlockPos at = new BlockPos(7, 4, 7);
        Vec3 near = Vec3.atBottomCenterOf(h.absolutePos(at)).add(0, 0, -6);
        p.setPos(near.x, near.y, near.z);
        p.getAbilities().instabuild = false;
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ConveyorRegistry.BELT_ITEM.get(), 5));
        for (int i = 0; i < 4; i++) {
            Direction d = Direction.from2DDataValue(i);
            BlockPos to = at.offset(i * 2 - 4, 0, 0);
            check(BlockPlacePayload.place(p, h.absolutePos(to), d), "nicht gesetzt: " + d);
            check(h.getBlockState(to).getValue(Conveyor.FACING) == d, "falsch gedreht: " + h.getBlockState(to));
        }
        check(p.getMainHandItem().getCount() == 1, "nicht verbraucht: " + p.getMainHandItem());
        check(!BlockPlacePayload.place(p, h.absolutePos(at), Direction.EAST), "in belegten Block gesetzt");
        p.setPos(near.x, near.y, near.z - NuclearConfig.kitRange());
        check(!BlockPlacePayload.place(p, h.absolutePos(at.above(3)), Direction.EAST), "ausser Reichweite gesetzt");
        p.setPos(near.x, near.y, near.z);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE, 5));
        check(!BlockPlacePayload.place(p, h.absolutePos(at.above(3)), Direction.EAST), "fremden Block gesetzt");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ConveyorRegistry.LIFT_ITEM.get(), 3));
        BlockPos lift = at.above(3);
        for (int y = 0; y < 2; y++) check(BlockPlacePayload.place(p, h.absolutePos(lift.above(y)), Direction.WEST), "Aufzug nicht gesetzt");
        check(!h.getBlockState(lift).getValue(ItemLiftBlock.HIGH) && h.getBlockState(lift.above()).getValue(ItemLiftBlock.HIGH), "Aufzug nicht verbunden");
        check(BlockPlacePayload.place(p, h.absolutePos(lift.above(2)), Direction.NORTH) && h.getBlockState(lift.above(2)).getValue(Conveyor.FACING) == Direction.NORTH, "Drehung im Rad ignoriert");
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.succeed();
    }
}
