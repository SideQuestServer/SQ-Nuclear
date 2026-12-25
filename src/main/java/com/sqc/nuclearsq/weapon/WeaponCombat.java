package com.sqc.nuclearsq.weapon;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.undead.UndeadBody;
import com.sqc.nuclearsq.undead.UndeadEntity;
import com.sqc.nuclearsq.undead.UndeadGrip;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class WeaponCombat {
    private WeaponCombat() {}

    public static final int COMBO_TICKS = 12, EARLY = 4;
    private static final int BLEED_TICKS = 80;

    private static final class Swinging {
        WeaponParts parts;
        WeaponMoves moves;
        int swing = -1, last = -1, wait, idle, hold, chain, struck;
        final int[] ready = new int[Head.values().length];
        float time, haste = 1;
        boolean hit, whoosh, next, queued, skill, crit;
    }

    private static final Map<Player, Swinging> ACTIVE = new WeakHashMap<>();
    private static final Map<LivingEntity, Integer> BLEEDING = new WeakHashMap<>();
    private static final Map<LivingEntity, Entity> BLED_BY = new WeakHashMap<>();

    public static void attack(Player p) {
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof WeaponItem) || p.isSpectator() || !p.isAlive() || p.isUsingItem() || UndeadGrip.down(p) || WeaponSkills.stunned(p)) return;
        Swinging s = ACTIVE.computeIfAbsent(p, k -> new Swinging());
        if (s.wait > 0) {
            s.next = s.wait <= EARLY;
            s.queued = false;
            return;
        }
        s.parts = WeaponItem.parts(stack);
        s.moves = WeaponMoves.of(s.parts);
        start(p, s, s.last == 0 && s.idle > 0 ? 1 : 0);
        p.getCooldowns().addCooldown(stack.getItem(), s.wait);
    }

    public static boolean skill(Player p) {
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof WeaponItem) || p.isSpectator() || !p.isAlive() || p.isUsingItem() || UndeadGrip.down(p) || WeaponSkills.stunned(p)) return false;
        Swinging s = ACTIVE.computeIfAbsent(p, k -> new Swinging());
        Head head = WeaponItem.parts(stack).head();
        if (s.ready[head.ordinal()] > EARLY) return false;
        if (s.wait > 0) {
            s.next = s.queued = s.wait <= EARLY;
            return false;
        }
        s.parts = WeaponItem.parts(stack);
        s.moves = WeaponMoves.of(s.parts);
        start(p, s, WeaponSkills.swing(head));
        s.skill = true;
        s.hold = WeaponSkills.hold(head);
        s.wait += s.hold;
        s.ready[head.ordinal()] = WeaponSkills.cooldown(head);
        p.getCooldowns().addCooldown(stack.getItem(), s.wait);
        if (s.hold > 0) send(p, WeaponSwingPayload.GUARD);
        WeaponSkills.begin(p, head);
        return true;
    }

    static boolean guarding(Player p) {
        Swinging s = ACTIVE.get(p);
        return s != null && s.swing >= 0 && s.hold > 0;
    }

    static void riposte(Player p) {
        Swinging s = ACTIVE.get(p);
        s.hold = 0;
        s.crit = true;
        send(p, WeaponSwingPayload.GO);
    }

    public static float haste(Player p) {
        return Mth.clamp((float) (p.getAttributeValue(Attributes.ATTACK_SPEED) / p.getAttributeBaseValue(Attributes.ATTACK_SPEED)), 0.4f, 2);
    }

    public static int pause(Player p, WeaponParts parts) {
        return Math.max(11, Math.round(parts.pause() / haste(p)));
    }

    static boolean claim(Player p, int pause, int slack) {
        Swinging s = ACTIVE.computeIfAbsent(p, k -> new Swinging());
        if (s.wait > slack) return false;
        s.wait += pause;
        s.next = false;
        return true;
    }

    public static boolean swinging(Player p) {
        Swinging s = ACTIVE.get(p);
        return s != null && s.swing >= 0;
    }

    private static void start(Player p, Swinging s, int swing) {
        s.swing = s.last = swing;
        s.time = 0;
        s.haste = haste(p);
        s.wait = pause(p, s.parts);
        s.idle = s.wait + COMBO_TICKS;
        s.hit = s.whoosh = s.next = s.queued = s.skill = s.crit = false;
        s.hold = 0;
        send(p, swing);
    }

    private static void send(Player p, int what) {
        if (p instanceof ServerPlayer sp && sp.connection != null && sp.connection.hasChannel(WeaponSwingPayload.TYPE)) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(sp, new WeaponSwingPayload(p.getId(), what));
        } else if (!p.level().isClientSide) {
            PacketDistributor.sendToPlayersTrackingEntity(p, new WeaponSwingPayload(p.getId(), what));
        }
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        Player p = event.getEntity();
        if (!p.level().isClientSide) tick(p);
    }

    public static void tick(Player p) {
        Swinging s = ACTIVE.get(p);
        if (s == null) return;
        if (s.idle > 0) s.idle--;
        for (int i = 0; i < s.ready.length; i++) if (s.ready[i] > 0) s.ready[i]--;
        if (s.wait > 0 && --s.wait == 0 && s.next) {
            s.next = false;
            if (s.queued) skill(p);
            else attack(p);
            s.queued = false;
            return;
        }
        if (s.swing < 0) return;
        ItemStack stack = p.getMainHandItem();
        if (!(stack.getItem() instanceof WeaponItem) || !WeaponItem.parts(stack).equals(s.parts) || !p.isAlive() || UndeadGrip.down(p) || WeaponSkills.stunned(p)) {
            s.swing = -1;
            s.hold = 0;
            send(p, WeaponSwingPayload.STOP);
            return;
        }
        if (s.hold > 0) {
            s.hold--;
            return;
        }
        WeaponMoves.Swing m = s.moves.set().swings()[s.swing];
        s.time += 0.05f * s.parts.rate(s.swing) * s.haste;
        if (!s.whoosh && s.time >= m.hit - 0.14f) {
            s.whoosh = true;
            p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.5f, 1.5f - 0.08f * s.parts.damage());
            if (s.moves == WeaponMoves.FLAIL) p.level().playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 0.8f, 0.8f);
        }
        if (!s.hit && s.time >= m.hit) {
            s.hit = true;
            if (s.skill ? WeaponSkills.strike(p, stack, s.parts, s.moves, s.swing) : strike(p, stack, s.parts, s.moves, s.swing)) send(p, WeaponSwingPayload.HIT);
        }
        if (s.time >= m.end) s.swing = -1;
    }

    private record Aim(LivingEntity target, double angle, double distance) {}

    public static List<LivingEntity> targets(Player p, WeaponParts parts, WeaponMoves moves, int swing) {
        WeaponMoves.Arc arc = moves.arc(swing);
        return targets(p, parts.blocks(), arc.angle(), arc.targets());
    }

    static boolean canHit(Player p, LivingEntity e) {
        return e != p && e.isAlive() && e.isPickable() && e.isAttackable() && !e.skipAttackInteraction(p) && !e.isPassengerOfSameVehicle(p) && !(e instanceof Player o && !p.canHarmPlayer(o))
                && !(e instanceof ArmorStand a && a.isMarker());
    }

    static List<LivingEntity> targets(Player p, float reach, float wide, int most) {
        Vec3 eye = p.getEyePosition(), view = p.getViewVector(1f), end = eye.add(view.scale(reach));
        List<Aim> found = new ArrayList<>();
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(reach + 1))) {
            if (!canHit(p, e)) continue;
            AABB box = e.getBoundingBox();
            double d = Math.sqrt(box.distanceToSqr(eye));
            if (d > reach) continue;
            double angle = 0;
            if (box.inflate(0.1).clip(eye, end).isEmpty() && !box.contains(eye)) {
                double far = Math.hypot(e.getX() - eye.x, e.getZ() - eye.z);
                Vec3 at = new Vec3(e.getX(), Mth.clamp(eye.y + view.y * far, box.minY, box.maxY), e.getZ()).subtract(eye);
                angle = Math.acos(Mth.clamp(at.normalize().dot(view), -1, 1)) * Mth.RAD_TO_DEG;
            }
            if (angle <= wide && p.hasLineOfSight(e)) found.add(new Aim(e, angle, d));
        }
        found.sort(Comparator.comparingDouble(a -> a.angle / 20 + a.distance));
        return found.stream().limit(most).map(Aim::target).toList();
    }

    public static boolean strike(Player p, ItemStack stack, WeaponParts parts, WeaponMoves moves, int swing) {
        return strike(p, stack, parts, moves, swing, targets(p, parts, moves, swing), 1);
    }

    static boolean strike(Player p, ItemStack stack, WeaponParts parts, WeaponMoves moves, int swing, List<LivingEntity> targets, float scale) {
        boolean any = false, first = true;
        for (LivingEntity e : targets) {
            if (NeoForge.EVENT_BUS.post(new AttackEntityEvent(p, e)).isCanceled()) continue;
            if (hit(p, e, parts, moves, swing, first, scale)) any = true;
            first = false;
        }
        if (!any) return false;
        p.causeFoodExhaustion(0.1f);
        stack.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        return true;
    }

    private static boolean hit(Player p, LivingEntity e, WeaponParts parts, WeaponMoves moves, int swing, boolean first, float scale) {
        DamageSource source = p.damageSources().playerAttack(p);
        float damage = parts.hit() + ((float) p.getAttributeValue(Attributes.ATTACK_DAMAGE) - 1) * parts.pause() / 12.5f;
        float plain = damage;
        boolean duel = e instanceof Player;
        Swinging s = ACTIVE.computeIfAbsent(p, k -> new Swinging());
        damage *= scale;
        if (!first && !s.skill) damage *= 0.6f;
        boolean third = false, crit = parts.head() == Head.BLADE && (s.crit || p.getRandom().nextFloat() < 0.2f);
        if (parts.head() == Head.CLUB && first) {
            s.chain = s.struck == e.getId() ? s.chain + 1 : 1;
            s.struck = e.getId();
            third = s.chain % 3 == 0;
        }
        if (crit || third) damage *= WeaponSkills.CRIT;
        if (parts.head() == Head.SHARD && behind(p, e)) damage *= duel ? 1.8f : 2.5f;
        if (duel) damage = Math.min(damage, Math.max(plain, 17.5f));
        if (damage <= 0) return false;
        UndeadEntity undead = e instanceof UndeadEntity u ? u : null;
        int limb = undead == null ? -1 : moves.arc(swing).low() || parts.head() == Head.CONCRETE && swing == 1 ? leg(undead) : first ? undead.limbAt(source) : -1;
        if (!WeaponSkills.hurt(e, source, damage, parts.head() == Head.TIP)) return false;
        if (crit || third) {
            p.crit(e);
            WeaponSkills.sound(e, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.9f);
        }
        p.setLastHurtMob(e);
        p.level().playSound(null, e.getX(), e.getY(0.6), e.getZ(), sound(parts.head()), SoundSource.PLAYERS, 0.9f, 0.85f + p.getRandom().nextFloat() * 0.2f);
        if (undead != null) {
            float cut = parts.head() == Head.SAW ? 1f : parts.head() == Head.BLADE && limb < UndeadBody.LEG_L ? 0.8f : 0;
            if (cut > 0) undead.wound(limb, damage * cut, source);
        }
        if (!e.isAlive()) return true;
        switch (parts.head()) {
            case CLUB -> {
                if (undead != null) undead.stagger(third ? 25 : 10);
                else if (third) slow(e, 3, duel ? 15 : 25);
            }
            case GEAR -> {
                if (undead != null) undead.knockOver();
                for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmor()) e.getItemBySlot(slot).hurtAndBreak(duel ? 2 : 4, e, slot);
            }
            case CONCRETE -> {
                if (!s.skill && p.getRandom().nextFloat() < 0.25f) WeaponSkills.stun(e, duel ? 12 : 25);
                if (undead != null && (limb == UndeadBody.LEG_L || limb == UndeadBody.LEG_R)) undead.breakLegs(damage * 1.4f);
            }
            case CHAIN -> slow(e, duel ? 1 : 2, duel ? 30 : 50);
            case SHARD -> bleed(e, BLEED_TICKS, p);
            default -> {}
        }
        extra(e, parts.extra(), duel, p);
        if (s.skill) WeaponSkills.after(p, e, parts.head());
        return true;
    }

    static void bleed(LivingEntity e, int ticks, @Nullable Entity by) {
        Integer left = BLEEDING.get(e);
        if (left == null || !(e instanceof Player) && left < ticks || left + 40 < ticks) BLEEDING.put(e, ticks);
        if (by != null) BLED_BY.put(e, by);
    }

    static void extra(LivingEntity e, Extra extra, boolean duel, @Nullable Entity by) {
        switch (extra) {
            case NAILS -> bleed(e, BLEED_TICKS, by);
            case BARBED -> slow(e, duel ? 0 : 1, duel ? 40 : 60);
            case FIRE -> e.igniteForSeconds(duel ? 2 : 4);
            default -> {}
        }
    }

    private static int leg(UndeadEntity e) {
        int limb = e.getRandom().nextBoolean() ? UndeadBody.LEG_L : UndeadBody.LEG_R;
        return e.has(limb) ? limb : limb == UndeadBody.LEG_L ? UndeadBody.LEG_R : UndeadBody.LEG_L;
    }

    static void slow(LivingEntity e, int level, int ticks) {
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, level));
    }

    static boolean behind(LivingEntity by, LivingEntity e) {
        float a = e.yBodyRot * Mth.DEG_TO_RAD;
        double dx = e.getX() - by.getX(), dz = e.getZ() - by.getZ(), n = Math.hypot(dx, dz);
        return n > 1e-3 && (-Mth.sin(a) * dx + Mth.cos(a) * dz) / n > 0.4;
    }

    private static SoundEvent sound(Head head) {
        return switch (head) {
            case CLUB -> SoundEvents.PLAYER_ATTACK_KNOCKBACK;
            case GEAR -> SoundEvents.PLAYER_ATTACK_CRIT;
            case CONCRETE -> SoundEvents.MACE_SMASH_GROUND;
            case CHAIN -> SoundEvents.CHAIN_BREAK;
            case SHARD -> SoundEvents.GLASS_HIT;
            default -> SoundEvents.PLAYER_ATTACK_STRONG;
        };
    }

    public static boolean bleeding(LivingEntity e) {
        return BLEEDING.containsKey(e);
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (BLEEDING.isEmpty() || !(event.getEntity() instanceof LivingEntity e) || e.level().isClientSide) return;
        @Nullable Integer left = BLEEDING.get(e);
        if (left == null) return;
        Entity by = BLED_BY.get(e);
        if (left <= 1 || !e.isAlive()) {
            BLEEDING.remove(e);
            BLED_BY.remove(e);
        } else BLEEDING.put(e, left - 1);
        if (left % (e instanceof Player ? 40 : 20) == 1 && e.isAlive())
            e.hurt(by == null || by.isRemoved() ? e.damageSources().generic() : new DamageSource(e.damageSources().generic().typeHolder(), null, by), 1);
    }
}
