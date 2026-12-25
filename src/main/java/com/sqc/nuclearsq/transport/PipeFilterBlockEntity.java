package com.sqc.nuclearsq.transport;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

public class PipeFilterBlockEntity extends BlockEntity {
    private ItemStack filter = ItemStack.EMPTY;
    @Nullable
    private Set<Item> allowed;
    private final IItemHandler[] sides = new IItemHandler[6];

    public PipeFilterBlockEntity(BlockPos pos, BlockState state) {
        super(TransportRegistry.PIPE_FILTER_BE.get(), pos, state);
    }

    public ItemStack filter() {
        if (filter.isEmpty()) filter = new ItemStack(TransportRegistry.PIPE_FILTER.get());
        return filter;
    }

    public void setFilter(ItemStack stack) {
        filter = stack.copyWithCount(1);
        changed();
    }

    public void store(List<ItemStack> items) {
        PipeFilterItem.store(filter(), items);
        changed();
    }

    private void changed() {
        allowed = null;
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public boolean passes(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (allowed == null) {
            allowed = new HashSet<>();
            for (ItemStack f : PipeFilterItem.list(filter())) if (!f.isEmpty()) allowed.add(f.getItem());
        }
        return allowed.contains(stack.getItem());
    }

    @Nullable
    public IItemHandler side(@Nullable Direction d) {
        if (d == null || d.getAxis() != getBlockState().getValue(PipeFilterBlock.AXIS)) return null;
        if (sides[d.ordinal()] == null) sides[d.ordinal()] = new Side(d);
        return sides[d.ordinal()];
    }

    @Nullable
    private IItemHandler beyond(Direction in) {
        BlockPos n = worldPosition.relative(in.getOpposite());
        if (level == null || !level.isLoaded(n)) return null;
        return level.getBlockEntity(n) instanceof ConduitBlockEntity c ? c.itemSide(in) : level.getCapability(Capabilities.ItemHandler.BLOCK, n, in);
    }

    private final class Side implements IItemHandler {
        private final Direction in;

        Side(Direction in) {
            this.in = in;
        }

        @Override
        public int getSlots() {
            IItemHandler h = beyond(in);
            return h == null ? 1 : Math.max(1, h.getSlots());
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            IItemHandler h = beyond(in);
            if (h == null || slot >= h.getSlots()) return ItemStack.EMPTY;
            ItemStack s = h.getStackInSlot(slot);
            return passes(s) ? s : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0 || !passes(stack)) return stack;
            IItemHandler h = beyond(in);
            return h == null ? stack : ItemHandlerHelper.insertItem(h, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            IItemHandler h = beyond(in);
            if (h == null || slot >= h.getSlots() || !passes(h.getStackInSlot(slot))) return ItemStack.EMPTY;
            return h.extractItem(slot, amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            IItemHandler h = beyond(in);
            return h == null || slot >= h.getSlots() ? 64 : h.getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return passes(stack);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.put("Filter", filter().save(reg));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        filter = ItemStack.parseOptional(reg, tag.getCompound("Filter"));
        allowed = null;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        return saveWithoutMetadata(reg);
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }
}
