package com.sqc.nuclearsq.apps;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class PageMenu extends AbstractContainerMenu {
    public static final int W = 300, H = 212, INV_H = 86, TRAY_X = 34, TRAY_Y = H + 34, INV_X = 120, INV_Y = H + 8;

    public final BlockPos pos;
    public final int view;
    public final boolean hasSlots;
    private final SimpleContainer tray = new SimpleContainer(1);
    public int tab;
    public String good;
    public int range;
    private boolean closed;

    public static boolean withSlots(int view) {
        return view == AppMonitor.EXCHANGE || view == AppMonitor.POST || view == AppMonitor.JOBS;
    }

    public PageMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), buf.readVarInt());
    }

    public PageMenu(int id, Inventory inv, BlockPos pos, int view) {
        super(AppRegistry.PAGE_MENU.get(), id);
        this.pos = pos;
        this.view = view;
        this.hasSlots = withSlots(view);
        if (!hasSlots) return;
        if (inv.player instanceof net.minecraft.server.level.ServerPlayer sp)
            tray.addListener(c -> {
                if (!closed && sp.containerMenu == this) PageApp.send(sp, pos, view, tab, "");
            });
        addSlot(new Slot(tray, 0, TRAY_X, TRAY_Y));
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, INV_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 58));
    }

    public ItemStack tray() {
        return hasSlots ? tray.getItem(0) : ItemStack.EMPTY;
    }

    public void setTray(ItemStack s) {
        if (!hasSlots) return;
        tray.setItem(0, s);
        broadcastChanges();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!hasSlots) return ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        ItemStack st = slot.getItem();
        if (st.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = st.copy();
        if (!(index == 0 ? moveItemStackTo(st, 1, this.slots.size(), true) : moveItemStackTo(st, 0, 1, false))) return ItemStack.EMPTY;
        if (st.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        closed = true;
        if (hasSlots && !player.level().isClientSide) clearContainer(player, tray);
    }

    @Override
    public boolean stillValid(Player player) {
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 8.5 * 8.5
                && player.level().getBlockState(pos).getBlock() instanceof AppMonitorBlock;
    }
}
