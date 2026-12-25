package com.sqc.nuclearsq.machine;

import com.sqc.nuclearsq.registry.TestSourceRegistry;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class CreativeSourceMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final DataSlot fluid;

    public CreativeSourceMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, buf.readBlockPos(), DataSlot.standalone());
    }

    private CreativeSourceMenu(int id, BlockPos pos, DataSlot fluid) {
        super(TestSourceRegistry.SOURCE_MENU.get(), id);
        this.pos = pos;
        this.fluid = addDataSlot(fluid);
    }

    public static CreativeSourceMenu of(int id, CreativeSourceBlockEntity be) {
        return new CreativeSourceMenu(id, be.getBlockPos(), new DataSlot() {
            @Override public int get() { return BuiltInRegistries.FLUID.getId(be.fluid()); }
            @Override public void set(int v) { }
        });
    }

    public static void open(ServerPlayer sp, CreativeSourceBlockEntity be) {
        sp.openMenu(new SimpleMenuProvider((id, inv, p) -> of(id, be), be.getBlockState().getBlock().getName()), buf -> buf.writeBlockPos(be.getBlockPos()));
    }

    public static boolean selectable(Fluid f) {
        return f != Fluids.EMPTY && f.isSource(f.defaultFluidState());
    }

    public static List<Fluid> fluids() {
        return BuiltInRegistries.FLUID.stream().filter(CreativeSourceMenu::selectable).toList();
    }

    public Fluid fluid() {
        return BuiltInRegistries.FLUID.byId(fluid.get());
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        Fluid f = BuiltInRegistries.FLUID.byId(id);
        if (!player.isCreative() || !selectable(f) || !(player.level().getBlockEntity(pos) instanceof CreativeSourceBlockEntity be)) return false;
        be.setFluid(f);
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isCreative() && stillValid(ContainerLevelAccess.create(player.level(), pos), player, TestSourceRegistry.FLUID_SOURCE.get());
    }
}
