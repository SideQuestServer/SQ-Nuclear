package com.sqc.nuclearsq.extractor;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;

public class ItemExtractorMenu extends FilterMenu {
    public static final int FILTER_Y = 48, INV_Y = 90, BTN_MODE = 0, BTN_CLEAR = 1;

    public ItemExtractorMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), new SimpleContainer(ItemExtractorBlockEntity.FILTER_SLOTS), new SimpleContainerData(2));
    }

    public ItemExtractorMenu(int id, Inventory inv, BlockPos pos, Container filters, ContainerData data) {
        super(ExtractorRegistry.EXTRACTOR_MENU.get(), id, inv, pos, filters, data, ExtractorRegistry.EXTRACTOR.get(), FILTER_Y, INV_Y, null, 0);
    }

    public boolean output() { return value(0) != 0; }
    public boolean powered() { return value(1) != 0; }
    public int height() { return INV_Y + 82; }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player.level().getBlockEntity(pos) instanceof ItemExtractorBlockEntity be)) return false;
        switch (id) {
            case BTN_MODE -> be.toggleMode();
            case BTN_CLEAR -> be.clearFilters();
            default -> {
                return false;
            }
        }
        return true;
    }
}
