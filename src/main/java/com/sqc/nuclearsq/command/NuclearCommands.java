package com.sqc.nuclearsq.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.radiation.RadiationDebug;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class NuclearCommands {
    private NuclearCommands() {}

    public static final int PERMISSION = 2;

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal(NuclearSQ.MODID)
                .requires(s -> s.hasPermission(PERMISSION))
                .then(Commands.literal("debug")
                        .then(Commands.literal("radiation")
                                .executes(c -> radiation(c.getSource(), null))
                                .then(Commands.literal("on").executes(c -> radiation(c.getSource(), true)))
                                .then(Commands.literal("off").executes(c -> radiation(c.getSource(), false)))))
                .then(Commands.literal("radiation")
                        .then(Commands.literal("clear")
                                .then(Commands.argument("radius", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 1024))
                                        .executes(c -> clear(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "radius")))))
                        .then(Commands.literal("info").executes(c -> radiationInfo(c.getSource()))))
                .then(Commands.literal("zombies")
                        .then(Commands.literal("clear")
                                .then(Commands.argument("radius", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 1024))
                                        .executes(c -> zombiesClear(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "radius")))))
                        .then(Commands.literal("horde")
                                .then(Commands.argument("count", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 64))
                                        .executes(c -> zombiesHorde(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "count")))))
                        .then(Commands.literal("spawn")
                                .executes(c -> zombiesSpawn(c.getSource(), null))
                                .then(Commands.literal("on").executes(c -> zombiesSpawn(c.getSource(), true)))
                                .then(Commands.literal("off").executes(c -> zombiesSpawn(c.getSource(), false)))))
                .then(Commands.literal("account")
                        .then(Commands.literal("reset")
                                .then(Commands.argument("player", net.minecraft.commands.arguments.GameProfileArgument.gameProfile())
                                        .executes(c -> accountReset(c.getSource(),
                                                net.minecraft.commands.arguments.GameProfileArgument.getGameProfiles(c, "player"))))))
                .then(Commands.literal("bank")
                        .then(Commands.literal("info")
                                .then(Commands.argument("player", net.minecraft.commands.arguments.GameProfileArgument.gameProfile())
                                        .executes(c -> bankInfo(c.getSource(),
                                                net.minecraft.commands.arguments.GameProfileArgument.getGameProfiles(c, "player")))))
                        .then(Commands.literal("give")
                                .then(Commands.argument("player", net.minecraft.commands.arguments.GameProfileArgument.gameProfile())
                                        .then(Commands.argument("amount", com.mojang.brigadier.arguments.LongArgumentType.longArg(1, 1_000_000_000L))
                                                .executes(c -> bankMove(c.getSource(),
                                                        net.minecraft.commands.arguments.GameProfileArgument.getGameProfiles(c, "player"),
                                                        com.mojang.brigadier.arguments.LongArgumentType.getLong(c, "amount"))))))
                        .then(Commands.literal("take")
                                .then(Commands.argument("player", net.minecraft.commands.arguments.GameProfileArgument.gameProfile())
                                        .then(Commands.argument("amount", com.mojang.brigadier.arguments.LongArgumentType.longArg(1, 1_000_000_000L))
                                                .executes(c -> bankMove(c.getSource(),
                                                        net.minecraft.commands.arguments.GameProfileArgument.getGameProfiles(c, "player"),
                                                        -com.mojang.brigadier.arguments.LongArgumentType.getLong(c, "amount"))))))
                        .then(Commands.literal("audit")
                                .executes(c -> bankAudit(c.getSource()))))
                .then(Commands.literal("games")
                        .then(gamesModes(Commands.literal("tp"), (src, m) -> gamesTp(src, m)))
                        .then(Commands.literal("spawn")
                                .then(gamesSides(Commands.argument("side", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 2)))))
                        .then(gamesModes(Commands.literal("reset"), (src, m) -> gamesReset(src, m))))
                .then(loops(Commands.literal("testbuild"))));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> loops(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> node) {
        for (String name : com.sqc.nuclearsq.machine.big.LoopTestBuild.NAMES) {
            node = node.then(Commands.literal(name).executes(c -> loop(c.getSource(), name)));
        }
        return node;
    }

    private interface GamesCmd {
        int run(CommandSourceStack src, int mode) throws com.mojang.brigadier.exceptions.CommandSyntaxException;
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> gamesModes(
            com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> node, GamesCmd cmd) {
        node = node.executes(c -> cmd.run(c.getSource(), 0));
        for (int m = 0; m < com.sqc.nuclearsq.games.GamesArena.MODES; m++) {
            int mode = m;
            node = node.then(Commands.literal(com.sqc.nuclearsq.games.GamesArena.IDS[m]).executes(c -> cmd.run(c.getSource(), mode)));
        }
        return node;
    }

    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> gamesSides(
            com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Integer> node) {
        node = node.executes(c -> gamesSpawn(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "side"), -1));
        for (int m = 0; m < com.sqc.nuclearsq.games.GamesArena.MODES; m++) {
            int mode = m;
            node = node.then(Commands.literal(com.sqc.nuclearsq.games.GamesArena.IDS[m])
                    .executes(c -> gamesSpawn(c.getSource(), com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "side"), mode)));
        }
        return node;
    }

    private static int gamesTp(CommandSourceStack src, int mode) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        var g = com.sqc.nuclearsq.games.Games.get(src.getServer());
        var l = g.arena(src.getServer(), mode);
        if (l == null) {
            src.sendFailure(Component.translatable("commands.nuclearsq.games.none"));
            return 0;
        }
        if (g.inDuel(p.getUUID())) {
            src.sendFailure(Component.translatable("commands.nuclearsq.games.busy"));
            return 0;
        }
        p.teleportTo(l, com.sqc.nuclearsq.games.GamesArena.ox(mode) + 0.5, com.sqc.nuclearsq.games.GamesArena.FLOOR + 1, 0.5, p.getYRot(), p.getXRot());
        src.sendSuccess(() -> Component.translatable("commands.nuclearsq.games.tp"), false);
        return 1;
    }

    private static int gamesSpawn(CommandSourceStack src, int side, int mode) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        if (!p.level().dimension().equals(com.sqc.nuclearsq.games.GamesArena.DIM)) {
            src.sendFailure(Component.translatable("commands.nuclearsq.games.outside"));
            return 0;
        }
        int m = mode >= 0 ? mode : Math.max(0, Math.min(com.sqc.nuclearsq.games.GamesArena.MODES - 1,
                (int) Math.floor((p.getX() + com.sqc.nuclearsq.games.GamesArena.SPACING / 2.0) / com.sqc.nuclearsq.games.GamesArena.SPACING)));
        com.sqc.nuclearsq.games.Games.get(src.getServer()).setSpot(m, side - 1,
                new com.sqc.nuclearsq.games.Games.Spot(p.getX(), p.getY(), p.getZ(), p.getYRot(), p.getXRot()));
        String id = com.sqc.nuclearsq.games.GamesArena.IDS[m];
        src.sendSuccess(() -> Component.translatable("commands.nuclearsq.games.spawn", side, id), true);
        return 1;
    }

    private static int gamesReset(CommandSourceStack src, int mode) {
        var g = com.sqc.nuclearsq.games.Games.get(src.getServer());
        var l = src.getServer().getLevel(com.sqc.nuclearsq.games.GamesArena.DIM);
        if (l == null) {
            src.sendFailure(Component.translatable("commands.nuclearsq.games.none"));
            return 0;
        }
        if (g.duel(mode) != null) {
            src.sendFailure(Component.translatable("commands.nuclearsq.games.busy"));
            return 0;
        }
        g.reset(l, mode);
        String id = com.sqc.nuclearsq.games.GamesArena.IDS[mode];
        src.sendSuccess(() -> Component.translatable("commands.nuclearsq.games.reset", id), true);
        return 1;
    }

    private static int accountReset(CommandSourceStack src, java.util.Collection<com.mojang.authlib.GameProfile> profiles) {
        var accounts = com.sqc.nuclearsq.apps.AppAccounts.get(src.getServer());
        int n = 0;
        for (var p : profiles) {
            boolean had = accounts.reset(p.getId());
            ServerPlayer online = src.getServer().getPlayerList().getPlayer(p.getId());
            if (online != null) com.sqc.nuclearsq.apps.AppSessions.logout(online);
            if (had) n++;
            String name = p.getName();
            src.sendSuccess(() -> Component.translatable(had ? "commands.nuclearsq.account.reset" : "commands.nuclearsq.account.none", name), true);
        }
        return n;
    }

    private static int bankInfo(CommandSourceStack src, java.util.Collection<com.mojang.authlib.GameProfile> profiles) {
        var d = com.sqc.nuclearsq.economy.EconomyData.get(src.getServer());
        long now = src.getServer().overworld().getGameTime();
        for (var p : profiles) {
            var a = d.touch(p.getId(), p.getName());
            long debt = 0;
            for (var l : d.loansOf(p.getId())) if (l.borrower.equals(p.getId()) && l.status == com.sqc.nuclearsq.economy.EconomyData.Status.ACTIVE) debt += l.owed();
            long balance = a.balance, proceeds = a.proceeds, left = d.buyback().left(p.getId(), now), owed = debt;
            int items = a.pickup.size();
            src.sendSuccess(() -> Component.translatable("commands.nuclearsq.bank.info", p.getName(), balance, proceeds, items, owed, left), false);
        }
        return profiles.size();
    }

    private static int bankMove(CommandSourceStack src, java.util.Collection<com.mojang.authlib.GameProfile> profiles, long amount) {
        var d = com.sqc.nuclearsq.economy.EconomyData.get(src.getServer());
        long now = src.getServer().overworld().getGameTime();
        int n = 0;
        for (var p : profiles) {
            d.touch(p.getId(), p.getName());
            try {
                long done = amount > 0 ? amount : d.burn(p.getId(), -amount, now);
                if (amount > 0) d.mint(p.getId(), amount, now, "admin");
                long shown = done;
                src.sendSuccess(() -> Component.translatable(amount > 0 ? "commands.nuclearsq.bank.give" : "commands.nuclearsq.bank.take", shown, p.getName()), true);
                n++;
            } catch (com.sqc.nuclearsq.economy.BankException e) {
                src.sendFailure(Component.translatable("commands.nuclearsq.bank.failed", p.getName()));
            }
        }
        return n;
    }

    private static int bankAudit(CommandSourceStack src) {
        var d = com.sqc.nuclearsq.economy.EconomyData.get(src.getServer());
        var log = d.auditLog();
        int from = Math.max(0, log.size() - 15);
        boolean ok = d.invariantHolds();
        long inflow = d.inflow();
        int accounts = d.accountCount();
        src.sendSuccess(() -> Component.translatable(ok ? "commands.nuclearsq.bank.audit_ok" : "commands.nuclearsq.bank.audit_bad", accounts, inflow), false);
        for (int i = from; i < log.size(); i++) {
            String line = log.get(i);
            src.sendSuccess(() -> Component.literal(line), false);
        }
        return ok ? 1 : 0;
    }

    private static int loop(CommandSourceStack src, String name) throws CommandSyntaxException {
        ServerPlayer sp = src.getPlayerOrException();
        net.minecraft.core.BlockPos origin = com.sqc.nuclearsq.machine.big.LoopTestBuild.originFor(name, sp.blockPosition(), sp.getDirection());
        String msg = com.sqc.nuclearsq.machine.big.LoopTestBuild.build(src.getLevel(), origin, name).message();
        src.sendSuccess(() -> Component.literal(msg), false);
        return 1;
    }

    private static int clear(CommandSourceStack src, int radius) {
        int[] n = com.sqc.nuclearsq.radiation.RadiationManager.clear(src.getLevel(), src.getPosition(), radius);
        src.sendSuccess(() -> Component.translatable("commands.nuclearsq.radiation.cleared", radius, n[0], n[1]), true);
        return n[0] + n[1];
    }

    private static int radiationInfo(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        net.minecraft.world.phys.Vec3 at = p.position().add(0, p.getBbHeight() * 0.5, 0);
        double outside = com.sqc.nuclearsq.radiation.RadiationManager.rateAt(src.getLevel(), at) + com.sqc.nuclearsq.undead.UndeadPowers.radiance(src.getLevel(), at)
                + com.sqc.nuclearsq.radiation.RadiationManager.AMBIENT_SV_H;
        double carried = com.sqc.nuclearsq.radiation.RadiationManager.carried(p), dose = com.sqc.nuclearsq.radiation.RadiationManager.doseOf(p);
        long shield = Math.round(com.sqc.nuclearsq.radiation.HazmatArmorItem.shielding(p) * 100);
        src.sendSuccess(() -> Component.translatable("commands.nuclearsq.radiation.info", com.sqc.nuclearsq.radiation.RadiationManager.fmtRate(outside),
                com.sqc.nuclearsq.radiation.RadiationManager.fmtRate(carried), shield, com.sqc.nuclearsq.radiation.DosimeterItem.fmtDose(dose)), false);
        if (!com.sqc.nuclearsq.NuclearConfig.radiationEnabled()) src.sendSuccess(() -> Component.translatable("commands.nuclearsq.radiation.disabled"), false);
        return 1;
    }

    private static int zombiesClear(CommandSourceStack src, int radius) {
        int n = com.sqc.nuclearsq.undead.UndeadSpawner.clear(src.getLevel(), src.getPosition(), radius);
        src.sendSuccess(() -> Component.translatable("commands.nuclearsq.zombies.cleared", n, radius), true);
        return n;
    }

    private static int zombiesHorde(CommandSourceStack src, int count) {
        if (src.getLevel().getDifficulty() == net.minecraft.world.Difficulty.PEACEFUL) {
            src.sendFailure(Component.translatable("commands.nuclearsq.zombies.peaceful"));
            return 0;
        }
        int n = com.sqc.nuclearsq.undead.UndeadSpawner.horde(src.getLevel(), net.minecraft.core.BlockPos.containing(src.getPosition()), count);
        if (n == 0) src.sendFailure(Component.translatable("commands.nuclearsq.zombies.no_room"));
        else src.sendSuccess(() -> Component.translatable("commands.nuclearsq.zombies.horde", n, count), true);
        return n;
    }

    private static int zombiesSpawn(CommandSourceStack src, Boolean on) {
        var config = com.sqc.nuclearsq.NuclearConfig.UNDEAD_SPAWN;
        if (on != null) {
            config.set(on);
            config.save();
        }
        src.sendSuccess(() -> Component.translatable(config.get() ? "commands.nuclearsq.zombies.spawn.on" : "commands.nuclearsq.zombies.spawn.off"), on != null);
        return 1;
    }

    private static int radiation(CommandSourceStack src, Boolean on) throws CommandSyntaxException {
        ServerPlayer sp = src.getPlayerOrException();
        boolean now = on != null ? on : !RadiationDebug.enabled(sp);
        RadiationDebug.set(sp, now);
        src.sendSuccess(() -> Component.translatable(now ? "commands.nuclearsq.debug.radiation.on"
                : "commands.nuclearsq.debug.radiation.off"), false);
        return 1;
    }
}
