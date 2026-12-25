package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.registry.HeavyAssemblyRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.util.Mth;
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

public class RbmkPlantMenu extends AbstractContainerMenu {
    public static final int DATA = 5, W = 240, INV_X = (W - 9 * 18) / 2 + 1, INV_Y = 120, SLOT_Y = 72, LEFT_X = 20, RIGHT_X = 148;

    public final BlockPos pos;
    public final BigMachine machine;
    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final boolean server;
    private final int own;

    public RbmkPlantMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), BigMachine.values()[Mth.clamp(buf.readVarInt(), 0, BigMachine.values().length - 1)],
                new ItemStackHandler(6) {
                    @Override
                    public boolean isItemValid(int slot, ItemStack stack) {
                        return RbmkPlant.accepts(slot, stack);
                    }
                }, new ItemStackHandler(8), new SimpleContainerData(DATA), false);
    }

    public RbmkPlantMenu(int id, Inventory inv, BlockPos pos, BigMachine machine, IItemHandler input, IItemHandler output, ContainerData data, boolean server) {
        super(HeavyAssemblyRegistry.RBMK_PLANT_MENU.get(), id);
        checkContainerDataCount(data, DATA);
        this.pos = pos;
        this.machine = machine;
        this.data = data;
        this.server = server;
        this.access = ContainerLevelAccess.create(inv.player.level(), pos);
        if (assembly()) {
            for (int i = 0; i < 4; i++) addSlot(new SlotItemHandler(input, i, LEFT_X + i * 18, SLOT_Y));
            for (int i = 0; i < 2; i++) addSlot(new SlotItemHandler(input, 4 + i, RIGHT_X + i * 18, SLOT_Y));
        } else {
            for (int i = 0; i < 4; i++) addSlot(takeOnly(output, i, LEFT_X + i * 18, SLOT_Y));
            for (int i = 0; i < 4; i++) addSlot(takeOnly(output, 4 + i, RIGHT_X + i * 18, SLOT_Y));
        }
        own = slots.size();
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, INV_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 58));
        addDataSlots(data);
    }

    public boolean assembly() {
        return machine == BigMachine.RBMK_ASSEMBLY_PLANT;
    }

    public int own() {
        return own;
    }

    public int data(int i) {
        return data.get(i);
    }

    private static Slot takeOnly(IItemHandler h, int slot, int x, int y) {
        return new SlotItemHandler(h, slot, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        };
    }

    public static ContainerData data(BigMachineBlockEntity be) {
        return new ContainerData() {
            @Override
            public int get(int i) {
                RbmkPlant p = be.rbmkPlant();
                return switch (i) {
                    case 0 -> java.util.Arrays.asList(BigMachineBlockEntity.STATES).indexOf(be.isFormed() ? be.stateKey() : "unformed");
                    case 1 -> p == null ? 0 : p.progressPercent();
                    case 2 -> be.enabled() ? 1 : 0;
                    case 3 -> be.energy() == null ? 0 : (int) Math.min(100L, be.energy().getEnergyStored() * 100L / Math.max(1, be.energy().getMaxEnergyStored()));
                    default -> be.isFormed() ? 1 : 0;
                };
            }

            @Override
            public void set(int i, int v) {
            }

            @Override
            public int getCount() {
                return DATA;
            }
        };
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        ItemStack st = slot.getItem();
        if (st.isEmpty()) return ItemStack.EMPTY;
        ItemStack copy = st.copy();
        if (!(index < own ? moveItemStackTo(st, own, slots.size(), true) : assembly() && moveItemStackTo(st, 0, own, false))) return ItemStack.EMPTY;
        if (st.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return !server || stillValid(access, player, player.level().getBlockState(pos).getBlock());
    }
}
