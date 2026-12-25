package com.sqc.nuclearsq.weapon;

import com.sqc.nuclearsq.tool.ToolRegistry;
import com.sqc.nuclearsq.tool.ToolbenchBlock;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class WeaponBenchMenu extends AbstractContainerMenu {
    public static final int BUILD = 3, PICK = 16, INV_X = 48, INV_Y = 138;

    private final ContainerLevelAccess access;
    private final Inventory inv;
    private final DataSlot choice = DataSlot.standalone();

    public WeaponBenchMenu(int id, Inventory inv) {
        this(id, inv, ContainerLevelAccess.NULL);
    }

    public WeaponBenchMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(WeaponRegistry.MENU.get(), id);
        this.access = access;
        this.inv = inv;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, INV_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, INV_X + c * 18, INV_Y + 58));
        choice.set(WeaponParts.DEFAULT.pack());
        addDataSlot(choice);
    }

    public WeaponParts parts() {
        return WeaponParts.unpack(choice.get());
    }

    public int stock(Cost cost) {
        int n = 0;
        for (ItemStack s : inv.items) if (cost.matches(s)) n += s.getCount();
        return n;
    }

    public boolean affordable() {
        if (inv.player.getAbilities().instabuild) return true;
        for (Cost c : parts().costs()) if (stock(c) < c.count()) return false;
        return true;
    }

    public static int pick(int kind, int option) {
        return PICK + kind * 16 + option;
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id == ToolbenchBlock.SWITCH) {
            p.openMenu(ToolbenchBlock.crafting(access));
            return true;
        }
        if (id == ToolbenchBlock.TO_MODULES) {
            p.openMenu(ToolbenchBlock.modules(access));
            return true;
        }
        if (id == BUILD) return build(p);
        int kind = (id - PICK) >> 4, option = (id - PICK) & 15;
        if (id < PICK || kind > 3 || option >= WeaponParts.options(kind).length) return false;
        choice.set(choice.get() & ~(15 << kind * 4) | option << kind * 4);
        return true;
    }

    private boolean build(Player p) {
        if (!affordable()) return false;
        if (p.level().isClientSide) return true;
        if (!p.getAbilities().instabuild) {
            for (Cost c : parts().costs()) {
                int left = c.count();
                for (int i = 0; i < inv.items.size() && left > 0; i++) {
                    ItemStack s = inv.items.get(i);
                    if (!c.matches(s)) continue;
                    int n = Math.min(left, s.getCount());
                    s.shrink(n);
                    left -= n;
                }
            }
            inv.setChanged();
        }
        inv.placeItemBackInInventory(WeaponItem.make(parts()));
        access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0f, 0.9f));
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack stack = slot.getItem(), before = stack.copy();
        if (!(index < 27 ? moveItemStackTo(stack, 27, 36, false) : moveItemStackTo(stack, 0, 27, false))) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return before;
    }

    @Override
    public boolean stillValid(Player p) {
        return stillValid(access, p, ToolRegistry.TOOLBENCH.get());
    }
}
