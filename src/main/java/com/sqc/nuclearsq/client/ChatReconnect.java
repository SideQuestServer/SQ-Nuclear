package com.sqc.nuclearsq.client;

import java.util.Set;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class ChatReconnect {
    private ChatReconnect() {}

    private static final String COMMAND = "nsqreconnect";
    private static final Set<String> BROKEN = Set.of("chat.disabled.chain_broken", "chat.disabled.invalid_signature",
            "chat.disabled.out_of_order_chat", "chat.disabled.expiredProfileKey", "chat.disabled.missingProfileKey");

    @SubscribeEvent
    public static void onMessage(ClientChatReceivedEvent.System e) {
        if (e.isOverlay() || server() == null || !(e.getMessage().getContents() instanceof TranslatableContents t) || !BROKEN.contains(t.getKey())) return;
        e.setMessage(Component.empty().append(e.getMessage()).append(" ").append(Component.translatable("message.nuclearsq.chat.reconnect")
                .withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/" + COMMAND))
                        .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("message.nuclearsq.chat.reconnect.tip"))))));
    }

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent e) {
        e.getDispatcher().register(Commands.literal(COMMAND).executes(c -> {
            Minecraft mc = Minecraft.getInstance();
            mc.tell(() -> reconnect(mc));
            return 1;
        }));
    }

    private static ServerData server() {
        Minecraft mc = Minecraft.getInstance();
        ServerData data = mc.getCurrentServer();
        return mc.isLocalServer() || data == null || data.isRealm() ? null : data;
    }

    private static void reconnect(Minecraft mc) {
        ServerData data = server();
        if (data == null || mc.level == null) return;
        mc.level.disconnect();
        ConnectScreen.startConnecting(new JoinMultiplayerScreen(new TitleScreen()), mc, ServerAddress.parseString(data.ip), data, false, null);
    }
}
