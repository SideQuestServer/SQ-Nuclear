package com.sqc.nuclearsq;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class NuclearClientConfig {
    private NuclearClientConfig() {}

    public enum TerminalStyle { CRT, MODERN, LAB, CONTROL_ROOM, CHERENKOV, WARNING, PINK, SCIFI, SIGNAL }

    public enum NanobotLook { DARK, CHROME }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.EnumValue<TerminalStyle> TERMINAL_STYLE = BUILDER
            .comment("Skin of all machine terminals: MODERN (dark), LAB (white), CONTROL_ROOM (beige), CRT (green tube monitor), CHERENKOV (blue), WARNING (yellow), PINK, SCIFI (neon) or SIGNAL (black and yellow).",
                    "Can also be switched in game with the skin button at the top right of every terminal.")
            .defineEnum("terminalStyle", TerminalStyle.MODERN);

    public static final ModConfigSpec.EnumValue<NanobotLook> NANOBOT_LOOK = BUILDER
            .comment("Look of the nano bot spiders: DARK (matte dark body, fine bristles, glints) or CHROME (polished metal).",
                    "Eyes and the back LED glow in both.")
            .defineEnum("nanobotLook", NanobotLook.DARK);

    public static final ModConfigSpec.BooleanValue DEBUG_BOT = BUILDER
            .comment("Debug: once a second write position, surface, light, visibility and render path of every nano bot to the log (for hunting invisible bots).")
            .define("debugBot", false);

    public static final ModConfigSpec.BooleanValue DEBUG_BOT_BOX = BUILDER
            .comment("Debug: draw the collision box of every nano bot as a red frame (for testing wall and block collisions).")
            .define("debugBotBox", false);

    public static final ModConfigSpec.IntValue VIEW_DISTANCE = BUILDER
            .comment("How far (in blocks) machines, fuel rods, and the Cherenkov glow are drawn.",
                    "Never less than the game's own render distance.")
            .defineInRange("viewDistance", 512, 64, 2048);

    public static final ModConfigSpec.IntValue GLOW_DISTANCE = BUILDER
            .comment("How far (in blocks) the reactor effects are drawn: Cherenkov glow, fuel rod glow, glowing machine parts.",
                    "Lower values give more FPS near big reactors.")
            .defineInRange("glowDistance", 96, 16, 512);

    public enum Performance {
        LOW(0.4), MID(0.7), HIGH(1);

        final double detail;

        Performance(double detail) {
            this.detail = detail;
        }
    }

    public static final ModConfigSpec.EnumValue<Performance> PERFORMANCE = BUILDER
            .comment("Level of detail: HIGH = everything. MID and LOW draw screens, moving parts, glow and mobs in full detail only at shorter distances",
                    "and throw fewer rocks in explosions. Also switched in game in the settings of the server menu.")
            .defineEnum("performanceMode", Performance.HIGH);

    public static final ModConfigSpec.BooleanValue OCCLUSION_CULLING = BUILDER
            .comment("Skip drawing machines, fuel rods and wires that are completely hidden behind solid blocks",
                    "(e.g. while standing inside a closed room). Turn off if something flickers away wrongly.")
            .define("occlusionCulling", true);

    public static final ModConfigSpec.BooleanValue NEW_MOB_LOOKS = BUILDER
            .comment("Draw all vanilla mobs with the models of this mod. Off = vanilla look. Also switched in game in the settings of the server menu.")
            .define("newMobLooks", true);

    public static final ModConfigSpec.BooleanValue BAKED_MACHINES = BUILDER
            .comment("Draw big static machines (cooling towers, fusion reactor, containment) from a pre-built vertex buffer",
                    "instead of recomputing every cube each frame. Off by default; much faster when on, turn off again if a machine looks wrong.")
            .define("bakedMachineBuffers", false);

    public static final ModConfigSpec.BooleanValue CHUNK_BAKING = BUILDER
            .comment("Put the static parts of simple machines (batteries, solar field and most other machines) into the world's chunk meshes instead of drawing",
                    "them every frame. Costs almost nothing per frame, also with shader packs. Turn off if such a machine looks wrong",
                    "(in game: /nsqperf chunk).")
            .define("chunkBaking", true);

    public static final ModConfigSpec.IntValue SHADOW_DISTANCE = BUILDER
            .comment("With a shader pack (Iris): big baked machines further away than this (in blocks) cast no shadow.",
                    "Lower values give more FPS. Has no effect without a shader pack.")
            .defineInRange("bakedShadowDistance", 64, 0, 512);

    public static final ModConfigSpec.BooleanValue MACHINE_SHADOWS = BUILDER
            .comment("With a shader pack (Iris): let big machines, monitors, consoles and fuel rods cast shadows.",
                    "Off by default: their shadows look blotchy (cooling towers, turbine, containment).")
            .define("machineShadows", false);

    static {
        BUILDER.push("compendium");
    }

    public static final ModConfigSpec.BooleanValue COMPENDIUM_NEW_LAYOUT = BUILDER
            .comment("New compendium layout: tabs with text, examples in the guide tab, machine pages with a short box,",
                    "collapsible sections, ports and a calculator link. false = previous layout.")
            .define("newLayout", true);

    public static final ModConfigSpec.IntValue COMPENDIUM_SCALE = BUILDER
            .comment("Size of the compendium in percent (75, 100, 125 or 150). Also switched in game (- and + in the logo).")
            .defineInRange("scale", 100, 75, 150);

    public static final ModConfigSpec.BooleanValue COMPENDIUM_GUIDE_RBMK = BUILDER
            .comment("Guided Start: true = show the RBMK path, false = show the PWR path. Also switched in game.")
            .define("guideRbmk", false);

    public static final ModConfigSpec.BooleanValue COMPENDIUM_SCOPE_PLAYED = BUILDER
            .comment("The build-up of the \"All Items\" compendium page has been watched once (set automatically).",
                    "It then only plays again with \"Build again\".")
            .define("allItemsPlayed", false);

    public static final ModConfigSpec.ConfigValue<String> COMPENDIUM_LAST = BUILDER
            .comment("Last viewed compendium page (set automatically when the compendium is closed).")
            .define("lastPage", "");

    static {
        BUILDER.pop();
        BUILDER.push("menu");
    }

    public static final ModConfigSpec.BooleanValue LOADING_PICTURES = BUILDER
            .comment("Show the SQ-Nuclear pictures on the start loading screen, the world loading screens and as menu background.",
                    "false = the normal Minecraft and NeoForge screens are shown and the pictures are not loaded.")
            .define("loadingPictures", true);

    static {
        BUILDER.pop();
        BUILDER.push("effects");
    }

    public static final ModConfigSpec.BooleanValue RED_SKY = BUILDER
            .comment("The sky turns red after a nuclear explosion.")
            .define("redSky", true);

    public static final ModConfigSpec.DoubleValue SCREEN_SHAKE = BUILDER
            .comment("Strength of the screen shake (0 = off).")
            .defineInRange("screenShake", 1.0, 0.0, 3.0);

    public static final ModConfigSpec.IntValue DEBRIS = BUILDER
            .comment("Maximum number of flying rocks at the same time (0 = off).")
            .defineInRange("maxRocks", 1200, 0, 2000);

    static {
        BUILDER.pop();
        BUILDER.push("sky");
    }

    public static final ModConfigSpec.BooleanValue REAL_STARS = BUILDER
            .comment("Night sky with the real stars, the Milky Way and the Moon, turned to today's date. false = vanilla stars and moon.",
                    "With the Bliss shader pack, reload the shaders after changing this.")
            .define("realStars", true);

    public static final ModConfigSpec.BooleanValue CLEAR_NIGHTS = BUILDER
            .comment("Bliss shader pack: the clouds differ from night to night, many nights are clear. false = clouds as in Bliss. Needs realStars.",
                    "Reload the shaders after changing this.")
            .define("clearNights", true);

    public static final ModConfigSpec.IntValue STAR_LATITUDE = BUILDER
            .comment("Latitude the night sky is seen from (90 = north pole, 50 = central Europe, 0 = equator, -90 = south pole).")
            .defineInRange("starLatitude", 50, -90, 90);

    static {
        BUILDER.pop();
        BUILDER.push("buildingTool");
    }

    public static final ModConfigSpec.IntValue BUILDING_PREVIEW = BUILDER
            .comment("Most blocks the Building Tool preview draws one by one. Larger shapes only show their outline. Lower values give more FPS.")
            .defineInRange("previewBlocks", 2048, 64, 32768);

    static {
        BUILDER.pop();
        BUILDER.push("menus");
    }

    public static final ModConfigSpec.BooleanValue TAB_MENU = BUILDER
            .comment("The player list key (Tab) opens and closes the server menu instead of showing the vanilla player list.")
            .define("tabMenu", true);

    public static final ModConfigSpec.IntValue HUB_SCALE = BUILDER
            .comment("Size of the server menu and the ticket window in percent. Also switched in game with - and +.")
            .defineInRange("menuScale", 100, 75, 150);

    public static final ModConfigSpec.BooleanValue SKINS = BUILDER
            .comment("Use the skins (see terminalStyle) in all windows of this mod, the large inventory included. false = plain Minecraft grey, no skin buttons.",
                    "For the vanilla inventory window set largeInventory to false.")
            .define("skins", true);

    public static final ModConfigSpec.BooleanValue LARGE_INVENTORY = BUILDER
            .comment("Use the large inventory window instead of the vanilla one. false = vanilla inventory.")
            .define("largeInventory", true);

    public static final ModConfigSpec.IntValue INVENTORY_SCALE = BUILDER
            .comment("Size of the large inventory in percent. Also switched in game with - and +.")
            .defineInRange("inventoryScale", 100, 75, 150);

    public static final ModConfigSpec.BooleanValue NOTES_OPEN = BUILDER
            .comment("Notes in the ticket window are unfolded.")
            .define("notesOpen", true);

    public static final ModConfigSpec.ConfigValue<String> NEWS_READ = BUILDER
            .comment("Last news read in the server menu (set automatically).")
            .define("newsRead", "");

    static {
        BUILDER.pop();
        BUILDER.push("jetpack");
    }

    public static final ModConfigSpec.IntValue JETPACK_CLIMB = BUILDER
            .comment("How the jetpack reacts when climbing, sinking, hovering and braking: 0 = soft, 50 = normal, 100 = direct. Also set in game in the jetpack window.")
            .defineInRange("climb", 50, 0, 100);

    public static final ModConfigSpec.IntValue JETPACK_STEER = BUILDER
            .comment("How the jetpack speed boost follows the direction keys: 0 = soft, 50 = normal, 100 = direct. Also set in game in the jetpack window.")
            .defineInRange("steer", 50, 0, 100);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static boolean skins() { return read(SKINS); }

    public static TerminalStyle style() {
        if (!skins()) return TerminalStyle.MODERN;
        try {
            return TERMINAL_STYLE.get();
        } catch (IllegalStateException e) {
            return TerminalStyle.CRT;
        }
    }

    public static boolean modern() {
        return style() != TerminalStyle.CRT;
    }

    public static int viewDistance() {
        int v;
        try {
            v = VIEW_DISTANCE.get();
        } catch (IllegalStateException e) {
            v = 512;
        }
        return Math.max(v, net.minecraft.client.Minecraft.getInstance().options.getEffectiveRenderDistance() * 16);
    }

    private static Boolean chunkBakingNow;

    public static void setChunkBakingNow(boolean on) { chunkBakingNow = on; }

    public static boolean chunkBaking() {
        if (chunkBakingNow != null) return chunkBakingNow;
        try {
            return CHUNK_BAKING.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean occlusionCulling() {
        try {
            return OCCLUSION_CULLING.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static int buildingPreview() {
        try {
            return BUILDING_PREVIEW.get();
        } catch (IllegalStateException e) {
            return 2048;
        }
    }

    public static int glowDistance() {
        return (int) (read(GLOW_DISTANCE) * detail());
    }

    public static boolean bakedMachines() {
        try {
            return BAKED_MACHINES.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static void setBakedMachines(boolean on) { saveFlag(BAKED_MACHINES, on); }

    public static boolean noShadow() {
        boolean on;
        try {
            on = MACHINE_SHADOWS.get();
        } catch (IllegalStateException e) {
            on = false;
        }
        return !on && com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass();
    }

    public static int shadowDistance() {
        try {
            return SHADOW_DISTANCE.get();
        } catch (IllegalStateException e) {
            return 64;
        }
    }

    public static final int[] GLOW_STEPS = {16, 48, 96};

    public static double cameraDistSq(net.minecraft.core.BlockPos pos) {
        return com.sqc.nuclearsq.client.OcclusionCull.cameraDistSq(pos);
    }

    public static boolean inGlowRange(net.minecraft.core.BlockPos pos) {
        if (com.sqc.nuclearsq.compat.iris.IrisCompat.shadowPass()) return false;
        double d = glowDistance();
        return cameraDistSq(pos) <= d * d;
    }

    public static boolean loadingPictures() {
        try {
            return LOADING_PICTURES.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean compendiumNewLayout() {
        try {
            return COMPENDIUM_NEW_LAYOUT.get();
        } catch (IllegalStateException e) {
            return true;
        }
    }

    public static boolean compendiumScopePlayed() {
        try {
            return COMPENDIUM_SCOPE_PLAYED.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static void setCompendiumScopePlayed() { saveFlag(COMPENDIUM_SCOPE_PLAYED, true); }

    public static boolean guideRbmk() {
        try {
            return COMPENDIUM_GUIDE_RBMK.get();
        } catch (IllegalStateException e) {
            return false;
        }
    }

    public static void setGuideRbmk(boolean on) { saveFlag(COMPENDIUM_GUIDE_RBMK, on); }

    public static int compendiumScale() {
        try {
            return COMPENDIUM_SCALE.get();
        } catch (IllegalStateException e) {
            return 100;
        }
    }

    public static void setCompendiumScale(int percent) {
        try {
            COMPENDIUM_SCALE.set(percent);
            COMPENDIUM_SCALE.save();
        } catch (IllegalStateException e) {
            NuclearSQ.LOGGER.warn("NuclearSQ: compendium setting could not be saved ({})", e.getMessage());
        }
    }

    public static String compendiumLast() {
        try {
            return COMPENDIUM_LAST.get();
        } catch (IllegalStateException e) {
            return "";
        }
    }

    public static void setCompendiumLast(String id) {
        try {
            if (id.equals(COMPENDIUM_LAST.get())) return;
            COMPENDIUM_LAST.set(id);
            COMPENDIUM_LAST.save();
        } catch (IllegalStateException e) {
            NuclearSQ.LOGGER.warn("NuclearSQ: compendium page could not be saved ({})", e.getMessage());
        }
    }

    private static <T> T read(ModConfigSpec.ConfigValue<T> v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    private static void step(ModConfigSpec.IntValue v, int dir) {
        v.set(Math.max(75, Math.min(150, read(v) + dir * 25)));
        v.save();
    }

    public static boolean tabMenu() { return read(TAB_MENU); }

    public static boolean realStars() { return read(REAL_STARS); }

    public static boolean clearNights() { return read(CLEAR_NIGHTS); }

    public static int starLatitude() { return read(STAR_LATITUDE); }

    public static int hubScale() { return read(HUB_SCALE); }

    public static void stepHubScale(int dir) { step(HUB_SCALE, dir); }

    public static Performance performance() { return read(PERFORMANCE); }

    public static void setPerformance(Performance p) {
        if (!SPEC.isLoaded()) return;
        PERFORMANCE.set(p);
        PERFORMANCE.save();
    }

    public static double detail() { return performance().detail; }

    public static double detailSq(double blocks) {
        double d = blocks * detail();
        return d * d;
    }

    public static boolean newMobLooks() { return read(NEW_MOB_LOOKS); }

    public static void setNewMobLooks(boolean on) { saveFlag(NEW_MOB_LOOKS, on); }

    public static boolean largeInventory() { return read(LARGE_INVENTORY); }

    public static void setLargeInventory(boolean on) { saveFlag(LARGE_INVENTORY, on); }

    public static int inventoryScale() { return read(INVENTORY_SCALE); }

    public static void stepInventoryScale(int dir) { step(INVENTORY_SCALE, dir); }

    public static int jetpackClimb() { return read(JETPACK_CLIMB); }

    public static int jetpackSteer() { return read(JETPACK_STEER); }

    public static void setJetpack(int climb, int steer) {
        if (!SPEC.isLoaded()) return;
        JETPACK_CLIMB.set(climb);
        JETPACK_STEER.set(steer);
        SPEC.save();
    }

    public static String newsRead() { return read(NEWS_READ); }

    public static void setNewsRead(String id) {
        if (!SPEC.isLoaded()) return;
        NEWS_READ.set(id);
        NEWS_READ.save();
    }

    public static boolean notesOpen() { return read(NOTES_OPEN); }

    public static void setNotesOpen(boolean on) { saveFlag(NOTES_OPEN, on); }

    private static void saveFlag(ModConfigSpec.BooleanValue v, boolean on) {
        try {
            v.set(on);
            v.save();
        } catch (IllegalStateException e) {
            NuclearSQ.LOGGER.warn("NuclearSQ: compendium setting could not be saved ({})", e.getMessage());
        }
    }

    public static void setStyle(TerminalStyle style) {
        try {
            TERMINAL_STYLE.set(style);
            TERMINAL_STYLE.save();
        } catch (IllegalStateException e) {
            NuclearSQ.LOGGER.warn("NuclearSQ: terminal style could not be saved ({})", e.getMessage());
        }
    }
}
