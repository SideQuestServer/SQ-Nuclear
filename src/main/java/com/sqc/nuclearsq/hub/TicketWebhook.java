package com.sqc.nuclearsq.hub;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.sqc.nuclearsq.NuclearSQ;

final class TicketWebhook {
    private TicketWebhook() {}

    private static HttpClient client;

    static void send(TicketData.Ticket t, TicketData.Msg m, boolean isNew) {
        String url = HubConfig.get(HubConfig.WEBHOOK).trim();
        if (!url.startsWith("https://discord.com/api/webhooks/")) return;
        JsonObject o = new JsonObject();
        o.addProperty("content", body(t, m, isNew));
        JsonObject none = new JsonObject();
        none.add("parse", new JsonArray());
        o.add("allowed_mentions", none);
        try {
            HttpRequest r = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(o.toString())).build();
            if (client == null) client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
            client.sendAsync(r, HttpResponse.BodyHandlers.discarding()).whenComplete((res, e) -> {
                if (e != null || res.statusCode() >= 300)
                    NuclearSQ.LOGGER.warn("Ticket {} did not reach Discord ({})", t.id, e != null ? e.getClass().getSimpleName() : res.statusCode());
            });
        } catch (IllegalArgumentException e) {
            NuclearSQ.LOGGER.warn("ticketWebhook is not a valid address");
        }
    }

    static String body(TicketData.Ticket t, TicketData.Msg m, boolean isNew) {
        return String.format("%s **#%04d %s** (%s)\n>>> %s", isNew ? "🎫" : "💬", t.id, escape(t.subject), escape(t.name), escape(m.text()));
    }

    private static String escape(String s) {
        return s.replaceAll("([\\\\*_~`|>\\[\\]<])", "\\\\$1");
    }
}
