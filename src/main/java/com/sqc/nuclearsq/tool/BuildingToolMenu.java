package com.sqc.nuclearsq.tool;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

public class BuildingToolMenu extends AbstractContainerMenu {
    public static final int MODE = 0, LOCK = 3, ROTATE = 6, MIRROR = 7, CLEAR_CORNER = 8, CLEAR_TEMPLATE = 9, KIND = 10, NEXT_BLOCK = 11,
            UNDO = 12, CLEAR_ANCHOR = 13, ERASE = 15, ANIM = 16, REDO = 17, REPLACE = 18, SOLID = 19, SET_KIND = 20,
            SLOT_LOAD = 40, SLOT_SAVE = 50;

    private final Player player;

    public BuildingToolMenu(int id, Inventory inv) {
        super(ToolRegistry.BUILDING_MENU.get(), id);
        this.player = inv.player;
    }

    public static ItemStack tool(Player p) {
        ItemStack s = p.getMainHandItem();
        if (s.getItem() instanceof BuildingToolItem) return s;
        s = p.getOffhandItem();
        return s.getItem() instanceof BuildingToolItem ? s : ItemStack.EMPTY;
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        return click(p, id);
    }

    public static boolean click(Player p, int id) {
        ItemStack stack = tool(p);
        if (stack.isEmpty() || !(p instanceof ServerPlayer sp)) return false;
        BuildingToolItem.Settings s = BuildingToolItem.settings(stack);
        if (id >= MODE && id < LOCK) {
            BuildingToolItem.set(stack, s.withMode(id - MODE));
            stack.remove(ToolRegistry.BUILDING_CORNER.get());
            stack.remove(ToolRegistry.BUILDING_CORNER2.get());
        } else if (id >= LOCK && id < LOCK + 3) {
            BuildingToolItem.set(stack, s.withLock(id - LOCK));
        } else if (id == ROTATE) {
            BuildingToolItem.set(stack, s.withRot((s.rot() + 1) % 4));
        } else if (id == MIRROR) {
            BuildingToolItem.set(stack, s.withMirror(!s.mirror()));
        } else if (id == CLEAR_CORNER) {
            stack.remove(ToolRegistry.BUILDING_CORNER.get());
            stack.remove(ToolRegistry.BUILDING_CORNER2.get());
            sp.displayClientMessage(Component.translatable("message.nuclearsq.building_tool.cleared"), true);
        } else if (id == CLEAR_TEMPLATE) {
            BuildingToolItem.clearTemplate(sp, stack);
        } else if (id == KIND) {
            int k = (s.kind() + 1) % BuildingToolItem.KINDS;
            BuildingToolItem.set(stack, s.withKind(k == BuildingToolItem.FREE ? k + 1 : k));
        } else if (id >= SET_KIND && id < SET_KIND + BuildingToolItem.KINDS) {
            BuildingToolItem.set(stack, s.withMode(s.mode() == BuildingToolItem.ERASE || s.mode() == BuildingToolItem.REPLACE ? s.mode() : BuildingToolItem.BUILD)
                    .withKind(id - SET_KIND));
            stack.remove(ToolRegistry.BUILDING_CORNER.get());
        } else if (id == NEXT_BLOCK) {
            BuildingToolItem.set(stack, s.withBlock(BuildingToolItem.nextBlock(sp, s.block())));
        } else if (id == ANIM) {
            BuildingToolItem.set(stack, s.withAnim((s.anim() + 1) % BuildingToolItem.ANIMS));
        } else if (id == ERASE || id == REPLACE) {
            BuildingToolItem.set(stack, s.withMode(id == ERASE ? BuildingToolItem.ERASE : s.mode() == BuildingToolItem.REPLACE ? BuildingToolItem.BUILD : BuildingToolItem.REPLACE));
            stack.remove(ToolRegistry.BUILDING_CORNER.get());
            stack.remove(ToolRegistry.BUILDING_CORNER2.get());
        } else if (id == SOLID) {
            BuildingToolItem.set(stack, s.withSolid(!s.solid()));
        } else if (id == REDO) {
            BuildingJobs.redo(sp);
        } else if (id >= SLOT_LOAD && id < SLOT_LOAD + BuildingToolItem.SLOTS) {
            BuildingToolItem.loadSlot(sp, stack, id - SLOT_LOAD);
        } else if (id >= SLOT_SAVE && id < SLOT_SAVE + BuildingToolItem.SLOTS) {
            BuildingToolItem.saveSlot(sp, stack, id - SLOT_SAVE);
        } else if (id == UNDO) {
            BuildingJobs.undo(sp);
        } else if (id == CLEAR_ANCHOR) {
            BuildingToolItem.clearAnchor(sp, stack);
        } else {
            return false;
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        return !tool(p).isEmpty();
    }
}
