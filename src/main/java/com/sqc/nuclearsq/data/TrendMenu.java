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

public class TrendMenu extends AbstractContainerMenu {
    public static final int ROWS = 1 + 2 * TrendRecorderBlockEntity.CHANNELS;
    public final BlockPos pos;

    public TrendMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, buf.readBlockPos());
    }

    public TrendMenu(int id, BlockPos pos) {
        super(DataRegistry.TREND_MENU.get(), id);
        this.pos = pos;
    }

    public static void open(ServerPlayer sp, BlockPos pos) {
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new TrendMenu(id, pos),
                Component.translatable(sp.level().getBlockState(pos).getBlock().getDescriptionId())), buf -> buf.writeBlockPos(pos));
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= 2 * ROWS || !(player.level().getBlockEntity(pos) instanceof TrendRecorderBlockEntity be)) return false;
        int dir = id % 2 == 0 ? -1 : 1, row = id / 2;
        if (row == 0) be.cycleRange(dir);
        else if (row % 2 == 1) be.cycleSource((row - 1) / 2, dir);
        else be.cycleKey((row - 1) / 2, dir);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockState(pos).getBlock() instanceof TrendRecorderBlock
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }
}
