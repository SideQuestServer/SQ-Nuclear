package com.sqc.nuclearsq.gametest;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.transport.ConduitBlock;
import com.sqc.nuclearsq.transport.ConduitBlockEntity;
import com.sqc.nuclearsq.transport.ConduitSide;
import com.sqc.nuclearsq.transport.PipeFilterBlock;
import com.sqc.nuclearsq.transport.PipeFilterBlockEntity;
import com.sqc.nuclearsq.transport.PipeFilterItem;
import com.sqc.nuclearsq.transport.PipeFilterMenu;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class PipeFilterTests {
    private PipeFilterTests() {}

    private static final String FLOOR = "floor";

    private static ChestBlockEntity chest(GameTestHelper h, BlockPos abs, ItemStack... content) {
        h.getLevel().setBlockAndUpdate(abs, Blocks.CHEST.defaultBlockState());
        if (!(h.getLevel().getBlockEntity(abs) instanceof ChestBlockEntity c)) throw new GameTestAssertException("Truhe ohne BlockEntity");
        for (int i = 0; i < content.length; i++) c.setItem(i, content[i]);
        return c;
    }

    private static int count(ChestBlockEntity c, Item item) {
        int n = 0;
        for (int i = 0; i < c.getContainerSize(); i++) if (c.getItem(i).is(item)) n += c.getItem(i).getCount();
        return n;
    }

    private static ConduitBlockEntity pipe(GameTestHelper h, BlockPos abs) {
        h.getLevel().setBlockAndUpdate(abs, TransportRegistry.ITEM_PIPES.get(TransportTier.BASIC).get().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(abs) instanceof ConduitBlockEntity be)) throw new GameTestAssertException("Item-Rohr ohne BlockEntity");
        return be;
    }

    private static ItemStack filter(Item... items) {
        ItemStack f = new ItemStack(TransportRegistry.PIPE_FILTER.get());
        PipeFilterItem.store(f, java.util.Arrays.stream(items).map(ItemStack::new).toList());
        return f;
    }

    private static void pull(GameTestHelper h, BlockPos abs, Direction dir) {
        ConduitBlockEntity be = (ConduitBlockEntity) h.getLevel().getBlockEntity(abs);
        if (be.cycle(dir, true) != ConduitBlockEntity.PULL) throw new GameTestAssertException("Seite " + dir + " saugt nicht");
        ((ConduitBlock) h.getLevel().getBlockState(abs).getBlock()).refresh(h.getLevel(), abs);
    }

    private static PipeFilterBlockEntity filterBlock(GameTestHelper h, BlockPos abs, Direction.Axis axis, Item... items) {
        h.getLevel().setBlockAndUpdate(abs, TransportRegistry.PIPE_FILTER_BLOCK.get().defaultBlockState().setValue(PipeFilterBlock.AXIS, axis));
        if (!(h.getLevel().getBlockEntity(abs) instanceof PipeFilterBlockEntity be)) throw new GameTestAssertException("Filterblock ohne BlockEntity");
        be.setFilter(filter(items));
        for (Direction d : Direction.values()) {
            if (h.getLevel().getBlockState(abs.relative(d)).getBlock() instanceof ConduitBlock c) c.refresh(h.getLevel(), abs.relative(d));
        }
        return be;
    }

    @GameTest(template = FLOOR, batch = "pipe_filter_sort", timeoutTicks = 400)
    public static void filterBlockSortsMatchingItemsIntoSideChest(GameTestHelper h) {
        BlockPos src = h.absolutePos(new BlockPos(1, 4, 3));
        ChestBlockEntity from = chest(h, src, new ItemStack(Items.COBBLESTONE, 32), new ItemStack(Items.IRON_INGOT, 16), new ItemStack(Items.DIRT, 8));
        for (int i = 1; i <= 3; i++) pipe(h, src.east(i));
        filterBlock(h, src.east(2).south(), Direction.Axis.Z, Items.COBBLESTONE, Items.DIRT);
        ChestBlockEntity side = chest(h, src.east(2).south(2));
        ChestBlockEntity rest = chest(h, src.east(4));
        pull(h, src.east(), Direction.WEST);
        if (ConduitBlock.sideAt(h.getLevel(), src.east(2), Direction.SOUTH) != ConduitSide.ON) throw new GameTestAssertException("Rohr nicht mit Filterblock verbunden");
        h.runAfterDelay(320, () -> {
            if (count(from, Items.COBBLESTONE) + count(from, Items.IRON_INGOT) + count(from, Items.DIRT) != 0) throw new GameTestAssertException("Quell-Truhe nicht leer");
            if (count(side, Items.COBBLESTONE) != 32 || count(side, Items.DIRT) != 8) throw new GameTestAssertException("Filter-Truhe hat " + count(side, Items.COBBLESTONE) + " Bruchstein, " + count(side, Items.DIRT) + " Erde");
            if (count(side, Items.IRON_INGOT) != 0) throw new GameTestAssertException("Eisen durch den Filter gegangen");
            if (count(rest, Items.IRON_INGOT) != 16 || count(rest, Items.COBBLESTONE) != 0) throw new GameTestAssertException("Rest-Truhe hat " + count(rest, Items.IRON_INGOT) + " Eisen, " + count(rest, Items.COBBLESTONE) + " Bruchstein");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "pipe_filter_pull", timeoutTicks = 300)
    public static void pipePullingThroughFilterBlockOnlyGetsEnteredItems(GameTestHelper h) {
        BlockPos src = h.absolutePos(new BlockPos(1, 4, 3));
        ChestBlockEntity from = chest(h, src, new ItemStack(Items.COBBLESTONE, 32), new ItemStack(Items.IRON_INGOT, 16));
        filterBlock(h, src.east(), Direction.Axis.X, Items.IRON_INGOT);
        for (int i = 2; i <= 3; i++) pipe(h, src.east(i));
        ChestBlockEntity to = chest(h, src.east(4));
        pull(h, src.east(2), Direction.WEST);
        h.runAfterDelay(200, () -> {
            if (count(to, Items.IRON_INGOT) != 16) throw new GameTestAssertException("nur " + count(to, Items.IRON_INGOT) + " Eisen angekommen");
            if (count(to, Items.COBBLESTONE) != 0 || count(from, Items.COBBLESTONE) != 32) throw new GameTestAssertException("Bruchstein trotz Filter angesaugt");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "pipe_filter_item", timeoutTicks = 40)
    public static void filterWindowStoresItemsAndBlockKeepsThem(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TransportRegistry.PIPE_FILTER.get()));
        player.getInventory().setItem(1, new ItemStack(Items.COBBLESTONE, 5));
        PipeFilterMenu menu = new PipeFilterMenu(1, player.getInventory(), InteractionHand.MAIN_HAND);
        menu.quickMoveStack(player, PipeFilterItem.SLOTS + 27 + 1);
        List<ItemStack> now = PipeFilterItem.list(player.getMainHandItem());
        if (!now.get(0).is(Items.COBBLESTONE)) throw new GameTestAssertException("Bruchstein nicht im Filter gespeichert");
        if (player.getInventory().getItem(1).getCount() != 5) throw new GameTestAssertException("Item aus dem Inventar verbraucht");
        menu.quickMoveStack(player, PipeFilterItem.SLOTS + 27 + 1);
        if (PipeFilterItem.list(player.getMainHandItem()).get(1).is(Items.COBBLESTONE)) throw new GameTestAssertException("Bruchstein doppelt eingetragen");
        BlockPos p = h.absolutePos(new BlockPos(3, 4, 3));
        PipeFilterBlockEntity be = filterBlock(h, p, Direction.Axis.Z);
        be.setFilter(player.getMainHandItem());
        player.getInventory().setItem(2, new ItemStack(Items.DIRT));
        PipeFilterMenu blockMenu = new PipeFilterMenu(2, player.getInventory(), p);
        blockMenu.quickMoveStack(player, PipeFilterItem.SLOTS + 27 + 2);
        if (!PipeFilterItem.list(be.filter()).get(1).is(Items.DIRT)) throw new GameTestAssertException("Fenster am Block speichert nicht");
        h.getLevel().destroyBlock(p, false);
        h.runAfterDelay(2, () -> {
            var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(2), e -> e.getItem().is(TransportRegistry.PIPE_FILTER.get()));
            if (drops.isEmpty()) throw new GameTestAssertException("Filterblock beim Abbau verloren");
            List<ItemStack> kept = PipeFilterItem.list(drops.get(0).getItem());
            if (!kept.get(0).is(Items.COBBLESTONE) || !kept.get(1).is(Items.DIRT)) throw new GameTestAssertException("Filterblock verlor seine Eintraege");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "pipe_filter_old", timeoutTicks = 60)
    public static void oldCartridgeInPipeGoesIntoChest(GameTestHelper h) {
        BlockPos p = h.absolutePos(new BlockPos(3, 4, 3));
        ConduitBlockEntity be = pipe(h, p);
        be.setFilter(Direction.NORTH, filter(Items.COBBLESTONE));
        h.runAfterDelay(5, () -> {
            if (be.filterMask() != 0) throw new GameTestAssertException("Kassette steckt noch im Rohr");
            ChestBlockEntity box = null;
            for (Direction d : Direction.values()) {
                if (h.getLevel().getBlockEntity(p.relative(d)) instanceof ChestBlockEntity c) box = c;
            }
            if (box == null) throw new GameTestAssertException("keine Kiste neben dem Rohr");
            if (!box.getItem(0).is(TransportRegistry.PIPE_FILTER.get()) || !PipeFilterItem.list(box.getItem(0)).get(0).is(Items.COBBLESTONE)) throw new GameTestAssertException("Kassette nicht mit Eintraegen in der Kiste");
            h.succeed();
        });
    }
}
