package com.sqc.nuclearsq.extractor;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.conveyor.ConveyorBlockEntity;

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

public class ItemExtractorBlockEntity extends BlockEntity {
    public static final int FILTER_SLOTS = 8, PERIOD = 10, BATCH = 16, EVENT_MOVE = 1;
    public static final double MOUTH = 1 / 16.0, START_Y = 0.25, LIFT = 0.2;
    private final SimpleContainer filters = new SimpleContainer(FILTER_SLOTS);
    private boolean output;
    private boolean powered;
    private int cooldown;
    private long animStart = -1000;
    private final IItemHandler insert = new IItemHandler() {
        @Override
        public int getSlots() { return 1; }

        @Override
        public ItemStack getStackInSlot(int slot) { return ItemStack.EMPTY; }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            IItemHandler t = target();
            if (output || powered || t == null || stack.isEmpty() || !Filters.matches(filters, stack)) return stack;
            ItemStack left = ItemHandlerHelper.insertItem(t, stack, simulate);
            if (!simulate && left.getCount() != stack.getCount()) moved();
            return left;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }

        @Override
        public int getSlotLimit(int slot) { return 64; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) { return !output && Filters.matches(filters, stack); }
    };

    public ItemExtractorBlockEntity(BlockPos pos, BlockState state) {
        super(ExtractorRegistry.EXTRACTOR_BE.get(), pos, state);
        filters.addListener(c -> changed());
    }

    public SimpleContainer filters() { return filters; }
    public boolean output() { return output; }
    public long animStart() { return animStart; }

    public Direction facing() {
        return ExtractorRegistry.facing(getBlockState());
    }

    @Nullable
    public IItemHandler handler(@Nullable Direction side) {
        return side == facing().getOpposite() ? null : insert;
    }

    @Nullable
    private IItemHandler target() {
        if (level == null) return null;
        Direction f = facing();
        return level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.relative(f.getOpposite()), f);
    }

    public void toggleMode() {
        output = !output;
        changed();
    }

    public void clearFilters() {
        filters.clearContent();
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private void moved() {
        if (level != null) level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_MOVE, 0);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id != EVENT_MOVE) return super.triggerEvent(id, param);
        if (level != null) {
            long now = level.getGameTime();
            animStart = now - animStart < 28 ? now - 2 : now;
        }
        return true;
    }

    public void serverTick() {
        if (level == null) return;
        boolean p = level.hasNeighborSignal(worldPosition);
        if (p != powered) {
            powered = p;
            setChanged();
        }
        if (--cooldown > 0) return;
        cooldown = PERIOD;
        if (powered) return;
        IItemHandler t = target();
        if (t == null) return;
        if (output) eject(t);
        else pull(t);
    }

    private void pull(IItemHandler t) {
        Direction f = facing();
        AABB area = new AABB(worldPosition.relative(f)).minmax(new AABB(worldPosition));
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, area, ItemEntity::isAlive)) {
            ItemStack st = e.getItem();
            if (st.isEmpty() || !Filters.matches(filters, st)) continue;
            ItemStack part = st.copyWithCount(Math.min(BATCH, st.getCount()));
            ItemStack left = ItemHandlerHelper.insertItem(t, part, false);
            int n = part.getCount() - left.getCount();
            if (n <= 0) continue;
            ItemStack rest = st.copy();
            rest.shrink(n);
            if (rest.isEmpty()) e.discard();
            else e.setItem(rest);
            moved();
            return;
        }
    }

    private void eject(IItemHandler t) {
        Direction f = facing();
        BlockPos front = worldPosition.relative(f);
        ConveyorBlockEntity belt = level.getBlockEntity(front) instanceof ConveyorBlockEntity c ? c : null;
        boolean roll = belt == null && ExtractorRegistry.isHopper(level.getBlockState(worldPosition.below()));
        if (belt != null) {
            if (!belt.fits(f, belt.start())) {
                if (belt.speed() > 1) cooldown = 1;
                return;
            }
        } else if (roll) {
            if (!level.getEntitiesOfClass(ItemEntity.class, new AABB(worldPosition)).isEmpty()) return;
        } else {
            if (!level.getBlockState(front).getCollisionShape(level, front).isEmpty()) return;
            if (!level.getEntitiesOfClass(ItemEntity.class, new AABB(front)).isEmpty()) return;
        }
        for (int s = 0; s < t.getSlots(); s++) {
            ItemStack sim = t.extractItem(s, belt != null ? ConveyorBlockEntity.BATCH : BATCH, true);
            if (sim.isEmpty() || !Filters.matches(filters, sim)) continue;
            ItemStack got = t.extractItem(s, sim.getCount(), false);
            if (got.isEmpty()) continue;
            if (belt != null) {
                belt.put(got, f, belt.start());
                cooldown = PERIOD / belt.speed();
            }
            else spawn(got, f, front, roll);
            moved();
            return;
        }
    }

    private void spawn(ItemStack stack, Direction f, BlockPos front, boolean roll) {
        double x = worldPosition.getX() + 0.5 + f.getStepX() * MOUTH, z = worldPosition.getZ() + 0.5 + f.getStepZ() * MOUTH;
        ItemEntity e = new ItemEntity(level, x, worldPosition.getY() + START_Y, z, stack, 0, 0, 0);
        if (roll) {
            e.setDeltaMovement(f.getStepX() * 0.02, 0, f.getStepZ() * 0.02);
        } else {
            BlockPos below = front.below();
            float friction = level.getBlockState(below).isAir() ? 0.6f : level.getBlockState(below).getFriction(level, below, e);
            double v = (1 - MOUTH) / reach(friction);
            e.setDeltaMovement(f.getStepX() * v, LIFT, f.getStepZ() * v);
        }
        e.setDefaultPickUpDelay();
        level.addFreshEntity(e);
    }

    static double reach(float friction) {
        double y = START_Y, vy = LIFT, vx = 1, x = 0;
        boolean ground = false;
        for (int i = 0; i < 100; i++) {
            vy -= 0.04;
            y += vy;
            x += vx;
            ground = y <= 0;
            if (ground) {
                y = 0;
                vy = 0;
            }
            vx *= ground ? friction * 0.98 : 0.98;
            vy *= 0.98;
            if (ground && Math.abs(vx) < 1e-4 && Math.abs(vy) < 0.01) break;
        }
        return x;
    }

    public ContainerData menuData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                return switch (i) {
                    case 0 -> output ? 1 : 0;
                    case 1 -> powered ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int i, int v) {}

            @Override
            public int getCount() { return 2; }
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.saveAdditional(tag, reg);
        tag.putBoolean("output", output);
        if (!filters.isEmpty()) tag.put("filters", filters.createTag(reg));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider reg) {
        super.loadAdditional(tag, reg);
        output = tag.getBoolean("output");
        filters.clearContent();
        if (tag.contains("filters", Tag.TAG_LIST)) filters.fromTag(tag.getList("filters", Tag.TAG_COMPOUND), reg);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider reg) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, reg);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
