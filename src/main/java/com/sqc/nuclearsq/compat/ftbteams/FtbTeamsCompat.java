package com.sqc.nuclearsq.compat.ftbteams;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

import javax.annotation.Nullable;

import net.neoforged.fml.ModList;

public final class FtbTeamsCompat {
    private FtbTeamsCompat() {}

    private static Method api, loaded, manager, same;
    private static boolean failed;
    private static Method forPlayer, teamId, teamOwner, party;
    private static boolean teamFailed;

    public record Party(UUID id, UUID owner) {}

    @Nullable
    public static Party party(UUID player) {
        if (teamFailed || !ModList.get().isLoaded("ftbteams")) return null;
        try {
            if (party == null) {
                Class<?> c = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API");
                Class<?> t = Class.forName("dev.ftb.mods.ftbteams.api.Team");
                api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
                loaded = c.getMethod("isManagerLoaded");
                manager = c.getMethod("getManager");
                forPlayer = Class.forName("dev.ftb.mods.ftbteams.api.TeamManager").getMethod("getTeamForPlayerID", UUID.class);
                teamId = t.getMethod("getId");
                teamOwner = t.getMethod("getOwner");
                party = t.getMethod("isPartyTeam");
            }
            Object o = api.invoke(null);
            if (!(boolean) loaded.invoke(o)) return null;
            Optional<?> team = (Optional<?>) forPlayer.invoke(manager.invoke(o), player);
            if (team.isEmpty() || !(boolean) party.invoke(team.get())) return null;
            return new Party((UUID) teamId.invoke(team.get()), (UUID) teamOwner.invoke(team.get()));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            teamFailed = true;
            return null;
        }
    }

    private static Method name, members, openGui;

    public record Info(UUID id, UUID owner, String name, java.util.Collection<UUID> members) {}

    @Nullable
    @SuppressWarnings("unchecked")
    public static Info info(UUID player) {
        Party p = party(player);
        if (p == null) return null;
        try {
            if (name == null) {
                Class<?> t = Class.forName("dev.ftb.mods.ftbteams.api.Team");
                members = t.getMethod("getMembers");
                name = t.getMethod("getName");
            }
            Object t = ((Optional<?>) forPlayer.invoke(manager.invoke(api.invoke(null)), player)).orElse(null);
            return t == null ? null : new Info(p.id(), p.owner(), ((net.minecraft.network.chat.Component) name.invoke(t)).getString(),
                    java.util.List.copyOf((java.util.Collection<UUID>) members.invoke(t)));
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return null;
        }
    }

    public static void openScreen() {
        try {
            if (openGui == null) openGui = Class.forName("dev.ftb.mods.ftbteams.net.OpenGUIMessage").getMethod("sendToServer");
            openGui.invoke(null);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            com.sqc.nuclearsq.NuclearSQ.LOGGER.warn("FTB Teams screen could not be opened", e);
        }
    }

    public static boolean sameTeam(UUID a, UUID b) {
        if (failed || !ModList.get().isLoaded("ftbteams")) return false;
        try {
            if (same == null) {
                Class<?> c = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI$API");
                api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
                loaded = c.getMethod("isManagerLoaded");
                manager = c.getMethod("getManager");
                same = Class.forName("dev.ftb.mods.ftbteams.api.TeamManager").getMethod("arePlayersInSameTeam", UUID.class, UUID.class);
            }
            Object o = api.invoke(null);
            return (boolean) loaded.invoke(o) && (boolean) same.invoke(manager.invoke(o), a, b);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            failed = true;
            return false;
        }
    }
}
