package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataSources;
import com.sqc.nuclearsq.well.WellBlock;
import com.sqc.nuclearsq.well.WellRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class WellTests {
    private WellTests() {}

    private static final String FLOOR = "floor";
    private static final BlockPos AT = new BlockPos(3, 5, 3);

    private static void place(GameTestHelper h, Direction facing) {
        BlockState st = WellRegistry.BLOCK.get().defaultBlockState().setValue(WellBlock.FACING, facing);
        BlockPos pos = h.absolutePos(AT);
        h.getLevel().setBlockAndUpdate(pos, st);
        st.getBlock().setPlacedBy(h.getLevel(), pos, st, null, ItemStack.EMPTY);
        if (parts(h) != WellBlock.PARTS) throw new GameTestAssertException(facing + ": " + parts(h) + " Teile");
    }

    private static AABB area(GameTestHelper h) {
        return new AABB(h.absolutePos(AT)).inflate(4);
    }

    private static int parts(GameTestHelper h) {
        return (int) BlockPos.betweenClosedStream(area(h)).filter(p -> h.getLevel().getBlockState(p).is(WellRegistry.BLOCK.get())).count();
    }

    private static int takeDrops(GameTestHelper h) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, area(h))) {
            if (e.getItem().is(WellRegistry.ITEM.get())) n += e.getItem().getCount();
            e.discard();
        }
        return n;
    }

    @GameTest(template = FLOOR, batch = "well", timeoutTicks = 40)
    public static void bucketFillsWithWater(GameTestHelper h) {
        place(h, Direction.NORTH);
        BlockPos pos = h.absolutePos(AT);
        BlockState st = h.getLevel().getBlockState(pos);
        for (int i = 0; i < WellBlock.PARTS; i++) {
            Player p = h.makeMockPlayer(GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            BlockPos at = WellBlock.cell(pos, st, i);
            h.getLevel().getBlockState(at).useItemOn(p.getMainHandItem(), h.getLevel(), p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false));
            if (!p.getMainHandItem().is(Items.WATER_BUCKET)) throw new GameTestAssertException("Teil " + i + " fuellt nicht: " + p.getMainHandItem());
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "well", timeoutTicks = 40)
    public static void wellHasNoPorts(GameTestHelper h) {
        place(h, Direction.NORTH);
        BlockPos pos = h.absolutePos(AT);
        BlockState st = h.getLevel().getBlockState(pos);
        for (int i = 0; i < WellBlock.PARTS; i++) {
            BlockPos at = WellBlock.cell(pos, st, i);
            for (Direction d : Direction.values()) {
                if (h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, at, d) != null) throw new GameTestAssertException("Teil " + i + " hat einen Wasseranschluss");
            }
            if (DataSources.isPort(h.getLevel(), at)) throw new GameTestAssertException("Teil " + i + " hat einen Datenanschluss");
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "well", timeoutTicks = 40)
    public static void wellNeedsRoomForAllParts(GameTestHelper h) {
        BlockPos pos = h.absolutePos(AT);
        Player p = FakePlayerFactory.getMinecraft(h.getLevel());
        p.setYRot(0);
        ItemStack stack = new ItemStack(WellRegistry.ITEM.get(), 2);
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(pos), Direction.UP, pos.below(), false);
        BlockPos roof = pos.above(2).relative(p.getDirection());
        h.getLevel().setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
        h.getLevel().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
        if (WellRegistry.ITEM.get().place(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, stack, hit)).consumesAction() || parts(h) != 0) throw new GameTestAssertException("steht trotz Block im Weg");
        h.getLevel().setBlockAndUpdate(roof, Blocks.AIR.defaultBlockState());
        if (!WellRegistry.ITEM.get().place(new BlockPlaceContext(p, InteractionHand.MAIN_HAND, stack, hit)).consumesAction() || parts(h) != WellBlock.PARTS) throw new GameTestAssertException("laesst sich nicht setzen: " + parts(h));
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "well", timeoutTicks = 40)
    public static void breakingAnyPartDropsOneWell(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.getMinecraft(h.getLevel());
        BlockPos pos = h.absolutePos(AT);
        for (Direction d : Direction.Plane.HORIZONTAL) for (int i = 0; i < WellBlock.PARTS; i++) {
            place(h, d);
            p.setGameMode(GameType.SURVIVAL);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
            BlockPos at = WellBlock.cell(pos, h.getLevel().getBlockState(pos), i);
            p.gameMode.destroyBlock(at);
            int drops = takeDrops(h);
            if (parts(h) != 0 || drops != 1) throw new GameTestAssertException(d + " Teil " + i + ": " + parts(h) + " Teile uebrig, " + drops + " Brunnen");
        }
        place(h, Direction.NORTH);
        p.setGameMode(GameType.CREATIVE);
        p.gameMode.destroyBlock(pos.above(2));
        p.setGameMode(GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        int drops = takeDrops(h);
        if (parts(h) != 0 || drops != 0) throw new GameTestAssertException("Kreativ: " + parts(h) + " Teile, " + drops + " Brunnen");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "well", timeoutTicks = 40)
    public static void losingOnePartRemovesTheWell(GameTestHelper h) {
        BlockPos pos = h.absolutePos(AT);
        for (int i = 0; i < WellBlock.PARTS; i++) {
            place(h, Direction.WEST);
            h.getLevel().destroyBlock(WellBlock.cell(pos, h.getLevel().getBlockState(pos), i), true);
            int drops = takeDrops(h);
            if (parts(h) != 0 || drops != 1) throw new GameTestAssertException("Teil " + i + ": " + parts(h) + " Teile, " + drops + " Brunnen");
        }
        h.succeed();
    }
}
