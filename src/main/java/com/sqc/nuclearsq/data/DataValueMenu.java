package com.sqc.nuclearsq.data;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public class DataValueMenu extends AbstractContainerMenu {
    public static final int ROWS = 3;
    public final BlockPos pos;

    public DataValueMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, buf.readBlockPos());
    }

    public DataValueMenu(int id, BlockPos pos) {
        super(DataRegistry.VALUE_MENU.get(), id);
        this.pos = pos;
    }

    public static void open(ServerPlayer sp, BlockPos pos) {
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new DataValueMenu(id, pos),
                Component.translatable(sp.level().getBlockState(pos).getBlock().getDescriptionId())), buf -> buf.writeBlockPos(pos));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= 2 * ROWS || !(player.level().getBlockEntity(pos) instanceof DataInstrumentBlockEntity be)) return false;
        int dir = id % 2 == 0 ? -1 : 1;
        switch (id / 2) {
            case 0 -> be.cycleSource(dir);
            case 1 -> be.cycleKey(dir);
            default -> DataInstrumentBlock.setMode(player.level(), pos, be.mode() + dir);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).getBlock() instanceof DataInstrumentBlock
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }
}
