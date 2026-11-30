package com.sqc.nuclearsq.machine.big;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.machine.MachineEnergy;
import com.sqc.nuclearsq.quarry.QuarryFrameBlock;
import com.sqc.nuclearsq.quarry.QuarryRegistry;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

public class QuarryCore {
    public static final int NONE = 0, FRAME = 1, MINE = 2, DONE = 3;
    public static final int FRAME_HEIGHT = 4, SKIP_PER_TICK = 256;
    public static final com.sqc.nuclearsq.quarry.QuarryModule[] CHIPS = com.sqc.nuclearsq.quarry.QuarryModule.values();
    private final net.minecraft.world.SimpleContainer chips;
    private ItemStack tool = ItemStack.EMPTY;

    private final BigMachineBlockEntity be;
    private final MachineEnergy energy;
    private final ItemStackHandler out;
    private final List<ItemStack> pending = new ArrayList<>();
    @Nullable private BlockPos min, max;
    private int phase, step, layerY, index, wait, mined;
    private String state = "no_area";
    private boolean dirty;
    @Nullable private List<BlockPos> frameCache;
    private double hx, hy, hz, px, py, pz;
    private boolean placed, registered;
    private long ownChunk = Long.MIN_VALUE, workChunk = Long.MIN_VALUE;

    public QuarryCore(BigMachineBlockEntity be, MachineEnergy energy, ItemStackHandler out) {
        this.be = be;
        this.energy = energy;
        this.out = out;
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
        if (phase == MINE && sl.getGameTime() % 20 == 0 && frameBroken(sl)) {
            phase = FRAME;
            step = 0;
        }
        if (wait > 0) {
            wait--;
            return 1;
        }
        return phase == FRAME ? buildFrame(sl) : mine(sl);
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
            sl.setBlock(p, QuarryRegistry.FRAME.get().connected(sl, p), Block.UPDATE_ALL);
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
        for (int n = 0; n < SKIP_PER_TICK; n++) {
            if (index >= layer) {
                index = 0;
                layerY--;
                dirty = true;
                if (layerY < sl.getMinBuildHeight()) {
                    phase = DONE;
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
            if (!breakBlock(sl, p, st)) {
                index++;
                continue;
            }
            energy.drain(fe);
            index++;
            mined++;
            wait = Math.max(0, be.machine().extra("ticks_per_block") - be.machine().extra("chip_speed_ticks") * chip(com.sqc.nuclearsq.quarry.QuarryModule.SPEED) - 1);
            dirty = true;
            setState("running");
            return 1;
        }
        dirty = true;
        setState("running");
        return 1;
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
        if (phase != MINE) return new BlockPos(min.getX() + 1 + wx / 2, top() - 1, min.getZ() + 1 + wz / 2);
        return cell(Math.min(index, wx * wz - 1), wx, wz);
    }

    private boolean minable(ServerLevel sl, BlockPos p, BlockState st) {
        if (st.isAir()) return false;
        if (st.getBlock() instanceof LiquidBlock) {
            sl.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            return false;
        }
        if (st.getDestroySpeed(sl, p) < 0) return false;
        if (st.getBlock() instanceof QuarryFrameBlock || st.is(QuarryRegistry.MARKER.get())) return false;
        return !com.sqc.nuclearsq.kit.MachineKits.isPart(st);
    }

    private boolean breakBlock(ServerLevel sl, BlockPos p, BlockState st) {
        if (st.getDestroySpeed(sl, p) < 0 || com.sqc.nuclearsq.kit.MachineKits.isPart(st)) return false;
        FakePlayer fp = be.owner() == null ? FakePlayerFactory.getMinecraft(sl) : FakePlayerFactory.get(sl, new GameProfile(be.owner(), "[NSQ Quarry]"));
        BlockEvent.BreakEvent ev = new BlockEvent.BreakEvent(sl, p, st, fp);
        NeoForge.EVENT_BUS.post(ev);
        if (ev.isCanceled()) return false;
        BlockEntity tile = sl.getBlockEntity(p);
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(st, sl, p, tile, fp, tool(sl)));
        if (sl.random.nextInt(100) < be.machine().extra("chip_output_chance_pct") * chip(com.sqc.nuclearsq.quarry.QuarryModule.OUTPUT)) {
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
        for (int[] c : corners) list.add(new BlockPos(c[0], y, c[1]));
        for (int[] c : corners) {
            for (int yy = y + 1; yy <= t; yy++) {
                BlockPos p = new BlockPos(c[0], yy, c[1]);
                list.add(p);
            }
        }
        for (int yy : new int[] {t, y}) {
            for (int x = min.getX() + 1; x < max.getX(); x++) {
                list.add(new BlockPos(x, yy, min.getZ()));
                list.add(new BlockPos(x, yy, max.getZ()));
            }
            for (int z = min.getZ() + 1; z < max.getZ(); z++) {
                list.add(new BlockPos(min.getX(), yy, z));
                list.add(new BlockPos(max.getX(), yy, z));
            }
        }
        frameCache = list;
        return list;
    }

    private boolean frameBroken(ServerLevel sl) {
        for (BlockPos p : frame()) if (sl.isLoaded(p) && !(sl.getBlockState(p).getBlock() instanceof QuarryFrameBlock)) return true;
        return false;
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
        return l;
    }

    public void clientTick() {
        BlockPos t = target();
        if (!placed) {
            hx = px = t.getX();
            hy = py = t.getY();
            hz = pz = t.getZ();
            placed = true;
            return;
        }
        px = hx;
        py = hy;
        pz = hz;
        hx += (t.getX() - hx) * 0.15;
        hy += (t.getY() - hy) * 0.15;
        hz += (t.getZ() - hz) * 0.15;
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
        tag.putInt("mined", mined);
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
        mined = tag.getInt("mined");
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
        tag.putString("state", state);
        return tag;
    }

    public void readSync(CompoundTag tag) {
        readArea(tag);
        phase = tag.getInt("phase");
        layerY = tag.getInt("layer");
        index = tag.getInt("index");
        state = tag.getString("state");
    }
}
