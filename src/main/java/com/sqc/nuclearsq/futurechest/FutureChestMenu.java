package com.sqc.nuclearsq.futurechest;

import java.util.List;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.crate.ChestMenu;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class FutureChestMenu extends ChestMenu {
    public static final int COLS = 9;
    public final int rows;
    private final Container upgrades;

    public FutureChestMenu(int id, Inventory inv, Container container, Container upgrades, int capacity) {
        super(FutureChestRegistry.MENU.get(), id, container, capacity);
        checkContainerSize(upgrades, FutureChestBlockEntity.UPGRADE_SLOTS);
        this.upgrades = upgrades;
        this.rows = (capacity + COLS - 1) / COLS;
        container.startOpen(inv.player);
        for (int i = 0; i < capacity; i++) {
            addSlot(new Slot(container, i, 8 + (i % COLS) * 18, 18 + (i / COLS) * 18) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return container.canPlaceItem(getContainerSlot(), stack);
                }
            });
        }
        int ux = 8 + COLS * 18 + 8;
        for (int i = 0; i < FutureChestBlockEntity.UPGRADE_SLOTS; i++) {
            final int kind = i;
            addSlot(new Slot(upgrades, i, ux, 18 + i * 20) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof QuantumUpgradeItem u && u.kind.ordinal() == kind;
                }

                @Override
                public int getMaxStackSize() {
                    return QuantumUpgradeItem.Kind.values()[kind].stack;
                }

                @Override
                public boolean mayPickup(Player p) {
                    return kind != FutureChestBlockEntity.SLOT_CAPACITY || !(FutureChestMenu.this.container instanceof FutureChestBlockEntity be)
                            || be.isEmptyFrom(FutureChestBlockEntity.BASE_SIZE);
                }
            });
        }
        int py = invY(), px = 8;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, px + c * 18, py + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, px + c * 18, py + 58));
    }

    @Override
    public int invY() {
        return 18 + rows * 18 + 14;
    }

    public int height() {
        return invY() + 58 + 18 + 7;
    }

    @Override
    public int width() {
        return 8 + COLS * 18 + 8 + PANEL + 8;
    }

    @Override
    public void sort(List<Item> names, @Nullable MinecraftServer market) {
        super.sort(names, market);
        if (container instanceof FutureChestBlockEntity be) be.order = market == null ? 1 : 2;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            int upEnd = capacity + FutureChestBlockEntity.UPGRADE_SLOTS;
            if (index < upEnd) {
                if (!slot.mayPickup(player) || !moveItemStackTo(stack, upEnd, slots.size(), true)) return ItemStack.EMPTY;
            } else if (!moveItemStackTo(stack, capacity, upEnd, false) && !moveItemStackTo(stack, 0, capacity, false)) {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return moved;
    }

    @Override
    public boolean stillValid(Player player) {
        return container.stillValid(player);
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (container instanceof FutureChestBlockEntity be && be.order > 0 && be.hasUpgrade(QuantumUpgradeItem.Kind.SORTER)) {
            sort(slots.subList(0, capacity).stream().filter(Slot::hasItem).map(s -> s.getItem().getItem()).distinct().toList(), be.order == 2 ? player.getServer() : null);
        }
        container.stopOpen(player);
    }
}
