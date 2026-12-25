package com.sqc.nuclearsq.weapon.client;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.joml.Quaternionf;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.sqc.nuclearsq.client.GuiKit;
import com.sqc.nuclearsq.tool.ToolbenchBlock;
import com.sqc.nuclearsq.weapon.Cost;
import com.sqc.nuclearsq.weapon.Handle;
import com.sqc.nuclearsq.weapon.Head;
import com.sqc.nuclearsq.weapon.WeaponBenchMenu;
import com.sqc.nuclearsq.weapon.WeaponPart;
import com.sqc.nuclearsq.weapon.WeaponParts;

import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class WeaponBenchScreen extends AbstractContainerScreen<WeaponBenchMenu> {
    private static final int TEXT = 0xFF404040, GOOD = 0xFF1E7A3C, BAD = 0xFFA82A1E, CELL = 19, LEFT = 8, ROWS = 20, ROW = 22, LABEL = 44, VIEW_X = 170, VIEW_W = 88, VIEW_H = 86, COST_Y = 112;
    private static final String[] KINDS = {"handle", "head", "binding", "extra"}, STATS = {"damage", "speed", "reach", "durability"};

    private static final Quaternionf ICON_TURN = new Quaternionf().rotationY(0.5f);
    private static final Map<WeaponPart, float[]> FITTED = new HashMap<>();

    private Button build;

    public WeaponBenchScreen(WeaponBenchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 266;
        imageHeight = WeaponBenchMenu.INV_Y + 82;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.translatable("gui.nuclearsq.toolbench.craft"), b -> press(ToolbenchBlock.SWITCH))
                .bounds(leftPos + VIEW_X - 14, topPos + 3, 50, 14).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.nuclearsq.toolbench.modules"), b -> press(ToolbenchBlock.TO_MODULES))
                .bounds(leftPos + VIEW_X + 38, topPos + 3, 50, 14).build());
        build = addRenderableWidget(Button.builder(Component.translatable("gui.nuclearsq.weapon.build"), b -> press(WeaponBenchMenu.BUILD))
                .bounds(leftPos + VIEW_X + 24, topPos + COST_Y, 64, 18).build());
    }

    private void press(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        build.active = menu.affordable();
    }

    private int option(double x, double y) {
        int row = (int) Math.floor((y - topPos - ROWS) / ROW), column = (int) Math.floor((x - leftPos - LABEL) / (CELL - 4.0));
        if (row < 0 || row > 3 || (y - topPos - ROWS) % ROW >= CELL || column < 0 || column >= WeaponParts.options(row).length) return -1;
        return row << 4 | column;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        int o = option(x, y);
        if (o < 0 || button != 0) return super.mouseClicked(x, y, button);
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        menu.clickMenuButton(minecraft.player, WeaponBenchMenu.pick(o >> 4, o & 15));
        press(WeaponBenchMenu.pick(o >> 4, o & 15));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);
        renderTooltip(g, mouseX, mouseY);
        int o = option(mouseX, mouseY);
        if (o >= 0) g.renderComponentTooltip(font, about(WeaponParts.options(o >> 4)[o & 15]), mouseX, mouseY);
        int x = leftPos + LEFT;
        for (Cost c : menu.parts().costs()) {
            if (mouseX >= x && mouseX < x + 26 && mouseY >= topPos + COST_Y && mouseY < topPos + COST_Y + 18) g.renderTooltip(font, c.icon(), mouseX, mouseY);
            x += width(c);
        }
    }

    private static int width(Cost c) {
        return c.count() < 10 ? 28 : 34;
    }

    private static List<Component> about(WeaponPart part) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(part.key()));
        for (Cost c : part.costs()) lines.add(Component.literal(c.count() + "\u00d7 ").append(c.icon().getHoverName()).withStyle(ChatFormatting.GRAY));
        int[] v = {part.damage(), part.speed(), part.reach(), part.durability()};
        for (int k = 0; k < 4; k++) {
            if (v[k] != 0) lines.add(Component.translatable("gui.nuclearsq.weapon." + STATS[k]).append(v[k] > 0 ? " +" + v[k] : " " + v[k]).withStyle(v[k] > 0 ? ChatFormatting.DARK_GREEN : ChatFormatting.RED));
        }
        if (part instanceof Head || part instanceof com.sqc.nuclearsq.weapon.Extra && part.costs().length > 0) lines.add(Component.translatable(part.key() + ".effect").withStyle(ChatFormatting.BLUE));
        if (part instanceof Head head) lines.add(com.sqc.nuclearsq.weapon.WeaponItem.skill(head));
        return lines;
    }

    @Override
    protected void renderBg(GuiGraphics g, float partial, int mouseX, int mouseY) {
        GuiKit.frame(g, font, leftPos, topPos, imageWidth, imageHeight, title);
        for (Slot slot : menu.slots) box(g, leftPos + slot.x, topPos + slot.y, 16, 0xFF8B8B8B);
        WeaponParts now = menu.parts();
        int over = option(mouseX, mouseY), step = CELL - 4;
        for (int k = 0; k < 4; k++) {
            WeaponPart[] all = WeaponParts.options(k);
            int y = topPos + ROWS + k * ROW;
            for (int i = 0; i < all.length; i++) {
                int x = leftPos + LABEL + i * step;
                boolean on = now.part(k) == all[i];
                g.fill(x, y, x + step - 1, y + CELL, on ? 0xFFFFFFFF : 0xFF555555);
                g.fill(x + 1, y + 1, x + step - 2, y + CELL - 1, on ? 0xFF3F6B4A : over == (k << 4 | i) ? 0xFF9A9A9A : 0xFF7A7A7A);
                icon(g, all[i], x, y);
            }
        }
        int vx = leftPos + VIEW_X, vy = topPos + ROWS;
        g.fill(vx - 1, vy - 1, vx + VIEW_W + 1, vy + VIEW_H + 1, 0xFF373737);
        g.fill(vx, vy, vx + VIEW_W, vy + VIEW_H, 0xFF23261F);
        g.enableScissor(vx, vy, vx + VIEW_W, vy + VIEW_H);
        g.flush();
        PoseStack ps = g.pose();
        ps.pushPose();
        ps.translate(vx + VIEW_W / 2f, vy + 33, 150);
        ps.scale(62, -62, 62);
        Lighting.setupFor3DItems();
        WeaponRenderer.fit(now, ps, g.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.12f,
                new Quaternionf().rotationZ(-0.785f).rotateY(Util.getMillis() % 9000 / 9000f * 6.2832f));
        g.flush();
        ps.popPose();
        int[] v = {now.damage(), now.speed(), now.reach(), now.durability()};
        ps.pushPose();
        ps.translate(0, 0, 250);
        for (int k = 0; k < 4; k++) {
            int x = vx + 3 + k % 2 * 43, y = vy + VIEW_H - 18 + k / 2 * 9;
            g.fill(x, y + 6, x + 38, y + 8, 0xFF111111);
            g.fill(x, y + 6, x + 38 * v[k] / 10, y + 8, 0xFFF0653A);
            ps.pushPose();
            ps.translate(x, y, 0);
            ps.scale(0.6f, 0.6f, 1);
            g.drawString(font, Component.translatable("gui.nuclearsq.weapon." + STATS[k]), 0, 0, 0xFFE8E6DA, false);
            ps.popPose();
        }
        ps.popPose();
        g.disableScissor();
    }

    private void icon(GuiGraphics g, WeaponPart part, int x, int y) {
        if (!(part instanceof Handle) && !(part instanceof Head)) {
            if (part.costs().length == 0) {
                GuiKit.line(g, x + 4, y + 6, x + 9, y + 11, 0xFF303030);
                GuiKit.line(g, x + 4, y + 11, x + 9, y + 6, 0xFF303030);
                return;
            }
            PoseStack ps = g.pose();
            ps.pushPose();
            ps.translate(x + 1, y + 3.5f, 0);
            ps.scale(0.75f, 0.75f, 0.75f);
            g.renderItem(part.costs()[part.costs().length - 1].icon().copyWithCount(1), 0, 0);
            ps.popPose();
            return;
        }
        g.flush();
        PoseStack ps = g.pose();
        ps.pushPose();
        float[] b = FITTED.computeIfAbsent(part, k -> WeaponMesh.bounds(k, ICON_TURN));
        float s = Math.min(1.1f, Math.min(11 / (b[2] - b[0]), 16 / (b[3] - b[1])));
        ps.translate(x + 7, y + 9.5f, 100);
        ps.scale(s, -s, s);
        ps.translate(-(b[0] + b[2]) / 2, -(b[1] + b[3]) / 2, 0);
        ps.mulPose(ICON_TURN);
        Lighting.setupFor3DItems();
        WeaponMesh.part(part, ps, g.bufferSource(), LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        g.flush();
        ps.popPose();
    }

    private static void box(GuiGraphics g, int x, int y, int size, int fill) {
        g.fill(x - 1, y - 1, x + size + 1, y + size + 1, 0xFF373737);
        g.fill(x, y, x + size + 1, y + size + 1, 0xFFFFFFFF);
        g.fill(x, y, x + size, y + size, fill);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        for (int k = 0; k < 4; k++) g.drawString(font, Component.translatable("gui.nuclearsq.weapon." + KINDS[k]), LEFT, ROWS + k * ROW + 6, TEXT, false);
        boolean free = minecraft.player.getAbilities().instabuild;
        int x = LEFT;
        for (Cost c : menu.parts().costs()) {
            ItemStack icon = c.icon();
            g.renderItem(icon, x, COST_Y + 1);
            g.drawString(font, "\u00d7" + c.count(), x + 16, COST_Y + 9, free || menu.stock(c) >= c.count() ? GOOD : BAD, false);
            x += width(c);
        }
    }
}
