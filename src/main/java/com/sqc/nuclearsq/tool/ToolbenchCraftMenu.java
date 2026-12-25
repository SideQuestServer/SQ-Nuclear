package com.sqc.nuclearsq.tool;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;

public class ToolbenchCraftMenu extends CraftingMenu {
    private final ContainerLevelAccess access;

    public ToolbenchCraftMenu(int id, Inventory inv, ContainerLevelAccess access) {
        super(id, inv, access);
        this.access = access;
    }

    @Override
    public boolean stillValid(Player p) {
        return stillValid(access, p, ToolRegistry.TOOLBENCH.get());
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id == ToolbenchBlock.TO_WEAPONS) {
            p.openMenu(ToolbenchBlock.weapons(access));
            return true;
        }
        if (id != ToolbenchBlock.SWITCH) return false;
        p.openMenu(ToolbenchBlock.modules(access));
        return true;
    }
}
