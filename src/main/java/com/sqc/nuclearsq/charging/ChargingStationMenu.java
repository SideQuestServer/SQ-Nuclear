package com.sqc.nuclearsq.charging;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.registry.BigMachineRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class ChargingStationMenu extends AbstractContainerMenu {
    public static final int WIDTH = 176, BAY_X = 9, BAY_Y = 49, BAY_H = 20, INV_Y = 142;
    private final BlockPos pos;
    private final ContainerData data;

    public ChargingStationMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), new ItemStackHandler(ChargingBays.BAYS) {
            @Override public int getSlotLimit(int slot) { return 1; }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return ChargingBays.chargeable(stack); }
        }, new SimpleContainerData(ChargingBays.DATA));
    }

    public ChargingStationMenu(int id, Inventory inv, BlockPos pos, IItemHandler bays, ContainerData data) {
        super(ChargingRegistry.STATION_MENU.get(), id);
        this.pos = pos;
        this.data = data;
        for (int i = 0; i < ChargingBays.BAYS; i++) addSlot(new SlotItemHandler(bays, i, BAY_X, BAY_Y + i * BAY_H));
        int px = (WIDTH - 162) / 2 + 1;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, px + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, px + c * 18, INV_Y + 58));
        addDataSlots(data);
    }

    public static void open(ServerPlayer sp, BigMachineBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChargingStationMenu(id, inv, pos, be.bays().items(), be.bays().menuData()),
                Component.translatable("compendium.plant.charging_station.name")), buf -> buf.writeBlockPos(pos));
    }

    private int joined(int i) {
        return (data.get(i) & 0xFFFF) | data.get(i + 1) << 16;
    }

    public int stored() { return joined(0); }
    public int rate() { return joined(2); }
    public int height() { return INV_Y + 82; }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack st = slot.getItem(), copy = st.copy();
        int bays = ChargingBays.BAYS;
        if (st.isEmpty() || !(index < bays ? moveItemStackTo(st, bays, slots.size(), true) : moveItemStackTo(st, 0, bays, false))) return ItemStack.EMPTY;
        slot.setByPlayer(st.isEmpty() ? ItemStack.EMPTY : st);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(ContainerLevelAccess.create(player.level(), pos), player, BigMachineRegistry.CONTROLLERS.get(BigMachine.CHARGING_STATION).get());
    }
}
