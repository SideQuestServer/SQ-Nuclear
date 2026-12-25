package com.sqc.nuclearsq.apps;

import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.economy.EconomyData;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class AppNotes {
    private AppNotes() {}

    private static volatile MinecraftServer server;

    public static void note(UUID who, Component text) {
        MinecraftServer s = server;
        if (s == null || who == null) return;
        ServerPlayer p = s.getPlayerList().getPlayer(who);
        if (p == null) return;
        p.sendSystemMessage(Component.translatable("message.nuclearsq.app_note.prefix").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" ")).append(text.copy().withStyle(ChatFormatting.YELLOW)));
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.5f, 1.4f);
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        server = event.getServer();
        EconomyData.notifier = AppNotes::note;
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        server = null;
        EconomyData.notifier = (who, text) -> {};
    }
}
