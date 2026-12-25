package com.sqc.nuclearsq.conveyor;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.extractor.ItemExtractorBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.items.IItemHandler;

public class ConveyorBlockEntity extends BlockEntity {
    public static final ModelProperty<Integer> LOOK = new ModelProperty<>();
    public static final int BATCH = 1, START = -5, OVERHANG = 5;
    public static final int FRONT_OPEN = 1, BACK_OPEN = 2, FRONT_LONG = 4, BACK_LONG = 8, LEFT_IN = 16, RIGHT_IN = 32, HOLD_SHIFT = 6, REACH_SHIFT = 9;
    public static final int LEGS = 1, STACKED = 2, WALL_LEFT = 3, WALL_RIGHT = 4, CEILING = 5;
    private static final int GAP = 9, SPACING = 10, SYNC = 100, LOOK_PERIOD = 10, REACH = 5, FREE = 1000;
    private static final AtomicInteger IDS = new AtomicInteger();

    public static final class Load {
        public final int id;
        public final ItemStack stack;
        public Direction move;
        public int p, last;
        long moved;

        Load(int id, ItemStack stack, Direction move, int p) {
            this.id = id;
            this.stack = stack;
            this.move = move;
            this.p = this.last = p;
        }
    }

    private final List<Load> loads = new ArrayList<>(2);
    private int look;
    private boolean whole, shown;
    private long ticked = -1;

    public ConveyorBlockEntity(BlockPos pos, BlockState state) {
        super(ConveyorRegistry.BE.get(), pos, state);
    }

    public List<Load> loads() {
        return loads;
    }

    private Conveyor block() {
        return (Conveyor) getBlockState().getBlock();
    }

    @Nullable
    private static ConveyorBlockEntity at(net.minecraft.world.level.Level level, BlockPos pos, Direction move, boolean fromAbove) {
        if (!level.isLoaded(pos)) return null;
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof Conveyor c && c.accepts(s, move, fromAbove) && level.getBlockEntity(pos) instanceof ConveyorBlockEntity be ? be : null;
    }

    @Nullable
    private ConveyorBlockEntity next(BlockState state) {
        Direction out = block().out(state);
        BlockPos to = worldPosition.relative(out);
        boolean belt = state.hasProperty(ConveyorBeltBlock.SHAPE);
        if (belt && state.getValue(ConveyorBeltBlock.SHAPE) == ConveyorBeltBlock.Shape.UP) return at(level, to.above(), out, false);
        ConveyorBlockEntity be = at(level, to, out, false);
        return be != null || !belt ? be : at(level, to.below(), out, true);
    }

    @Nullable
    private ItemExtractorBlockEntity sink(BlockState state) {
        Direction out = block().out(state);
        return out.getAxis().isHorizontal() && level.getBlockEntity(worldPosition.relative(out)) instanceof ItemExtractorBlockEntity ex
                && ex.facing() == out.getOpposite() ? ex : null;
    }

    private int room(int depth) {
        if (!loads.isEmpty()) return loads.get(loads.size() - 1).p;
        BlockState state = getBlockState();
        int len = block().length(state);
        if (len >= SPACING || depth == 0) return FREE;
        ConveyorBlockEntity n = next(state);
        return n == null ? FREE : len + n.room(depth - 1);
    }

    private boolean take(Load l, int p) {
        if (level.isClientSide) for (Load o : loads) if (o.id == l.id) return true;
        if (room(2) - p < GAP) return false;
        l.last += p - l.p;
        l.p = p;
        loads.add(l);
        level.blockEntityChanged(worldPosition);
        return true;
    }

    private int slot(int p) {
        int i = 0;
        while (i < loads.size() && loads.get(i).p > p) i++;
        return i;
    }

    public boolean fits(Direction move, int p) {
        BlockState state = getBlockState();
        if (p <= 0 && !block().accepts(state, move, false)) return false;
        int i = slot(p);
        ConveyorBlockEntity n = i == 0 ? next(state) : null;
        int ahead = i > 0 ? loads.get(i - 1).p : n == null ? FREE : block().length(state) + n.room(1);
        return ahead - p >= SPACING && (i == loads.size() || p - loads.get(i).p >= SPACING);
    }

    public int start() {
        int last = loads.isEmpty() ? FREE : loads.get(loads.size() - 1).p;
        return Math.max(START, Math.min(last - SPACING, START + speed() - 1));
    }

    public int speed() {
        return block().speed();
    }

    public void put(ItemStack stack, Direction move, int p) {
        loads.add(slot(p), new Load(IDS.incrementAndGet(), stack, move, p));
        sync();
    }

