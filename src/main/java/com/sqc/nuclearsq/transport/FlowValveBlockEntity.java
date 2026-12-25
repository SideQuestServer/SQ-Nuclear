package com.sqc.nuclearsq.transport;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.DeviceMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public class FlowValveBlockEntity extends BlockEntity {
    public static final int MAX_LIMIT = TransportTier.HARDENED.pipeRate;
    public static final int IGNORE = 0, OPENS = 1, CLOSES = 2, ANALOG = 3, MODES = 4;
    public static final int DATA = 10;
    private static final int WINDOW = 20;

    private int limit = MAX_LIMIT, mode = IGNORE, signal;
    private boolean enabled = true;
    private long usedAt = -1;
    private int used;
    private long window;
    private int windowSum, windowLast;
    private final IFluidHandler input = new Input(), output = new Output();

    public FlowValveBlockEntity(BlockPos pos, BlockState state) {
        super(TransportRegistry.FLOW_VALVE_BE.get(), pos, state);
    }

    public int limit() { return limit; }
    public int mode() { return mode; }
    public int signal() { return signal; }
    public boolean enabled() { return enabled; }

    public Direction facing() {
        return getBlockState().getValue(FlowValveBlock.FACING);
    }

    public int allowed() {
        if (!enabled) return 0;
        return switch (mode) {
            case OPENS -> signal > 0 ? limit : 0;
            case CLOSES -> signal > 0 ? 0 : limit;
            case ANALOG -> (int) ((long) limit * signal / 15);
            default -> limit;
        };
    }

    public void setLimit(int v) {
        limit = Math.max(0, Math.min(MAX_LIMIT, v));
        update();
    }

    public void setMode(int v) {
        if (v < 0 || v >= MODES) return;
        mode = v;
        update();
    }

    public void setEnabled(boolean v) {
        enabled = v;
        update();
    }

    public void readSignal() {
        if (level == null || level.isClientSide) return;
        int now = level.getBestNeighborSignal(worldPosition);
        if (now == signal) return;
        signal = now;
        update();
    }

    private void update() {
        setChanged();
        if (level == null || level.isClientSide) return;
        BlockState st = level.getBlockState(worldPosition);
        boolean open = allowed() > 0;
        if (st.getBlock() instanceof FlowValveBlock && st.getValue(FlowValveBlock.OPEN) != open) {
            level.setBlock(worldPosition, st.setValue(FlowValveBlock.OPEN, open), Block.UPDATE_CLIENTS);
        }
    }

    @Nullable
    public IFluidHandler fluidSide(@Nullable Direction side) {
        if (side == null) return null;
        Direction f = facing();
        return side == f ? output : side == f.getOpposite() ? input : null;
    }

    @Nullable
    public static BlockPos through(Level level, BlockPos pos, Direction d) {
        return through(level, pos, d, false);
    }

    @Nullable
    public static BlockPos through(Level level, BlockPos pos, Direction d, boolean downstream) {
        while (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof FlowValveBlockEntity v) {
            if (v.facing().getAxis() != d.getAxis() || downstream && v.facing() != d || v.allowed() <= 0) return null;
            pos = pos.relative(d);
        }
        return level.isLoaded(pos) ? pos : null;
    }

    @Nullable
    private IFluidHandler next(Direction d) {
        BlockPos n = worldPosition.relative(d);
        if (level == null || !level.isLoaded(n)) return null;
        return level.getCapability(Capabilities.FluidHandler.BLOCK, n, d.getOpposite());
    }

    private int left() {
        if (level == null) return 0;
        return Math.max(0, allowed() - (usedAt == level.getGameTime() ? used : 0));
    }

    private void count(int n) {
        long now = level.getGameTime();
        if (usedAt != now) {
            usedAt = now;
            used = 0;
        }
        used += n;
        roll();
        windowSum += n;
    }

    private void roll() {
        long w = level.getGameTime() / WINDOW;
        if (w == window) return;
        windowLast = w == window + 1 ? windowSum : 0;
        windowSum = 0;
        window = w;
    }

    public int flow() {
        if (level == null) return 0;
        roll();
        return (windowLast + WINDOW - 1) / WINDOW;
    }

    public FluidStack fluid() {
        for (Direction d : new Direction[] {facing().getOpposite(), facing()}) {
            IFluidHandler h = next(d);
            if (h == null) continue;
            for (int i = 0; i < h.getTanks(); i++) if (!h.getFluidInTank(i).isEmpty()) return h.getFluidInTank(i);
        }
        return FluidStack.EMPTY;
    }

    private abstract static class Side implements IFluidHandler {
        @Override public int getTanks() { return 1; }
        @Override public int getTankCapacity(int t) { return MAX_LIMIT; }
        @Override public FluidStack getFluidInTank(int t) { return FluidStack.EMPTY; }
        @Override public boolean isFluidValid(int t, FluidStack s) { return true; }
        @Override public int fill(FluidStack s, FluidAction a) { return 0; }
        @Override public FluidStack drain(FluidStack s, FluidAction a) { return FluidStack.EMPTY; }
        @Override public FluidStack drain(int max, FluidAction a) { return FluidStack.EMPTY; }
    }

    private final class Input extends Side {
        @Override
        public int fill(FluidStack s, FluidAction a) {
            int max = Math.min(left(), s.getAmount());
            if (max <= 0) return 0;
            IFluidHandler h = next(facing());
            if (h == null) return 0;
            int n = h.fill(s.copyWithAmount(max), a);
            if (n > 0 && a.execute()) count(n);
            return n;
        }
    }

    private final class Output extends Side {
        @Override
        public FluidStack drain(FluidStack s, FluidAction a) {
            int max = Math.min(left(), s.getAmount());
            if (max <= 0) return FluidStack.EMPTY;
            IFluidHandler h = next(facing().getOpposite());
            return h == null ? FluidStack.EMPTY : counted(h.drain(s.copyWithAmount(max), a), a);
        }

        @Override
        public FluidStack drain(int max, FluidAction a) {
            int n = Math.min(left(), max);
            if (n <= 0) return FluidStack.EMPTY;
            IFluidHandler h = next(facing().getOpposite());
            return h == null ? FluidStack.EMPTY : counted(h.drain(n, a), a);
        }

        private FluidStack counted(FluidStack got, FluidAction a) {
            if (!got.isEmpty() && a.execute()) count(got.getAmount());
            return got;
        }
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case 0 -> DeviceMenu.lo(limit);
                    case 1 -> DeviceMenu.hi(limit);
                    case 2 -> DeviceMenu.lo(allowed());
                    case 3 -> DeviceMenu.hi(allowed());
                    case 4 -> DeviceMenu.lo(flow());
                    case 5 -> DeviceMenu.hi(flow());
                    case 6 -> enabled ? 1 : 0;
                    case 7 -> mode;
                    case 8 -> signal;
                    case 9 -> BuiltInRegistries.FLUID.getId(fluid().getFluid());
                    default -> 0;
                };
            }

            @Override public void set(int i, int v) { }
            @Override public int getCount() { return DATA; }
        };
    }

    public void openTerminal(ServerPlayer sp) {
        DeviceMenu.open(sp, worldPosition, DeviceMenu.FLOW_VALVE, menuData(), Component.translatable("block.nuclearsq.flow_valve_sqc"));
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putInt("Limit", limit);
        tag.putInt("Mode", mode);
        tag.putInt("Signal", signal);
        tag.putBoolean("Enabled", enabled);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        limit = tag.contains("Limit") ? Math.max(0, Math.min(MAX_LIMIT, tag.getInt("Limit"))) : MAX_LIMIT;
        mode = Math.max(0, Math.min(MODES - 1, tag.getInt("Mode")));
        signal = Math.max(0, Math.min(15, tag.getInt("Signal")));
        enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
    }
}
