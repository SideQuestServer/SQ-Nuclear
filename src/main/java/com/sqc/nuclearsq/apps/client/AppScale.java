package com.sqc.nuclearsq.apps.client;

import com.mojang.blaze3d.platform.Window;

import net.minecraft.client.Minecraft;

public final class AppScale {
    private AppScale() {}

    public static float of(int w, int h) {
        Window win = Minecraft.getInstance().getWindow();
        int gs = Math.max(1, (int) Math.round(win.getGuiScale()));
        int k = Math.min((win.getWidth() - 24 * gs) / w, (win.getHeight() - 24 * gs) / h);
        k = Math.max(gs, Math.min(k, gs * 2));
        int pc = com.sqc.nuclearsq.NuclearClientConfig.hubScale();
        if (pc == 100) return k / (float) gs;
        float fit = Math.min((win.getWidth() - 24f * gs) / w, (win.getHeight() - 24f * gs) / h) / gs;
        return Math.max(0.5f, Math.min(k / (float) gs * pc / 100f, Math.max(1f, fit)));
    }

    public static int width(float s) {
        return (int) Math.floor(Minecraft.getInstance().getWindow().getGuiScaledWidth() / s);
    }

    public static int height(float s) {
        return (int) Math.floor(Minecraft.getInstance().getWindow().getGuiScaledHeight() / s);
    }
}