    private void sync() {
        level.blockEntityChanged(worldPosition);
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    void tick(BlockState state) {
        long now = level.getGameTime();
        if (ticked == now) return;
        if (speed() == 1 || loads.isEmpty()) {
            run(state, now);
            return;
        }
        List<ConveyorBlockEntity> chain = new ArrayList<>();
        for (ConveyorBlockEntity be = this; be != null && be.ticked != now && (!be.loads.isEmpty() || be.block().length(be.getBlockState()) < SPACING); be = be.next(be.getBlockState())) {
            be.ticked = now;
            chain.add(be);
        }
        for (int i = chain.size() - 1; i >= 0; i--) chain.get(i).run(chain.get(i).getBlockState(), now);
    }

    private void run(BlockState state, long now) {
        ticked = now;
        long turn = now + worldPosition.hashCode();
        if (level.isClientSide && Math.floorMod(turn, LOOK_PERIOD) == 0) updateLook(state);
        if (!level.isClientSide && now % SYNC == 0 && (shown || !loads.isEmpty())) {
            whole = true;
            shown = !loads.isEmpty();
            sync();
        }
        if (loads.isEmpty()) return;
        for (Load l : loads) if (l.moved != now) l.last = l.p;
        if (state.getValue(Conveyor.POWERED)) return;
        int len = block().length(state), speed = speed();
        ConveyorBlockEntity n = next(state);
        ItemExtractorBlockEntity sink = n == null ? sink(state) : null;
        boolean open = n == null && sink == null && open(state);
        int limit = n != null ? len + Math.min(speed - 1, n.room(2) - GAP) : sink != null ? len + OVERHANG : open ? len : len - 3;
        for (int i = 0; i < loads.size(); i++) {
            Load l = loads.get(i);
            if (l.p < limit && l.moved != now) {
                l.moved = now;
                l.p = Math.min(limit, l.p + speed);
            }
            if (i == 0 && l.p >= len && leave(l, state, len, n, sink, open)) {
                loads.remove(i--);
                continue;
            }
            limit = l.p - GAP;
        }
    }

    private boolean leave(Load l, BlockState state, int len, @Nullable ConveyorBlockEntity n, @Nullable ItemExtractorBlockEntity sink, boolean open) {
        Direction out = block().out(state);
        if (n != null) {
            boolean joins = ConveyorBeltBlock.joins(level, n.worldPosition, n.getBlockState());
            if (joins && level.isClientSide) return false;
            Direction old = l.move;
            l.move = out;
            if (n.take(l, l.p - len)) {
                level.blockEntityChanged(worldPosition);
                if (joins) {
                    sync();
                    n.sync();
                }
                return true;
            }
            l.move = old;
            return false;
        }
        if (level.isClientSide) return false;
        if (sink != null) {
            if (l.p < len + OVERHANG) return false;
            IItemHandler h = sink.handler(sink.facing());
            int before = l.stack.getCount();
            ItemStack left = h.insertItem(0, l.stack.copy(), false);
            if (left.getCount() == before) return false;
            l.stack.setCount(left.getCount());
            sync();
            return l.stack.isEmpty();
        }
        if (!open) return false;
        Vec3 at = block().path(state, l.move, len * Conveyor.PIXELS_PER_TICK + 4, 0, 4).scale(1 / 16.0).add(Vec3.atLowerCornerOf(worldPosition));
        ItemEntity e = new ItemEntity(level, at.x, at.y, at.z, l.stack, out.getStepX() * 0.1, 0, out.getStepZ() * 0.1);
        e.setDefaultPickUpDelay();
        level.addFreshEntity(e);
        sync();
        return true;
    }

    private boolean open(BlockState state) {
        Direction out = block().out(state);
        BlockPos to = worldPosition.relative(out);
        return out.getAxis().isHorizontal() && level.isLoaded(to) && level.getBlockState(to).getCollisionShape(level, to).isEmpty();
    }

    void reverse() {
        BlockState s = getBlockState();
        for (Load l : loads) {
            l.p = l.last = Math.max(0, block().length(s) - l.p);
            l.move = block().out(s);
        }
        java.util.Collections.reverse(loads);
        sync();
    }

    void dropAll() {
        if (level == null || level.isClientSide) return;
        for (Load l : loads) Block.popResource(level, worldPosition, l.stack);
        loads.clear();
    }

    private void updateLook(BlockState state) {
        if (!(state.getBlock() instanceof ConveyorBeltBlock)) return;
        Direction f = state.getValue(Conveyor.FACING), in = ConveyorBeltBlock.entry(state);
        ConveyorBeltBlock.Shape shape = state.getValue(ConveyorBeltBlock.SHAPE);
        BlockPos back = worldPosition.relative(in.getOpposite());
        int m = 0;
        if (next(state) == null) m |= sink(state) != null ? FRONT_LONG : FRONT_OPEN;
        if (Conveyor.extractor(level.getBlockState(back), in)) m |= BACK_LONG;
        else if (shape != ConveyorBeltBlock.Shape.DOWN && !ConveyorBeltBlock.comesIn(level, worldPosition, in)) m |= BACK_OPEN;
        if (shape == ConveyorBeltBlock.Shape.STRAIGHT) {
            if (ConveyorBeltBlock.comesIn(level, worldPosition, f.getClockWise())) m |= LEFT_IN;
            if (ConveyorBeltBlock.comesIn(level, worldPosition, f.getCounterClockWise())) m |= RIGHT_IN;
            if (Math.floorMod(f.getAxis() == Direction.Axis.X ? worldPosition.getX() : worldPosition.getZ(), 4) == 0) m |= hold(f);
        }
        if (m == look) return;
        look = m;
        requestModelDataUpdate();
        level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_IMMEDIATE);
    }

