package com.sqc.nuclearsq.progression.client;

import net.minecraft.client.Minecraft;

public final class ProgressionClient {
    private ProgressionClient() {}

    public static void openPage(String id) {
        Minecraft.getInstance().setScreen(ProgressionScreen.at(id));
    }

    public static void openRbmkChecklist() {
        Minecraft.getInstance().setScreen(new RbmkChecklistScreen());
    }

    public static void open() {
        Minecraft.getInstance().setScreen(new ProgressionScreen());
    }
}
