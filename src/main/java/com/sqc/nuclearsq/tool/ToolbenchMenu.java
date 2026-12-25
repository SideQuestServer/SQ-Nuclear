package com.sqc.nuclearsq.tool;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class ToolbenchMenu extends AbstractContainerMenu {
    public static final int TOOL_X = 26, TOOL_Y = 40, MODULE_X = 62, MODULE_Y = 20, ROW = 20, INV_Y = 130;
    private static final PickaxeUpgrade[] UPGRADES = PickaxeUpgrade.values();
    private static final int OWN = 1 + UPGRADES.length;

    private final ContainerLevelAccess access;
    private final Player player;
    private final SimpleContainer box = new SimpleContainer(OWN) {
        @Override
        public void setChanged() {
            super.setChanged();
            ToolbenchMenu.this.slotsChanged(this);
        }
    };

    public ToolbenchMenu(int id, Inventory inv) {
        this(id, inv, ContainerLevelAccess.NULL);
    }

    public ToolbenchMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(ToolRegistry.MENU.get(), id);
        this.access = access;
        this.player = inv.player;
        addSlot(new Slot(box, 0, TOOL_X, TOOL_Y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.getItem() instanceof SteelPickaxeItem;
            }

            @Override
            public int getMaxStackSize() {
                return 1;
            }
        });
        for (PickaxeUpgrade u : UPGRADES) {
            addSlot(new Slot(box, 1 + u.ordinal(), MODULE_X, MODULE_Y + u.ordinal() * ROW) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof PickaxeUpgradeItem item && item.upgrade == u;
                }
            });
        }
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, INV_Y + 58));
    }

    public ItemStack tool() {
        return box.getItem(0);
    }

    @Override
    public void slotsChanged(Container container) {
        if (player == null || player.level().isClientSide) return;
        ItemStack tool = box.getItem(0);
        boolean installed = false;
        if (tool.getItem() instanceof SteelPickaxeItem) {
            for (PickaxeUpgrade u : UPGRADES) {
                ItemStack module = box.getItem(1 + u.ordinal());
                int now = u.level(tool);
                if (!(module.getItem() instanceof PickaxeUpgradeItem item) || item.tier != now + 1) continue;
                module.shrink(1);
                u.set(tool, now + 1);
                installed = true;
            }
        }
        if (installed) {
            access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 1.0f, 1.0f));
        }
        super.slotsChanged(container);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        ItemStack moved = ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            moved = stack.copy();
            if (index < OWN) {
                if (!moveItemStackTo(stack, OWN, slots.size(), true)) return ItemStack.EMPTY;
            } else if (stack.getItem() instanceof SteelPickaxeItem) {
                if (!moveItemStackTo(stack, 0, 1, false)) return ItemStack.EMPTY;
            } else if (stack.getItem() instanceof PickaxeUpgradeItem item) {
                int at = 1 + item.upgrade.ordinal();
                if (!moveItemStackTo(stack, at, at + 1, false)) return ItemStack.EMPTY;
            } else {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return moved;
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id == ToolbenchBlock.TO_WEAPONS) {
            p.openMenu(ToolbenchBlock.weapons(access));
            return true;
        }
        if (id != ToolbenchBlock.SWITCH) return false;
        p.openMenu(ToolbenchBlock.crafting(access));
        return true;
    }

    @Override
    public boolean stillValid(Player p) {
        return stillValid(access, p, ToolRegistry.TOOLBENCH.get());
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        access.execute((level, pos) -> clearContainer(p, box));
    }
}
