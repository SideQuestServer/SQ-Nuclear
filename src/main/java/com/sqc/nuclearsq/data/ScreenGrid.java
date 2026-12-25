package com.sqc.nuclearsq.data;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.transport.WrenchItem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class ScreenGrid {
    public static final BooleanProperty SINGLE = BooleanProperty.create("single");
    public static final IntegerProperty RES = IntegerProperty.create("res", 0, 4);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final int JOIN_LIMIT = 256;

    private ScreenGrid() {}

    public record Layout(BlockPos origin, int w, int h, Direction right) {
        public List<BlockPos> cells() {
            List<BlockPos> out = new ArrayList<>();
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) out.add(origin.relative(right, x).above(y));
            return out;
        }

        public boolean big() {
            return w > 1 || h > 1;
        }
    }

    public static boolean screen(BlockState s) {
        return s.getBlock() instanceof ScreenBlock && s.hasProperty(SINGLE) && s.hasProperty(FACING);
    }

    public static BlockState defaults(BlockState s) {
        return s.hasProperty(RES) ? s.setValue(SINGLE, false).setValue(RES, 0) : s.setValue(SINGLE, false);
    }

    public static boolean sharp(BlockState s) {
        return s.hasProperty(RES) && ((ScreenBlock) s.getBlock()).resolution();
    }

    public static int res(BlockState s) {
        return s.hasProperty(RES) ? s.getValue(RES) : 0;
    }

    public static boolean same(BlockGetter level, BlockPos p, Block b, Direction facing) {
        BlockState s = level.getBlockState(p);
        return s.is(b) && s.getValue(FACING) == facing && !s.getValue(SINGLE);
    }

    @Nullable
    public static Layout rect(BlockGetter level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        if (!screen(st)) return null;
        ScreenBlock sb = (ScreenBlock) st.getBlock();
        return rect(level, pos, sb.screenW(), sb.screenH());
    }

    @Nullable
    public static Layout rect(BlockGetter level, BlockPos pos, int maxW, int maxH) {
        BlockState st = level.getBlockState(pos);
        if (!screen(st)) return null;
        Direction facing = st.getValue(FACING);
        Direction right = facing.getCounterClockWise(), left = right.getOpposite();
        if (st.getValue(SINGLE)) return new Layout(pos, 1, 1, right);
        Block b = st.getBlock();
        BlockPos o = pos;
        for (int i = 0; i < maxW && same(level, o.relative(left), b, facing); i++) o = o.relative(left);
        for (int i = 0; i < maxH && same(level, o.below(), b, facing); i++) o = o.below();
        if (same(level, o.relative(left), b, facing) || same(level, o.below(), b, facing)) return null;
        int w = 1, h = 1;
        while (w <= maxW && same(level, o.relative(right, w), b, facing)) w++;
        while (h <= maxH && same(level, o.above(h), b, facing)) h++;
        if (w > maxW || h > maxH) return null;
        for (int y = -1; y <= h; y++) {
            for (int x = -1; x <= w; x++) {
                boolean inside = x >= 0 && y >= 0 && x < w && y < h;
                if (same(level, o.relative(right, x).above(y), b, facing) != inside) return null;
            }
        }
        Layout l = new Layout(o, w, h, right);
        return l.cells().contains(pos) ? l : null;
    }

    public static Layout find(BlockGetter level, BlockPos pos) {
        Layout l = rect(level, pos);
        return l != null ? l : single(level, pos);
    }

    public static Layout find(BlockGetter level, BlockPos pos, int maxW, int maxH) {
        Layout l = rect(level, pos, maxW, maxH);
        return l != null ? l : single(level, pos);
    }

    private static Layout single(BlockGetter level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        Direction facing = st.hasProperty(FACING) ? st.getValue(FACING) : Direction.NORTH;
        return new Layout(pos, 1, 1, facing.getCounterClockWise());
    }

    private static BlockState key(BlockState s) {
        return defaults(s);
    }

    private static List<BlockPos> joinable(Level level, BlockPos pos) {
        BlockState ref = key(level.getBlockState(pos));
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(pos);
        seen.add(pos);
        while (!queue.isEmpty() && out.size() < JOIN_LIMIT) {
            BlockPos p = queue.poll();
            out.add(p);
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n)) continue;
                BlockState s = level.getBlockState(n);
                if (!screen(s) || key(s) != ref) continue;
                seen.add(n);
                queue.add(n);
            }
        }
        return out;
    }

    public static void toggleJoin(Level level, BlockPos pos, Player player) {
        BlockState st = level.getBlockState(pos);
        ScreenBlock sb = (ScreenBlock) st.getBlock();
        List<BlockPos> cells = sb.screenCells(level, pos);
        boolean split = cells.size() > 1;
        List<BlockPos> targets = split ? cells : joinable(level, pos);
        if (!split && targets.size() <= 1 && !st.getValue(SINGLE)) {
            player.displayClientMessage(Component.translatable("data.nuclearsq.screen.join_none", sb.screenW(), sb.screenH()), true);
            return;
        }
        for (BlockPos p : targets) {
            BlockState s = level.getBlockState(p);
            if (screen(s)) level.setBlock(p, s.setValue(SINGLE, split), Block.UPDATE_ALL);
        }
        if (split) {
            player.displayClientMessage(Component.translatable("data.nuclearsq.screen.split", targets.size()), true);
            return;
        }
        List<BlockPos> now = sb.screenCells(level, pos);
        if (now.size() > 1) player.displayClientMessage(Component.translatable("data.nuclearsq.screen.joined", now.size()), true);
        else player.displayClientMessage(Component.translatable("data.nuclearsq.screen.join_none", sb.screenW(), sb.screenH()), true);
    }

    public static void cycleRes(Level level, BlockPos pos, Player player) {
        BlockState st = level.getBlockState(pos);
        int next = (res(st) + 1) % 5;
        for (BlockPos p : ((ScreenBlock) st.getBlock()).screenCells(level, pos)) {
            BlockState s = level.getBlockState(p);
            if (screen(s)) level.setBlock(p, s.setValue(RES, next), Block.UPDATE_ALL);
        }
        player.displayClientMessage(Component.translatable("data.nuclearsq.screen.res",
                Component.translatable("data.nuclearsq.screen.res." + next)), true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClick(PlayerInteractEvent.RightClickBlock e) {
        Player p = e.getEntity();
        if (e.getHand() != InteractionHand.MAIN_HAND || !(p.getMainHandItem().getItem() instanceof WrenchItem)) return;
        Level level = e.getLevel();
        if (!screen(level.getBlockState(e.getPos()))) return;
        if (p.isShiftKeyDown()) return;
        if (!level.isClientSide && WrenchItem.mayUse(level, e.getPos(), p)) toggleJoin(level, e.getPos(), p);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }
}
