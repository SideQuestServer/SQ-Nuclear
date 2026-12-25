package com.sqc.nuclearsq.machine.big;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.machine.MachineEnergy;
import com.sqc.nuclearsq.quarry.QuarryFrameBlock;
import com.sqc.nuclearsq.quarry.QuarryRegistry;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

public class QuarryCore {
    public static final int NONE = 0, FRAME = 1, MINE = 2, DONE = 3, FILL = 4;
    public static final int FRAME_HEIGHT = 4, SKIP_PER_TICK = 256, STOCK = 9;
    private static final double HEAD_SPEED = 0.15, BIT_DEPTH = 1 / 3.0;
    public static final com.sqc.nuclearsq.quarry.QuarryModule[] CHIPS = com.sqc.nuclearsq.quarry.QuarryModule.values();
    private final net.minecraft.world.SimpleContainer chips;
    private ItemStack tool = ItemStack.EMPTY;

    private final BigMachineBlockEntity be;
    private final MachineEnergy energy;
    private final ItemStackHandler out;
    private final ItemStackHandler stock;
    private final List<ItemStack> pending = new ArrayList<>();
    @Nullable private BlockPos min, max;
    private int phase, step, layerY, index, wait, mined;
    private String state = "no_area";
    private boolean dirty;
    @Nullable private List<BlockPos> frameCache;
    @Nullable private int[][] filled;
    private int fillLo, fillHi = Integer.MIN_VALUE;
    private double hx, hy, hz, px, py, pz;
    private boolean placed, park, registered, repaired;
    @Nullable private BlockPos work, from, seen;
    private int travel = 1;
    private double speed = HEAD_SPEED;
    private long ownChunk = Long.MIN_VALUE, workChunk = Long.MIN_VALUE;

    public QuarryCore(BigMachineBlockEntity be, MachineEnergy energy, ItemStackHandler out) {
        this.be = be;
        this.energy = energy;
        this.out = out;
        this.stock = new ItemStackHandler(STOCK) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(Items.COBBLESTONE) || stack.is(Items.DIRT);
            }

