package com.sqc.nuclearsq.hub;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class HubConfig {
    private HubConfig() {}

    private static final String DISCORD_LINK = "https://discord.gg/9DUcANyAvV";
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.ConfigValue<String> SERVER_NAME = BUILDER
            .comment("Name at the top of the Tab menu if the server has no MOTD.")
            .define("serverName", "SQ-Nuclear Server");
    public static final ModConfigSpec.ConfigValue<String> ISSUE_TRACKER = BUILDER
            .comment("Link behind 'Report bug' and 'Issue tracker'. Must start with https://")
            .define("issueTracker", DISCORD_LINK);
    public static final ModConfigSpec.ConfigValue<String> DISCORD = BUILDER
            .comment("Discord invite on the server page. Empty = button off.")
            .define("discord", DISCORD_LINK);
    public static final ModConfigSpec.ConfigValue<String> WEBSITE = BUILDER
            .comment("Website on the server page. Empty = button off.")
            .define("website", "");
    public static final ModConfigSpec.ConfigValue<String> WEBHOOK = BUILDER
            .comment("Discord webhook that receives new tickets and player answers. Empty = off.",
                    "Keep this address secret, everyone who knows it can post in the channel. It is never sent to players.")
            .define("ticketWebhook", "");

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static String get(ModConfigSpec.ConfigValue<String> v) {
        return SPEC.isLoaded() ? v.get() : v.getDefault();
    }

    public static String link(ModConfigSpec.ConfigValue<String> v) {
        String s = get(v).trim();
        return s.startsWith("https://") ? s : "";
    }
}