    private int hold(Direction f) {
        for (int i = 1; i <= REACH; i++) {
            BlockPos p = worldPosition.below(i);
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof ConveyorBeltBlock) {
                return s.getValue(ConveyorBeltBlock.SHAPE) == ConveyorBeltBlock.Shape.STRAIGHT && s.getValue(Conveyor.FACING).getAxis() == f.getAxis() ? hold(STACKED, i) : 0;
            }
            if (s.isFaceSturdy(level, p, Direction.UP)) return i == 1 ? 0 : hold(LEGS, i);
            if (!s.getCollisionShape(level, p).isEmpty()) break;
        }
        for (Direction d : new Direction[] {f.getCounterClockWise(), f.getClockWise()}) {
            BlockPos p = worldPosition.relative(d);
            if (level.getBlockState(p).isFaceSturdy(level, p, d.getOpposite())) return hold(d == f.getClockWise() ? WALL_RIGHT : WALL_LEFT, 0);
        }
        for (int i = 1; i <= REACH; i++) {
            BlockPos p = worldPosition.above(i);
            BlockState s = level.getBlockState(p);
            if (s.isFaceSturdy(level, p, Direction.DOWN)) return hold(CEILING, i);
            if (!s.getCollisionShape(level, p).isEmpty()) break;
        }
        return 0;
    }

    private static int hold(int kind, int reach) {
        return kind << HOLD_SHIFT | reach << REACH_SHIFT;
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(LOOK, look);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        ListTag list = new ListTag();
        for (Load l : loads) {
            CompoundTag t = new CompoundTag();
            t.put("item", l.stack.save(reg));
            t.putByte("move", (byte) l.move.get3DDataValue());
            t.putByte("p", (byte) l.p);
            t.putInt("id", l.id);
            list.add(t);
        }
        tag.put("loads", list);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        boolean client = level != null && level.isClientSide;
        List<Load> old = List.copyOf(loads);
        ConveyorBlockEntity n = client ? next(getBlockState()) : null;
        int len = block().length(getBlockState()), speed = speed();
        loads.clear();
        ListTag list = tag.getList("loads", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            ItemStack st = ItemStack.parseOptional(reg, t.getCompound("item"));
            if (st.isEmpty()) continue;
            Load l = new Load(client ? t.getInt("id") : IDS.incrementAndGet(), st, Direction.from3DDataValue(t.getByte("move")), t.getByte("p"));
            if (n != null && !tag.getBoolean("whole") && n.has(l.id)) continue;
            for (Load o : old) if (o.id == l.id) l.last = Math.abs(o.p - l.p) < 3 * speed ? o.p : l.p;
            loads.add(l);
        }
        if (tag.getBoolean("whole")) return;
        for (Load o : old) {
            if (has(o.id)) continue;
            if (n != null && o.p >= len - 2 * speed) {
                if (n.has(o.id)) continue;
                o.move = block().out(getBlockState());
                o.p = o.last = 0;
                n.loads.add(o);
            } else if (client && o.p >= 0 && o.p <= 2 * speed) loads.add(o);
        }
    }

    private boolean has(int id) {
        for (Load l : loads) if (l.id == id) return true;
        return false;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, reg);
        if (whole) tag.putBoolean("whole", true);
        whole = false;
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
