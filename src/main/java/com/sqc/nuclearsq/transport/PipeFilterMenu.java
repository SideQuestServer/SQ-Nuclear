package com.sqc.nuclearsq.transport;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class PipeFilterMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176, FILTER_Y = 30, INV_Y = 72;
    @Nullable
    private final InteractionHand hand;
    @Nullable
    private final BlockPos pos;
    private final Player player;
    private final SimpleContainer filters = new SimpleContainer(PipeFilterItem.SLOTS);
    private final int locked;

    public PipeFilterMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readByte(), buf);
    }

    private PipeFilterMenu(int id, Inventory inv, int mode, RegistryFriendlyByteBuf buf) {
        this(id, inv, mode == 2 ? null : mode == 1 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, mode == 2 ? buf.readBlockPos() : null);
    }

    public PipeFilterMenu(int id, Inventory inv, InteractionHand hand) {
        this(id, inv, hand, null);
    }

    public PipeFilterMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, null, pos);
    }

    private PipeFilterMenu(int id, Inventory inv, @Nullable InteractionHand hand, @Nullable BlockPos pos) {
        super(TransportRegistry.PIPE_FILTER_MENU.get(), id);
        this.hand = hand;
        this.pos = pos;
        this.player = inv.player;
        this.locked = hand == InteractionHand.MAIN_HAND ? inv.selected : -1;
        List<ItemStack> now = PipeFilterItem.list(source());
        for (int i = 0; i < PipeFilterItem.SLOTS; i++) filters.setItem(i, now.get(i));
        int x0 = (WIDTH - PipeFilterItem.SLOTS * 18) / 2 + 1;
        for (int i = 0; i < PipeFilterItem.SLOTS; i++) {
            addSlot(new Slot(filters, i, x0 + i * 18, FILTER_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player p) {
                    return false;
                }
            });
        }
        int px = (WIDTH - 162) / 2 + 1;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, px + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) {
            final int k = c;
            addSlot(new Slot(inv, c, px + c * 18, INV_Y + 58) {
                @Override
                public boolean mayPickup(Player p) {
                    return k != locked;
                }
            });
        }
    }

    public int height() {
        return INV_Y + 82;
    }

    public boolean empty() {
        return filters.isEmpty();
    }

    private void setFilter(int slot, ItemStack stack) {
        if (!stack.isEmpty()) {
            if (stack.getItem() instanceof PipeFilterItem) return;
            for (int i = 0; i < PipeFilterItem.SLOTS; i++) if (i != slot && filters.getItem(i).is(stack.getItem())) return;
        }
        filters.setItem(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        save();
    }

    @Nullable
    private PipeFilterBlockEntity block() {
        return pos != null && player.level().getBlockEntity(pos) instanceof PipeFilterBlockEntity be ? be : null;
    }

    private ItemStack source() {
        if (pos == null) return player.getItemInHand(hand);
        PipeFilterBlockEntity be = block();
        return be == null ? ItemStack.EMPTY : be.filter();
    }

    private void save() {
        if (player.level().isClientSide) return;
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < PipeFilterItem.SLOTS; i++) items.add(filters.getItem(i));
        if (pos != null) {
            PipeFilterBlockEntity be = block();
            if (be != null) be.store(items);
            return;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof PipeFilterItem) PipeFilterItem.store(held, items);
    }

    @Override
    public void clicked(int slotId, int button, ClickType type, Player p) {
        if (slotId >= 0 && slotId < PipeFilterItem.SLOTS) {
            if (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE) setFilter(slotId, type == ClickType.QUICK_MOVE ? ItemStack.EMPTY : getCarried());
            return;
        }
        if (type == ClickType.SWAP && button == locked) return;
        super.clicked(slotId, button, type, p);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.container != filters && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        if (index < PipeFilterItem.SLOTS) return ItemStack.EMPTY;
        ItemStack st = slots.get(index).getItem();
        if (st.isEmpty()) return ItemStack.EMPTY;
        for (int i = 0; i < PipeFilterItem.SLOTS; i++) if (filters.getItem(i).is(st.getItem())) return ItemStack.EMPTY;
        for (int i = 0; i < PipeFilterItem.SLOTS; i++) {
            if (filters.getItem(i).isEmpty()) {
                setFilter(i, st);
                break;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        if (pos != null) return block() != null && p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
        return p.getItemInHand(hand).getItem() instanceof PipeFilterItem;
    }
}
