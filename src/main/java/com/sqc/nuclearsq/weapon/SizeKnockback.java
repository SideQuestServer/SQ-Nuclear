package com.sqc.nuclearsq.weapon;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.undead.UndeadEntity;

import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class SizeKnockback {
    private SizeKnockback() {}

    private static final float ZOMBIE = 0.6f * 0.6f * 1.95f;
    @Nullable
    private static LivingEntity struck;
    private static long when;
    private static float push;
    private static boolean once;

    private static float volume(LivingEntity e) {
        return e.getBbWidth() * e.getBbWidth() * e.getBbHeight();
    }

    public static float factor(LivingEntity e) {
        return Mth.clamp(Mth.sqrt(ZOMBIE / volume(e)), 0.3f, 2);
    }

    public static float push(LivingEntity by) {
        if (by instanceof UndeadEntity || by instanceof Zombie) return Mth.clamp(0.3f * volume(by) / ZOMBIE, 0.2f, 1.2f);
        if (!(by instanceof Player)) return 1;
        ItemStack held = by.getMainHandItem();
        if (held.getItem() instanceof WeaponItem) return WeaponItem.parts(held).push();
        return held.is(ItemTags.SWORDS) ? 0.5f : held.is(ItemTags.AXES) ? 0.75f : 1;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingIncomingDamageEvent event) {
        struck = null;
        if (event.getEntity().level().isClientSide || !(event.getSource().getDirectEntity() instanceof LivingEntity by) || by != event.getSource().getEntity()) return;
        struck = event.getEntity();
        when = struck.level().getGameTime();
        push = push(by);
        once = by instanceof Player;
    }

    @SubscribeEvent
    public static void onKnockback(LivingKnockBackEvent event) {
        LivingEntity e = event.getEntity();
        if (e instanceof Mob mob) event.setStrength(event.getStrength() * factor(mob));
        if (e != struck || e.level().getGameTime() != when) return;
        event.setStrength(event.getStrength() * push);
        if (once) struck = null;
    }
}
