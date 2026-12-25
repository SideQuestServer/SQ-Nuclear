package com.sqc.nuclearsq.hub.client;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com.sqc.nuclearsq.NuclearClientConfig;
import com.sqc.nuclearsq.NuclearClientConfig.Performance;

final class SettingsPage {
    private static final int ROW = 38;

    private record Option(String key, BooleanSupplier on, Consumer<Boolean> set) {}

    private static final List<Option> OPTIONS = List.of(
            new Option("inventory", NuclearClientConfig::largeInventory, NuclearClientConfig::setLargeInventory),
            new Option("mobs", NuclearClientConfig::newMobLooks, NuclearClientConfig::setNewMobLooks));

    private SettingsPage() {}

    static void draw(Ui ui, int x, int y, int w) {
        ui.text(Ui.t("settings"), x + 10, y + 59, ui.p.gold());
        ui.right(Ui.t("settings.own"), x + w - 10, y + 59, ui.p.soft());
        for (int i = 0; i < OPTIONS.size(); i++) {
            Option o = OPTIONS.get(i);
            int yy = y + 72 + i * (ROW + 4);
            boolean on = o.on.getAsBoolean();
            ui.box(x + 10, yy, w - 20, ROW, ui.p.edge(), ui.p.card());
            ui.check(x + 18, yy + 7, on, Ui.t("settings." + o.key), () -> o.set.accept(!on));
            ui.fit(Ui.t("settings." + o.key + ".info"), x + 34, yy + 22, w - 54, ui.p.muted());
        }
        int yy = y + 72 + OPTIONS.size() * (ROW + 4);
        ui.box(x + 10, yy, w - 20, ROW, ui.p.edge(), ui.p.card());
        ui.text(Ui.t("settings.perf"), x + 18, yy + 8, ui.p.text());
        ui.fit(Ui.t("settings.perf.info"), x + 18, yy + 22, w - 38, ui.p.muted());
        Performance[] modes = Performance.values();
        for (int i = 0; i < modes.length; i++) {
            Performance m = modes[i];
            ui.button(x + w - 18 - (modes.length - i) * 62, yy + 4, 58, 14, Ui.t("settings.perf." + m.ordinal()), ui.p.gold(), NuclearClientConfig.performance() == m, true, () -> NuclearClientConfig.setPerformance(m));
        }
    }
}
