package com.sqc.nuclearsq.games;

import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class GamesEvents {
    private GamesEvents() {}

    static boolean arena(LevelAccessor l) {
        return l instanceof net.minecraft.world.level.Level lv && lv.dimension().equals(GamesArena.DIM);
    }

    static boolean builder(Player p) {
        return p.hasPermissions(2);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Games g = Games.get(sp.server);
        Games.Duel d = g.duelOf(sp.getUUID());
        if (d == null) return;
        event.setCanceled(true);
        sp.setHealth(sp.getMaxHealth());
        g.end(sp.server, d, d.other(sp.getUUID()), null);
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide) return;
        MinecraftServer server = event.getEntity().getServer();
        if (server == null) return;
        Games g = Games.get(server);
        UUID victim = event.getEntity().getUUID();
        Entity src = event.getSource().getEntity();
        UUID attacker = src instanceof Player ? src.getUUID() : null;
        Games.Duel dv = g.duelOf(victim), da = attacker == null ? null : g.duelOf(attacker);
        if (dv == null && da == null) return;
        if (dv != null && (g.counting(server, dv) || dv.mode == GamesArena.SPLEEF)) {
            event.setCanceled(true);
            return;
        }
        if (da != null && g.counting(server, da)) {
            event.setCanceled(true);
            return;
        }
        if (dv != null && attacker != null && dv != da) event.setCanceled(true);
        else if (da != null && dv != da) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp) || !Games.get(sp.server).inDuel(sp.getUUID())) return;
        event.setCanceled(true);
        sp.getInventory().add(event.getEntity().getItem().copy());
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!arena(event.getLevel())) return;
        if (event.getPlayer() instanceof ServerPlayer sp) {
            Games g = Games.get(sp.server);
            Games.Duel d = g.duelOf(sp.getUUID());
            if (d != null) {
                event.setCanceled(true);
                if (d.mode == GamesArena.SPLEEF && !g.counting(sp.server, d) && event.getState().is(Blocks.SNOW_BLOCK) && GamesArena.inside(d.mode, event.getPos()))
                    sp.serverLevel().setBlock(event.getPos(), Blocks.AIR.defaultBlockState(), 3);
                return;
            }
        }
        if (!builder(event.getPlayer())) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (arena(event.getLevel()) && !(event.getEntity() instanceof Player p && builder(p))) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) Games.get(sp.server).leave(sp.server, sp.getUUID());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Games g = Games.get(sp.server);
        if (!g.inDuel(sp.getUUID()) && g.restore(sp)) Games.say(sp, "back");
    }

    @SubscribeEvent
    public static void onTick(ServerTickEvent.Post event) {
        Games.get(event.getServer()).tick(event.getServer());
    }
}
