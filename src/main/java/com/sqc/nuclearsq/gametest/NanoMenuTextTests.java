package com.sqc.nuclearsq.gametest;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.nanobot.NanoCanisterMenu;
import com.sqc.nuclearsq.nanobot.NanoTask;
import com.sqc.nuclearsq.nanobot.NanobotRegistry;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class NanoMenuTextTests {
    private NanoMenuTextTests() {}

    private static final String FLOOR = "floor";
    private static final String[] LANGS = {"de_de", "en_us", "es_es", "fr_fr", "hu_hu", "pl_pl", "ru_ru", "uk_ua", "zh_cn"};
    private static final String[] FIXED = {"tab.near", "tab.area", "step.points", "step.ready", "step.copyfirst", "step.near", "range.value", "size.short", "height.tiny", "gadget.abort", "gadget.pick",
            "tip.pick", "tip.task", "tip.radius", "progress", "gadget.undo.long", "gadget.redo.long", "hint.sneak", "start", "recall", "gadget.confirm", "status.speed", "status.port", "port.short.0", "port.short.1"};

    private static JsonObject lang(String l) {
        try (InputStream in = NanoMenuTextTests.class.getResourceAsStream("/assets/" + NuclearSQ.MODID + "/lang/" + l + ".json")) {
            if (in == null) throw new GameTestAssertException("Sprachdatei fehlt: " + l);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new GameTestAssertException("Sprachdatei " + l + " nicht lesbar: " + e.getMessage());
        }
    }

    @GameTest(template = FLOOR, batch = "nanobots_menu_text", timeoutTicks = 20)
    public static void menuTextsInAllLanguages(GameTestHelper h) {
        List<String> keys = new ArrayList<>(List.of(FIXED));
        for (NanoTask t : NanoTask.values()) {
            keys.add("desc." + t.id);
            keys.add(t.gadget() ? "fn." + (t.ordinal() - NanoTask.autoCount()) : "short." + t.id);
        }
        List<String> missing = new ArrayList<>();
        for (String l : LANGS) {
            JsonObject o = lang(l);
            for (String k : keys) {
                String key = "gui.nuclearsq.nanobots." + k;
                if (!o.has(key) || o.get(key).getAsString().isBlank()) missing.add(l + ":" + key);
            }
            String comp = o.get("compendium.tools_nanobots.text").getAsString();
            if (comp.contains("**GADGET**")) missing.add(l + ": Kompendium nennt noch den alten Reiter GADGET");
        }
        if (!missing.isEmpty()) throw new GameTestAssertException("Nanobot-Menue-Texte fehlen: " + missing);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "nanobots_menu_text", timeoutTicks = 20)
    public static void upgradeSlotsInsideRightColumn(GameTestHelper h) {
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("nanobot_test_menu_slots".getBytes()), "nb_menu_slots"));
        p.getInventory().clearContent();
        p.getInventory().items.set(8, new ItemStack(NanobotRegistry.CANISTER.get()));
        NanoCanisterMenu m = new NanoCanisterMenu(1, p.getInventory(), 8);
        p.getInventory().clearContent();
        for (int i = 0; i < NanoCanisterMenu.UP_SLOTS; i++) {
            Slot s = m.slots.get(i);
            if (s.x < 178 || s.x + 16 > 316 || s.y < 174 || s.y + 16 > 198)
                throw new GameTestAssertException("Upgrade-Slot " + i + " liegt ausserhalb des Upgrade-Rahmens: " + s.x + "," + s.y);
        }
        for (int i = NanoCanisterMenu.UP_SLOTS; i < m.slots.size(); i++) {
            Slot s = m.slots.get(i);
            if (s.y < 166 || s.x + 16 > 174) throw new GameTestAssertException("Inventar-Slot " + i + " ragt in die Bedienung: " + s.y);
        }
        h.succeed();
    }
}
