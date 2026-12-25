package com.sqc.nuclearsq.extractor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

public class VacuumHopperBlockEntity extends BlockEntity {
    public static final int SLOTS = 5, FILTER_SLOTS = 5, PERIOD = 8, BATCH = 8;
    private final SimpleContainer buffer = new SimpleContainer(SLOTS) {
        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return Filters.matches(filters, stack);
        }
    };
    private final SimpleContainer filters = new SimpleContainer(FILTER_SLOTS);
    private final IItemHandler handler = new InvWrapper(buffer);
    private boolean powered;
    private int cooldown;

    public VacuumHopperBlockEntity(BlockPos pos, BlockState state) {
        super(ExtractorRegistry.HOPPER_BE.get(), pos, state);
        buffer.addListener(c -> setChanged());
        filters.addListener(c -> changed());
    }

    public SimpleContainer buffer() { return buffer; }
    public SimpleContainer filters() { return filters; }
    public boolean powered() { return powered; }

    public IItemHandler handler() {
        return handler;
    }

    public Direction facing() {
        return getBlockState().getValue(VacuumHopperBlock.FACING);
    }

    public void clearFilters() {
        filters.clearContent();
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public void serverTick() {
        if (level == null) return;
        boolean p = level.hasNeighborSignal(worldPosition);
        if (p != powered) {
            powered = p;
            changed();
        }
        if (--cooldown > 0) return;
        cooldown = PERIOD;
        if (powered) return;
        if (!pullInventory()) pullItems();
        push();
    }

    private boolean pullInventory() {
        IItemHandler src = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.above(), Direction.DOWN);
        if (src == null) return false;
        int left = BATCH;
        for (int s = 0; s < src.getSlots() && left > 0; s++) {
            ItemStack sim = src.extractItem(s, left, true);
            if (sim.isEmpty() || !Filters.matches(filters, sim)) continue;
            int fit = sim.getCount() - ItemHandlerHelper.insertItem(handler, sim, true).getCount();
            if (fit <= 0) continue;
            ItemStack got = src.extractItem(s, fit, false);
            ItemHandlerHelper.insertItem(handler, got, false);
            left -= got.getCount();
        }
        return true;
    }

    private void pullItems() {
        AABB area = new AABB(worldPosition.getX(), worldPosition.getY() + 11 / 16.0, worldPosition.getZ(),
                worldPosition.getX() + 1, worldPosition.getY() + 2, worldPosition.getZ() + 1);
        int left = BATCH;
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, area, ItemEntity::isAlive)) {
            if (left <= 0) break;
            ItemStack st = e.getItem();
            if (st.isEmpty() || !Filters.matches(filters, st)) continue;
            ItemStack part = st.copyWithCount(Math.min(left, st.getCount()));
            int n = part.getCount() - ItemHandlerHelper.insertItem(handler, part, false).getCount();
            if (n <= 0) continue;
            left -= n;
            ItemStack rest = st.copy();
            rest.shrink(n);
            if (rest.isEmpty()) e.discard();
            else e.setItem(rest);
        }
    }

    private void push() {
        Direction f = facing();
        IItemHandler t = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(f), f.getOpposite());
        if (t == null) return;
        int left = BATCH;
        for (int s = 0; s < SLOTS && left > 0; s++) {
            ItemStack st = buffer.getItem(s);
            if (st.isEmpty()) continue;
            ItemStack part = st.copyWithCount(Math.min(left, st.getCount()));
            int n = part.getCount() - ItemHandlerHelper.insertItem(t, part, false).getCount();
            if (n <= 0) continue;
            st.shrink(n);
            buffer.setChanged();
            left -= n;
        }
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int i) { return i == 0 && powered ? 1 : 0; }

            @Override
            public void set(int i, int v) {}

            @Override
            public int getCount() { return 1; }
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putBoolean("powered", powered);
        if (!buffer.isEmpty()) tag.put("buffer", buffer.createTag(reg));
        if (!filters.isEmpty()) tag.put("filters", filters.createTag(reg));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        powered = tag.getBoolean("powered");
        buffer.clearContent();
        filters.clearContent();
        if (tag.contains("buffer", Tag.TAG_LIST)) buffer.fromTag(tag.getList("buffer", Tag.TAG_COMPOUND), reg);
        if (tag.contains("filters", Tag.TAG_LIST)) filters.fromTag(tag.getList("filters", Tag.TAG_COMPOUND), reg);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("powered", powered);
        if (!filters.isEmpty()) tag.put("filters", filters.createTag(reg));
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