            @Override
            protected void onContentsChanged(int slot) {
                be.setChanged();
            }
        };
        this.chips = new net.minecraft.world.SimpleContainer(CHIPS.length) {
            @Override
            public void setChanged() {
                super.setChanged();
                be.setChanged();
            }
        };
    }

    public static boolean handles(BigMachine m) {
        return m == BigMachine.QUARRY;
    }

    public String state() {
        return state;
    }

    public int phase() {
        return phase;
    }

    public int mined() {
        return mined;
    }

    public int layerY() {
        return layerY;
    }

    @Nullable public BlockPos min() {
        return min;
    }

    @Nullable public BlockPos max() {
        return max;
    }

    public int top() {
        return min == null ? 0 : min.getY() + FRAME_HEIGHT;
    }

    public boolean takeDirty() {
        boolean d = dirty;
        dirty = false;
        return d;
    }

    public int tick(Level level, boolean formed, boolean enabled) {
        if (!(level instanceof ServerLevel sl) || !formed) return 0;
        if (min == null) {
            if (sl.getGameTime() % 40 == 0) findArea(sl);
            if (min == null) {
                setState("no_area");
                return 0;
            }
        }
        if (!registered) {
            com.sqc.nuclearsq.quarry.QuarryAreas.get(sl).put(be.getBlockPos(), min, max, top());
            registered = true;
        }
        if (!enabled) return 0;
        if (phase == DONE) {
            releaseChunks(sl);
            setState("done");
            return 0;
        }
        ownChunk = com.sqc.nuclearsq.quarry.QuarryChunks.force(sl, be.getBlockPos(), be.getBlockPos(), ownChunk, Long.MIN_VALUE);
        List<BlockPos> fr = frame();
        BlockPos work = phase == FRAME && !fr.isEmpty() ? fr.get(Math.min(step, fr.size() - 1)) : target();
        workChunk = com.sqc.nuclearsq.quarry.QuarryChunks.force(sl, be.getBlockPos(), work, workChunk, ownChunk);
        if (!flush()) {
            setState("output_full");
            return 0;
        }
        int idle = be.machine().energy.use();
        if (idle > 0) {
            int fe = cost(idle);
            if (!afford(fe)) return 0;
            energy.drain(fe);
        }
        if (phase == MINE && sl.getGameTime() % 20 == 0 && frameBroken(sl)) {
            phase = FRAME;
            step = 0;
        }
        if (phase != FRAME && !repaired) repairFrame(sl);
        if (wait > 0) {
            wait--;
            return 1;
        }
        return phase == FRAME ? buildFrame(sl) : phase == FILL ? fill(sl) : mine(sl);
    }

    private void setState(String s) {
        if (!s.equals(state)) {
            state = s;
            dirty = true;
        }
    }

    private boolean flush() {
        while (!pending.isEmpty()) {
            ItemStack left = ItemHandlerHelper.insertItemStacked(out, pending.get(0), false);
            if (!left.isEmpty()) {
                pending.set(0, left);
                return false;
            }
            pending.remove(0);
        }
        return true;
    }

    private boolean afford(int fe) {
        if (energy.getEnergyStored() >= fe) return true;
        setState("no_power");
        return false;
    }

    private int buildFrame(ServerLevel sl) {
        List<BlockPos> frame = frame();
        while (step < frame.size()) {
            BlockPos p = frame.get(step);
            BlockState st = sl.getBlockState(p);
            if (st.getBlock() instanceof QuarryFrameBlock) {
                step++;
                continue;
            }
            int fe = cost(be.machine().extra("frame_fe"));
            if (!afford(fe)) return 0;
            if (!st.isAir() && !st.canBeReplaced() && !breakBlock(sl, p, st)) {
                setState("frame_blocked");
                wait = 20;
                return 0;
            }
            energy.drain(fe);
            sl.setBlock(p, frameState(sl, p), Block.UPDATE_ALL);
            step++;
            wait = be.machine().extra("frame_ticks");
            setState("running");
            return 1;
        }
        phase = MINE;
        dirty = true;
        return 1;
    }

    private int mine(ServerLevel sl) {
        int wx = max.getX() - min.getX() - 1, wz = max.getZ() - min.getZ() - 1, layer = wx * wz;
        if (work != null) {
            BlockPos p = work;
            BlockState st = sl.getBlockState(p);
            if (minable(sl, p, st)) {
                int fe = cost(be.machine().extra("fe_per_block") + Math.round(st.getDestroySpeed(sl, p) * be.machine().extra("fe_per_hardness")));
                if (!afford(fe)) return 0;
                boolean ground = !st.is(net.minecraft.tags.BlockTags.LOGS) && !st.is(net.minecraft.tags.BlockTags.LEAVES) && st.isCollisionShapeFullBlock(sl, p);
                int type = st.is(net.minecraft.tags.BlockTags.DIRT) ? 1 : 0;
                if (breakBlock(sl, p, st)) {
                    energy.drain(fe);
                    mined++;
                    if (ground) record(p, type, wx, wz);
                }
            }
            work = null;
            index++;
            dirty = true;
        }
        for (int n = 0; n < SKIP_PER_TICK; n++) {
            if (index >= layer) {
                index = 0;
                layerY--;
                dirty = true;
                if (layerY < sl.getMinBuildHeight()) {
                    phase = DONE;
                    work = null;
                    be.setChanged();
                    setState("done");
                    return 0;
                }
            }
            BlockPos p = cell(index, wx, wz);
            BlockState st = sl.getBlockState(p);
            if (!minable(sl, p, st)) {
                index++;
                continue;
            }
            int fe = cost(be.machine().extra("fe_per_block") + Math.round(st.getDestroySpeed(sl, p) * be.machine().extra("fe_per_hardness")));
            if (!afford(fe)) return 0;
            aim(p);
            dirty = true;
            setState("running");
            return 1;
        }
        dirty = true;
        setState("running");
        return 1;
    }

    private void record(BlockPos p, int type, int wx, int wz) {
        if (filled == null || filled.length != wx * wz) {
            filled = new int[wx * wz][];
            for (int i = 0; i < filled.length; i++) filled[i] = new int[0];
        }
        int c = (p.getZ() - min.getZ() - 1) * wx + p.getX() - min.getX() - 1, y = p.getY();
        int[] r = filled[c];
        if (r.length > 0) {
            int v = r[r.length - 1];
            if ((v & 1) == type && runStart(v) == y + 1 && runLength(v) < 4095) {
                r[r.length - 1] = pack(y, runLength(v) + 1, type);
                return;
            }
        }
        r = java.util.Arrays.copyOf(r, r.length + 1);
        r[r.length - 1] = pack(y, 1, type);
        filled[c] = r;
    }

    private static int pack(int start, int length, int type) {
        return (start + 2048) << 13 | length << 1 | type;
    }

    private static int runStart(int v) {
        return (v >>> 13) - 2048;
    }

    private static int runLength(int v) {
        return v >> 1 & 0xFFF;
    }

    private int fill(ServerLevel sl) {
        int wx = max.getX() - min.getX() - 1, wz = max.getZ() - min.getZ() - 1, layer = wx * wz;
        if (filled == null || filled.length != layer) return finish(sl);
        if (fillHi == Integer.MIN_VALUE && !bounds()) return finish(sl);
        if (layerY < fillLo) {
            layerY = fillLo;
            index = 0;
        }
        if (work != null) {
            BlockPos p = work;
            int type = typeAt(p, wx);
            if (type >= 0 && open(sl, p)) {
                if (!take(type == 1 ? Items.DIRT : Items.COBBLESTONE)) {
                    setState("no_material");
                    return 0;
                }
                sl.setBlock(p, (type == 1 ? Blocks.DIRT : Blocks.COBBLESTONE).defaultBlockState(), Block.UPDATE_ALL);
            }
            work = null;
            index++;
            dirty = true;
        }
        for (int n = 0; n < SKIP_PER_TICK; n++) {
            if (index >= layer) {
                index = 0;
                layerY++;
                dirty = true;
                if (layerY > fillHi) return finish(sl);
            }
            BlockPos p = cell(index, wx, wz);
            int type = typeAt(p, wx);
            if (type < 0 || !open(sl, p)) {
                index++;
                continue;
            }
            if (!has(type == 1 ? Items.DIRT : Items.COBBLESTONE)) {
                setState("no_material");
                return 0;
            }
            aim(p);
            travel = Math.max(1, travel / 2);
            wait = Math.max(travel, wait / 2);
            dirty = true;
            setState("running");
            return 1;
        }
        dirty = true;
        setState("running");
        return 1;
    }

    private int finish(ServerLevel sl) {
        phase = DONE;
        filled = null;
        work = null;
        layerY = sl.getMinBuildHeight();
        dirty = true;
        be.setChanged();
        setState("done");
        return 0;
    }

    private boolean bounds() {
        int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE;
        for (int[] r : filled) {
            for (int v : r) {
                lo = Math.min(lo, runStart(v));
                hi = Math.max(hi, runStart(v) + runLength(v) - 1);
            }
        }
        fillLo = lo;
        fillHi = hi;
        return hi != Integer.MIN_VALUE;
    }

    private int typeAt(BlockPos p, int wx) {
        int[] r = filled[(p.getZ() - min.getZ() - 1) * wx + p.getX() - min.getX() - 1];
        for (int v : r) if (p.getY() >= runStart(v) && p.getY() < runStart(v) + runLength(v)) return v & 1;
        return -1;
    }

    private static boolean open(ServerLevel sl, BlockPos p) {
        return sl.getBlockState(p).canBeReplaced() && sl.getBlockEntity(p) == null;
    }

    private boolean has(net.minecraft.world.item.Item item) {
        for (int i = 0; i < stock.getSlots(); i++) if (stock.getStackInSlot(i).is(item)) return true;
        return false;
    }

    public boolean canFill() {
        return phase == DONE && filled != null && be.machine().extra("fill_per_tick") > 0;
    }

    public boolean startFill() {
        if (!canFill()) return false;
        phase = FILL;
        index = 0;
        fillHi = Integer.MIN_VALUE;
        layerY = Integer.MIN_VALUE;
        work = null;
        dirty = true;
        be.setChanged();
        return true;
    }

    public boolean stopFill() {
        if (phase != FILL) return false;
        phase = DONE;
        work = null;
        setState("done");
        dirty = true;
        be.setChanged();
        return true;
    }

    private void aim(BlockPos p) {
        int base = Math.max(0, be.machine().extra("ticks_per_block") - be.machine().extra("chip_speed_ticks") * chip(com.sqc.nuclearsq.quarry.QuarryModule.SPEED) - 1);
        double[] at = from == null ? parkPos() : new double[] {from.getX(), from.getY() + 1 - BIT_DEPTH, from.getZ()};
        double path = path(at, p), head = HEAD_SPEED * Math.max(1, be.machine().extra("ticks_per_block") - 1) / Math.max(1, base);
        if (path <= 2) {
            travel = Math.max(1, base * 2 / 3);
            wait = base;
        } else {
            travel = (int) Math.ceil(path / head);
            wait = Math.max(base, travel + base / 3);
        }
        work = p;
        from = p;
    }

    private boolean take(net.minecraft.world.item.Item item) {
        for (int i = 0; i < stock.getSlots(); i++) {
            if (stock.getStackInSlot(i).is(item)) {
                stock.extractItem(i, 1, false);
                return true;
            }
        }
        return false;
    }

    private BlockPos cell(int i, int wx, int wz) {
        int k = (top() - 1 - layerY) % 2 == 0 ? i : wx * wz - 1 - i;
        int row = k / wx, col = k % wx;
        int x = row % 2 == 0 ? col : wx - 1 - col;
        return new BlockPos(min.getX() + 1 + x, layerY, min.getZ() + 1 + row);
    }

    public BlockPos target() {
        if (min == null) return be.getBlockPos();
        int wx = max.getX() - min.getX() - 1, wz = max.getZ() - min.getZ() - 1;
        if (phase != MINE && phase != FILL) return new BlockPos(min.getX() + 1 + wx / 2, top() - 1, min.getZ() + 1 + wz / 2);
        return cell(Math.min(index, wx * wz - 1), wx, wz);
    }

    private boolean minable(ServerLevel sl, BlockPos p, BlockState st) {
        if (st.isAir()) return false;
        if (st.getBlock() instanceof LiquidBlock || sl.getBlockEntity(p) != null) return false;
        if (st.getDestroySpeed(sl, p) < 0) return false;
        if (st.getBlock() instanceof QuarryFrameBlock || st.is(QuarryRegistry.MARKER.get())) return false;
        return !com.sqc.nuclearsq.kit.MachineKits.isPart(st);
    }

    private boolean breakBlock(ServerLevel sl, BlockPos p, BlockState st) {
        if (st.getDestroySpeed(sl, p) < 0 || com.sqc.nuclearsq.kit.MachineKits.isPart(st) || sl.getBlockEntity(p) != null) return false;
        FakePlayer fp = be.owner() == null ? FakePlayerFactory.getMinecraft(sl) : FakePlayerFactory.get(sl, new GameProfile(be.owner(), "[NSQ Quarry]"));
        BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(sl, p, st, fp);
        NeoForge.EVENT_BUS.post(ev);
        if (ev.isCanceled()) return false;
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(st, sl, p, null, fp, tool(sl)));
        if (st.is(net.neoforged.neoforge.common.Tags.Blocks.ORES) && sl.random.nextInt(100) < Math.min(100, be.machine().extra("chip_output_chance_pct") * chip(com.sqc.nuclearsq.quarry.QuarryModule.OUTPUT))) {
            for (ItemStack d : List.copyOf(drops)) drops.add(d.copy());
        }
        sl.levelEvent(2001, p, Block.getId(st));
        if (!sl.removeBlock(p, false)) return false;
        for (ItemStack d : drops) {
            if (d.isEmpty()) continue;
            ItemStack left = ItemHandlerHelper.insertItemStacked(out, d, false);
            if (!left.isEmpty()) pending.add(left);
        }
        return true;
    }

    private void findArea(ServerLevel sl) {
        int rot = be.formedRot();
        if (rot < 0) return;
        BlockPos ctrl = be.getBlockPos(), back = be.machine().structure.world(ctrl, rot, 1, 0, be.machine().d - 1);
        BlockPos front = be.machine().structure.world(ctrl, rot, 1, 0, be.machine().d);
        int fx = front.getX() - back.getX(), fz = front.getZ() - back.getZ();
        com.sqc.nuclearsq.quarry.QuarryMarkers markers = com.sqc.nuclearsq.quarry.QuarryMarkers.get(sl);
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : markers.all()) {
            if (Math.abs(p.getY() - front.getY()) > 1) continue;
            if ((p.getX() - front.getX()) * fx + (p.getZ() - front.getZ()) * fz < 0) continue;
            found.add(p);
        }
        found.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(front)));
        for (BlockPos start : found) {
            for (BlockPos ax : markers.onLine(start, true)) {
                for (BlockPos az : markers.onLine(start, false)) {
                    if (!markers.has(new BlockPos(ax.getX(), start.getY(), az.getZ()))) continue;
                    BlockPos lo = new BlockPos(Math.min(ax.getX(), start.getX()), start.getY(), Math.min(az.getZ(), start.getZ()));
                    BlockPos hi = new BlockPos(Math.max(ax.getX(), start.getX()), start.getY(), Math.max(az.getZ(), start.getZ()));
                    if (contains(lo, hi)) continue;
                    lock(lo, hi);
                    return;
                }
            }
        }
    }

    private boolean contains(BlockPos lo, BlockPos hi) {
        for (BlockPos c : be.cellPositions()) {
            if (c.getX() >= lo.getX() && c.getX() <= hi.getX() && c.getZ() >= lo.getZ() && c.getZ() <= hi.getZ()) return true;
        }
        return false;
    }

    private void lock(BlockPos lo, BlockPos hi) {
        min = lo;
        max = hi;
        phase = FRAME;
        step = 0;
        frameCache = null;
        registered = false;
        layerY = top() - 1;
        index = 0;
        work = null;
        from = null;
        filled = null;
        mined = 0;
        dirty = true;
        be.setChanged();
    }

    public List<BlockPos> frame() {
        if (frameCache != null) return frameCache;
        List<BlockPos> list = new ArrayList<>();
        if (min == null) return list;
        int y = min.getY(), t = top();
        int[][] corners = {{min.getX(), min.getZ()}, {max.getX(), min.getZ()}, {min.getX(), max.getZ()}, {max.getX(), max.getZ()}};
        ring(list, y);
        for (int yy = y + 1; yy < t; yy++) for (int[] c : corners) list.add(new BlockPos(c[0], yy, c[1]));
        ring(list, t);
        frameCache = list;
        return list;
    }

    private Direction inward(BlockPos p) {
        boolean ex = p.getX() == min.getX() || p.getX() == max.getX(), ez = p.getZ() == min.getZ() || p.getZ() == max.getZ();
        if (ex && ez) {
            if (p.getZ() == min.getZ()) return p.getX() == min.getX() ? Direction.SOUTH : Direction.WEST;
            return p.getX() == max.getX() ? Direction.NORTH : Direction.EAST;
        }
        if (p.getZ() == min.getZ()) return Direction.SOUTH;
        if (p.getZ() == max.getZ()) return Direction.NORTH;
        return p.getX() == min.getX() ? Direction.EAST : Direction.WEST;
    }

    private void ring(List<BlockPos> list, int y) {
        for (int x = min.getX(); x <= max.getX(); x++) list.add(new BlockPos(x, y, min.getZ()));
        for (int z = min.getZ() + 1; z <= max.getZ(); z++) list.add(new BlockPos(max.getX(), y, z));
        for (int x = max.getX() - 1; x >= min.getX(); x--) list.add(new BlockPos(x, y, max.getZ()));
        for (int z = max.getZ() - 1; z > min.getZ(); z--) list.add(new BlockPos(min.getX(), y, z));
    }

    private boolean frameBroken(ServerLevel sl) {
        for (BlockPos p : frame()) if (sl.isLoaded(p) && !(sl.getBlockState(p).getBlock() instanceof QuarryFrameBlock)) return true;
        return false;
    }

    private BlockState frameState(ServerLevel sl, BlockPos p) {
        return QuarryRegistry.FRAME.get().connected(sl, p).setValue(QuarryFrameBlock.INNER, inward(p)).setValue(QuarryFrameBlock.TOP, p.getY() == top());
    }

    private void repairFrame(ServerLevel sl) {
        for (BlockPos p : frame()) {
            if (!sl.isLoaded(p)) return;
            BlockState st = sl.getBlockState(p);
            if (!(st.getBlock() instanceof QuarryFrameBlock)) continue;
            BlockState want = frameState(sl, p);
            if (st != want) sl.setBlock(p, want, Block.UPDATE_CLIENTS);
        }
        repaired = true;
    }

    private void releaseChunks(ServerLevel sl) {
        if (workChunk != ownChunk) com.sqc.nuclearsq.quarry.QuarryChunks.release(sl, be.getBlockPos(), workChunk);
        com.sqc.nuclearsq.quarry.QuarryChunks.release(sl, be.getBlockPos(), ownChunk);
        ownChunk = workChunk = Long.MIN_VALUE;
    }

    public void removeFrame(Level level) {
        if (level instanceof ServerLevel sl) releaseChunks(sl);
        if (level instanceof ServerLevel sl) com.sqc.nuclearsq.quarry.QuarryAreas.get(sl).remove(be.getBlockPos());
        for (BlockPos p : frame()) {
            if (level.getBlockState(p).getBlock() instanceof QuarryFrameBlock) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    public int chip(com.sqc.nuclearsq.quarry.QuarryModule u) {
        return chips.getItem(u.ordinal()).getCount();
    }

    private int cost(int base) {
        BigMachine m = be.machine();
        long pct = 100L + m.extra("chip_speed_energy_pct") * chip(com.sqc.nuclearsq.quarry.QuarryModule.SPEED) + m.extra("chip_output_energy_pct") * chip(com.sqc.nuclearsq.quarry.QuarryModule.OUTPUT);
        pct = pct * Math.max(0, 100 - m.extra("chip_energy_save_pct") * chip(com.sqc.nuclearsq.quarry.QuarryModule.ENERGY)) / 100;
        return (int) Math.max(1, base * pct / 100);
    }

    private ItemStack tool(ServerLevel sl) {
        int fortune = (chip(com.sqc.nuclearsq.quarry.QuarryModule.FORTUNE) * 3 + 7) / 8;
        if (tool.isEmpty() || tool.getEnchantments().size() != (fortune > 0 ? 1 : 0)
                || fortune > 0 && tool.getEnchantments().entrySet().iterator().next().getIntValue() != fortune) {
            tool = new ItemStack(Items.DIAMOND_PICKAXE);
            if (fortune > 0) tool.enchant(sl.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FORTUNE), fortune);
        }
        return tool;
    }

    public net.minecraft.world.SimpleContainer chips() {
        return chips;
    }

    public List<ItemStack> takeChips() {
        List<ItemStack> l = new ArrayList<>();
        for (int i = 0; i < CHIPS.length; i++) {
            if (!chips.getItem(i).isEmpty()) l.add(chips.getItem(i).copy());
            chips.setItem(i, ItemStack.EMPTY);
        }
        return l;
    }

    public List<ItemStack> takePending() {
        List<ItemStack> l = new ArrayList<>(pending);
        pending.clear();
        for (int i = 0; i < stock.getSlots(); i++) {
            if (!stock.getStackInSlot(i).isEmpty()) l.add(stock.getStackInSlot(i).copy());
            stock.setStackInSlot(i, ItemStack.EMPTY);
        }
        return l;
    }

    public ItemStackHandler stock() {
        return stock;
    }

    public void clientTick() {
        if (min == null || phase != MINE && phase != FILL) {
            placed = false;
            park = true;
            return;
        }
        if (!placed) {
            double[] s = park || work == null ? parkPos() : goal();
            hx = px = s[0];
            hy = py = s[1];
            hz = pz = s[2];
            placed = true;
            park = false;
            return;
        }
        px = hx;
        py = hy;
        pz = hz;
        if (work == null) return;
        if (!work.equals(seen)) {
            seen = work;
            speed = Math.max(0.02, path(new double[] {hx, hy, hz}, work) / Math.max(1, travel));
        }
        double[] g = goal();
        double dx = g[0] - hx, dz = g[2] - hz, flat = Math.sqrt(dx * dx + dz * dz);
        double ty = flat > 0.5 ? work.getY() + 1 : g[1];
        if (flat > 0.5 && hy < ty - 1e-3) {
            hy = Math.min(ty, hy + speed);
            return;
        }
        if (flat > 1e-6) {
            double k = Math.min(1, speed / flat);
            hx += dx * k;
            hz += dz * k;
        }
        hy += Math.max(-speed, Math.min(speed, ty - hy));
    }

    private static double path(double[] at, BlockPos p) {
        double gy = p.getY() + 1 - BIT_DEPTH, dx = p.getX() - at[0], dz = p.getZ() - at[2], flat = Math.sqrt(dx * dx + dz * dz);
        if (flat <= 0.5) return flat + Math.abs(gy - at[1]);
        double over = p.getY() + 1;
        return Math.abs(over - at[1]) + flat + (over - gy);
    }

    private double[] goal() {
        return new double[] {work.getX(), work.getY() + 1 - BIT_DEPTH, work.getZ()};
    }

    private double[] parkPos() {
        return new double[] {(min.getX() + max.getX()) / 2.0, top() - 2, (min.getZ() + max.getZ()) / 2.0};
    }

    public double headX(float pt) {
        return px + (hx - px) * pt;
    }

    public double headY(float pt) {
        return py + (hy - py) * pt;
    }

    public double headZ(float pt) {
        return pz + (hz - pz) * pt;
    }

    private void putArea(CompoundTag tag) {
        if (min == null) return;
        tag.putIntArray("min", new int[] {min.getX(), min.getY(), min.getZ()});
        tag.putIntArray("max", new int[] {max.getX(), max.getY(), max.getZ()});
    }

    private void readArea(CompoundTag tag) {
        int[] a = tag.getIntArray("min"), b = tag.getIntArray("max");
        BlockPos lo = a.length == 3 ? new BlockPos(a[0], a[1], a[2]) : null, hi = b.length == 3 ? new BlockPos(b[0], b[1], b[2]) : null;
        if (lo == null || hi == null || !lo.equals(min) || !hi.equals(max)) frameCache = null;
        min = hi == null ? null : lo;
        max = lo == null ? null : hi;
    }

    public void save(CompoundTag root, HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        putArea(tag);
        tag.putInt("phase", phase);
        tag.putInt("step", step);
        tag.putInt("layer", layerY);
        tag.putInt("index", index);
        if (work != null) tag.putLong("work", work.asLong());
        tag.putInt("mined", mined);
        tag.put("stock", stock.serializeNBT(registries));
        if (filled != null) {
            int[] n = new int[filled.length];
            int total = 0;
            for (int i = 0; i < n.length; i++) total += n[i] = filled[i].length;
            int[] all = new int[total];
            for (int i = 0, k = 0; i < n.length; k += n[i], i++) System.arraycopy(filled[i], 0, all, k, n[i]);
            tag.putIntArray("filledCount", n);
            tag.putIntArray("filled", all);
        }
        int[] counts = new int[CHIPS.length];
        for (int i = 0; i < counts.length; i++) counts[i] = chips.getItem(i).getCount();
        tag.putIntArray("chips", counts);
        tag.putLong("ownChunk", ownChunk);
        tag.putLong("workChunk", workChunk);
        ListTag list = new ListTag();
        for (ItemStack st : pending) if (!st.isEmpty()) list.add(st.save(registries));
        tag.put("pending", list);
        root.put("quarry", tag);
    }

    public void load(CompoundTag root, HolderLookup.Provider registries) {
        CompoundTag tag = root.getCompound("quarry");
        readArea(tag);
        phase = min == null ? NONE : tag.getInt("phase");
        step = tag.getInt("step");
        layerY = tag.getInt("layer");
        index = tag.getInt("index");
        work = tag.contains("work") ? BlockPos.of(tag.getLong("work")) : null;
        mined = tag.getInt("mined");
        fillHi = Integer.MIN_VALUE;
        if (tag.contains("stock")) stock.deserializeNBT(registries, tag.getCompound("stock"));
        filled = null;
        if (tag.contains("filledCount")) {
            int[] n = tag.getIntArray("filledCount"), all = tag.getIntArray("filled");
            filled = new int[n.length][];
            for (int i = 0, k = 0; i < n.length; k += n[i], i++) filled[i] = java.util.Arrays.copyOfRange(all, k, Math.min(all.length, k + n[i]));
        }
        ownChunk = tag.contains("ownChunk") ? tag.getLong("ownChunk") : Long.MIN_VALUE;
        workChunk = tag.contains("workChunk") ? tag.getLong("workChunk") : Long.MIN_VALUE;
        int[] c = tag.getIntArray("chips");
        for (int i = 0; i < CHIPS.length; i++) {
            int n = i < c.length ? Math.max(0, c[i]) : 0;
            chips.setItem(i, n == 0 ? ItemStack.EMPTY : new ItemStack(com.sqc.nuclearsq.quarry.QuarryRegistry.MODULES.get(CHIPS[i]).get(), n));
        }
        pending.clear();
        for (Tag t : tag.getList("pending", Tag.TAG_COMPOUND)) ItemStack.parse(registries, t).ifPresent(pending::add);
    }

    public CompoundTag syncTag() {
        CompoundTag tag = new CompoundTag();
        putArea(tag);
        tag.putInt("phase", phase);
        tag.putInt("layer", layerY);
        tag.putInt("index", index);
        if (work != null) tag.putLong("work", work.asLong());
        tag.putInt("travel", travel);
        tag.putString("state", state);
        return tag;
    }

    public void readSync(CompoundTag tag) {
        readArea(tag);
        phase = tag.getInt("phase");
        layerY = tag.getInt("layer");
        index = tag.getInt("index");
        work = tag.contains("work") ? BlockPos.of(tag.getLong("work")) : null;
        travel = tag.getInt("travel");
        state = tag.getString("state");
    }
}
