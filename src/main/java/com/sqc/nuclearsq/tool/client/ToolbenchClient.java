package com.sqc.nuclearsq.tool.client;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.tool.ToolRegistry;
import com.sqc.nuclearsq.tool.ToolbenchBlock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ToolbenchClient {
    private ToolbenchClient() {}

    @SubscribeEvent
    public static void onRegisterScreens(RegisterMenuScreensEvent event) {
        event.register(ToolRegistry.MENU.get(), ToolbenchScreen::new);
    }

    @EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
    public static final class Crafting {
        private Crafting() {}

        private static Button button, weapons;

        @SubscribeEvent
        public static void onInit(ScreenEvent.Init.Post event) {
            button = weapons = null;
            if (!(event.getScreen() instanceof CraftingScreen screen)
                    || !(screen.getTitle().getContents() instanceof TranslatableContents text) || !text.getKey().equals(ToolbenchBlock.TITLE)) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            button = Button.builder(Component.translatable("gui.nuclearsq.toolbench.modules"),
                    b -> mc.gameMode.handleInventoryButtonClick(screen.getMenu().containerId, ToolbenchBlock.SWITCH))
                    .bounds(screen.getGuiLeft() + 119, screen.getGuiTop() + 58, 50, 14).build();
            event.addListener(button);
            weapons = Button.builder(Component.translatable("gui.nuclearsq.toolbench.weapons"),
                    b -> mc.gameMode.handleInventoryButtonClick(screen.getMenu().containerId, ToolbenchBlock.TO_WEAPONS))
                    .bounds(screen.getGuiLeft() + 119, screen.getGuiTop() + 14, 50, 14).build();
            event.addListener(weapons);
        }

        @SubscribeEvent
        public static void onRender(ScreenEvent.Render.Pre event) {
            if (button != null && event.getScreen() instanceof CraftingScreen screen) {
                button.setPosition(screen.getGuiLeft() + 119, screen.getGuiTop() + 58);
                weapons.setPosition(screen.getGuiLeft() + 119, screen.getGuiTop() + 14);
            }
        }
    }
}
