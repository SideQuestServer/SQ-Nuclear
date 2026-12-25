package com.sqc.nuclearsq.extractor;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;

public class VacuumHopperMenu extends FilterMenu {
    public static final int BUFFER_Y = 36, FILTER_Y = 70, INV_Y = 104, BTN_CLEAR = 0;

    public VacuumHopperMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), new SimpleContainer(VacuumHopperBlockEntity.SLOTS), new SimpleContainer(VacuumHopperBlockEntity.FILTER_SLOTS), new SimpleContainerData(1));
    }

    public VacuumHopperMenu(int id, Inventory inv, BlockPos pos, Container buffer, Container filters, ContainerData data) {
        super(ExtractorRegistry.HOPPER_MENU.get(), id, inv, pos, filters, data, ExtractorRegistry.HOPPER.get(), FILTER_Y, INV_Y, buffer, BUFFER_Y);
    }

    public boolean powered() { return value(0) != 0; }
    public int height() { return INV_Y + 82; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id != BTN_CLEAR || !(player.level().getBlockEntity(pos) instanceof VacuumHopperBlockEntity be)) return false;
        be.clearFilters();
        return true;
    }
}
