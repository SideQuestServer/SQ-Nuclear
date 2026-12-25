package com.sqc.nuclearsq.transport;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.BigPortBlockEntity;
import com.sqc.nuclearsq.machine.big.BigPortKind;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public class BigPipeBlockEntity extends BlockEntity {
    public static final int RATE = 5120, CAPACITY = 16000;

    private final FluidTank tank = new FluidTank(CAPACITY, fs -> fs.is(FluidTags.WATER)) {
        @Override
        protected void onContentsChanged() {
            setChanged();
        }
    };
    private static final int HOLD_TICKS = 40;
    private final long[] recvAt = {-HOLD_TICKS, -HOLD_TICKS, -HOLD_TICKS, -HOLD_TICKS, -HOLD_TICKS, -HOLD_TICKS};
    private int post;

    public BigPipeBlockEntity(BlockPos pos, BlockState state) {
        super(TransportRegistry.BIG_PIPE_BE.get(), pos, state);
    }

    public FluidTank tank() {
        return tank;
    }

    int receive(Direction from, FluidStack stack) {
        int n = tank.fill(stack, IFluidHandler.FluidAction.EXECUTE);
        if (n > 0) recvAt[from.ordinal()] = level.getGameTime();
        return n;
    }

    void serverTick() {
        if (level == null) return;
        BlockState state = getBlockState();
        Direction.Axis axis = state.getValue(BigPipeBlock.AXIS);
        int quad = state.getValue(BigPipeBlock.QUAD);
        Direction[] ends = {Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE),
                Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE)};
        Direction bend = BigPipeBlock.bendDir(state);
        Direction[] all = bend == null ? ends : new Direction[] {ends[0], ends[1], bend, bend.getOpposite()};
        for (Direction d : ends) {
            if (tank.getSpace() <= 0) break;
            IFluidHandler h = portAt(worldPosition.relative(d));
            if (h == null) continue;
            FluidStack got = h.drain(Math.min(RATE, tank.getSpace()), IFluidHandler.FluidAction.EXECUTE);
            if (!got.isEmpty()) {
                tank.fill(got, IFluidHandler.FluidAction.EXECUTE);
                recvAt[d.ordinal()] = level.getGameTime();
            }
        }
        int blocked = tank.isEmpty() ? 0 : came(state, axis, quad, bend);
        for (Direction d : all) {
            if (tank.isEmpty()) break;
            if ((blocked & 1 << d.ordinal()) != 0) continue;
            BlockPos n = worldPosition.relative(d);
            FluidStack offer = tank.drain(Math.min(RATE, tank.getFluidAmount()), IFluidHandler.FluidAction.SIMULATE);
            if (offer.isEmpty()) break;
            int moved = 0;
            IFluidHandler h = portAt(n);
            if (h != null) {
                moved = h.fill(offer, IFluidHandler.FluidAction.EXECUTE);
            } else if (level.getBlockEntity(n) instanceof BigPipeBlockEntity p && accepts(axis, quad, bend, d, p.getBlockState())) {
                moved = p.receive(d.getOpposite(), offer);
            }
            if (moved > 0) tank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private int came(BlockState state, Direction.Axis axis, int quad, @Nullable Direction bend) {
        BlockPos o = BigPipeBlock.origin(worldPosition, axis, quad);
        Direction up = Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE);
        int from = bend == null ? 0 : -((state.getValue(BigPipeBlock.BEND) - 1) % 2), mask = 0;
        for (int t = from; t <= (bend == null ? 0 : from + 1); t++) {
            for (int q = 0; q < 4; q++) {
                if (level.getBlockEntity(BigPipeBlock.cell(o.relative(up, t), axis, q)) instanceof BigPipeBlockEntity p) {
                    for (int i = 0; i < 6; i++) if (level.getGameTime() - p.recvAt[i] < HOLD_TICKS) mask |= 1 << i;
                }
            }
        }
        return mask;
    }

    private static boolean accepts(Direction.Axis axis, int quad, Direction bend, Direction d, BlockState ps) {
        Direction.Axis pa = ps.getValue(BigPipeBlock.AXIS);
        Direction pb = BigPipeBlock.bendDir(ps);
        if (d.getAxis() == axis) return pa == axis && ps.getValue(BigPipeBlock.QUAD) == quad || bend == null && pb == d.getOpposite();
        if (bend == null) return false;
        if (d == bend && pa == bend.getAxis() && pb == null) return true;
        return pa == axis && pb == bend;
    }

    public int post() {
        return post;
    }

    void setPost(int p) {
        if (p == post) return;
        post = p;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    public ModelData getModelData() {
        return ModelData.builder().with(ConduitBlockEntity.POST, post).build();
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("post", post);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private IFluidHandler portAt(BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BigPortBlockEntity pe) || pe.kind() != BigPortKind.BIG_WATER) return null;
        BigMachineBlockEntity c = pe.findController();
        return c == null ? null : c.fluidsAt(pe.portName());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("tank", tank.writeToNBT(registries, new CompoundTag()));
        if (post != 0) tag.putInt("post", post);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("tank")) tank.readFromNBT(registries, tag.getCompound("tank"));
        int old = post;
        post = tag.getInt("post");
        if (post != old && level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_IMMEDIATE);
        }
    }
}
