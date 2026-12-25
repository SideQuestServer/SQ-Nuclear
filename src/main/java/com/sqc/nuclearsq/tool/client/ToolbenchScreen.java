package com.sqc.nuclearsq.tool.client;

import com.sqc.nuclearsq.client.GuiKit;
import com.sqc.nuclearsq.tool.PickaxeUpgrade;
import com.sqc.nuclearsq.tool.SteelPickaxeItem;
import com.sqc.nuclearsq.tool.ToolbenchBlock;
import com.sqc.nuclearsq.tool.ToolbenchMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class ToolbenchScreen extends AbstractContainerScreen<ToolbenchMenu> {
    private static final int TEXT = 0xFF404040, FULL = 0xFF1E7A3C;

    public ToolbenchScreen(ToolbenchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = ToolbenchMenu.INV_Y + 82;
        inventoryLabelY = ToolbenchMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.translatable("gui.nuclearsq.toolbench.craft"),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ToolbenchBlock.SWITCH))
                .bounds(leftPos + 7, topPos + 78, 50, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.nuclearsq.toolbench.weapons"),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ToolbenchBlock.TO_WEAPONS))
                .bounds(leftPos + 7, topPos + 96, 50, 16).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        GuiKit.frame(g, font, leftPos, topPos, imageWidth, imageHeight, title);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x, y = topPos + slot.y;
            g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
            g.fill(x, y, x + 17, y + 17, 0xFFFFFFFF);
            g.fill(x, y, x + 16, y + 16, 0xFF8B8B8B);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, TEXT, false);
        ItemStack tool = menu.tool();
        boolean has = tool.getItem() instanceof SteelPickaxeItem;
        Component hint = Component.translatable("gui.nuclearsq.toolbench.tool");
        g.drawString(font, hint, ToolbenchMenu.TOOL_X + 8 - font.width(hint) / 2, ToolbenchMenu.TOOL_Y - 11, TEXT, false);
        for (PickaxeUpgrade u : PickaxeUpgrade.values()) {
            int level = has ? u.level(tool) : 0;
            Component line = Component.translatable("gui.nuclearsq.toolbench." + u.id).append(has ? " " + level + "/" + u.max : "");
            g.drawString(font, line, ToolbenchMenu.MODULE_X + 22, ToolbenchMenu.MODULE_Y + u.ordinal() * ToolbenchMenu.ROW + 4,
                    has && level >= u.max ? FULL : TEXT, false);
        }
    }
}
