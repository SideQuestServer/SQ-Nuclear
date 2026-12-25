package com.sqc.nuclearsq.weapon;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.undead.UndeadEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class WeaponSkills {
    private WeaponSkills() {}

    public static final int GUARD = 12;
    public static final float CRIT = 1.5f, PIERCE = 0.4f, FINISH = 0.4f;
    private static final int STUN_LEVEL = 9, STUN_PAUSE = 100;
    private static final Map<LivingEntity, Long> STUNNED = new WeakHashMap<>();
    @Nullable
    private static LivingEntity pierced;

    public static int cooldown(Head head) {
        return switch (head) {
            case CLUB, BLADE -> 160;
            case SAW, GEAR, CHAIN -> 200;
            case TIP -> 60;
            case CONCRETE -> 280;
            case SHARD -> 140;
        };
    }

    public static int swing(Head head) {
        return switch (head) {
            case SAW, GEAR, BLADE, SHARD -> 1;
            case CLUB, TIP, CONCRETE, CHAIN -> 0;
        };
    }

    public static int hold(Head head) {
        return head == Head.BLADE ? GUARD : 0;
    }

    public static boolean stunned(LivingEntity e) {
        MobEffectInstance slow = e.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        return slow != null && slow.getAmplifier() >= STUN_LEVEL;
    }

    static void stun(LivingEntity e, int ticks) {
        long now = e.level().getGameTime();
        Long last = STUNNED.get(e);
        if (last != null && now < last) return;
        if (e instanceof UndeadEntity u && !u.stagger(ticks)) return;
        STUNNED.put(e, now + ticks + STUN_PAUSE);
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, STUN_LEVEL));
        show(e, ParticleTypes.ENCHANTED_HIT, e.position().add(0, e.getBbHeight() + 0.2, 0), 14, 0.25);
        sound(e, SoundEvents.ANVIL_LAND, 0.5f, 1.5f);
    }

    static boolean hurt(LivingEntity e, DamageSource source, float damage, boolean pierce) {
        pierced = pierce ? e : null;
        try {
            return e.hurt(source, damage);
        } finally {
            pierced = null;
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDamage(LivingIncomingDamageEvent event) {
        LivingEntity e = event.getEntity();
        if (e.level().isClientSide) return;
        if (e == pierced) event.addReductionModifier(DamageContainer.Reduction.ARMOR, (container, reduction) -> reduction * (1 - PIERCE));
        if (!(event.getSource().getDirectEntity() instanceof LivingEntity by) || event.getSource().is(DamageTypeTags.IS_EXPLOSION)) return;
        if (stunned(by)) {
            event.setCanceled(true);
            return;
        }
        if (!(e instanceof Player p) || !WeaponCombat.guarding(p) || WeaponCombat.behind(by, p)) return;
        event.setCanceled(true);
        WeaponCombat.riposte(p);
        by.knockback(0.3, p.getX() - by.getX(), p.getZ() - by.getZ());
        Vec3 at = p.getEyePosition().add(p.getViewVector(1f).scale(0.8)).subtract(0, 0.3, 0);
        show(p, ParticleTypes.CRIT, at, 16, 0.15);
        sound(p, SoundEvents.ANVIL_PLACE, 0.6f, 1.7f);
    }

    static void begin(Player p, Head head) {
        switch (head) {
            case SHARD -> {
                Vec3 v = p.getViewVector(1f).multiply(1, 0, 1);
                if (v.lengthSqr() < 1e-4) v = Vec3.directionFromRotation(0, p.getYRot());
                v = v.normalize().scale(p.onGround() ? 0.95 : 0.65);
                p.setDeltaMovement(v.x, Math.max(p.getDeltaMovement().y, 0.15), v.z);
                p.hurtMarked = true;
                show(p, ParticleTypes.POOF, p.position().add(0, 0.2, 0), 10, 0.2);
                sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7f, 1.6f);
            }
            case BLADE -> sound(p, SoundEvents.ARMOR_EQUIP_CHAIN.value(), 1f, 1.3f);
            default -> {}
        }
    }

    static boolean strike(Player p, ItemStack stack, WeaponParts parts, WeaponMoves moves, int swing) {
        float reach = parts.blocks();
        Vec3 view = p.getViewVector(1f), flat = view.multiply(1, 0, 1).normalize();
        List<LivingEntity> hit = switch (parts.head()) {
            case CLUB -> WeaponCombat.targets(p, reach, 30, 1);
            case SAW -> WeaponCombat.targets(p, reach, 70, 5);
            case GEAR -> WeaponCombat.targets(p, reach + 1, 60, 6);
            case CONCRETE -> around(p, 3.5);
            case CHAIN -> WeaponCombat.targets(p, 7, 12, 1);
            case SHARD -> WeaponCombat.targets(p, reach + 0.5f, 35, 1);
            case BLADE, TIP -> WeaponCombat.targets(p, reach, moves.arc(swing).angle(), moves.arc(swing).targets());
        };
        if (parts.head() == Head.TIP) {
            launch(p, stack);
            return false;
        }
        switch (parts.head()) {
            case CONCRETE -> slam(p, flat);
            case GEAR -> {
                for (int i = 1; i <= 3; i++) show(p, ParticleTypes.CLOUD, p.position().add(flat.scale(i * 1.2)).add(0, 0.9, 0), 6 * i, 0.2 * i);
                sound(p, SoundEvents.MACE_SMASH_AIR, 1f, 0.7f);
            }
            case SAW -> show(p, ParticleTypes.SWEEP_ATTACK, p.position().add(flat.scale(1.4)).add(0, 1, 0), 3, 0.6);
            case CHAIN -> {
                for (int i = 2; i <= 12; i++) show(p, ParticleTypes.CRIT, p.getEyePosition().subtract(0, 0.4, 0).add(view.scale(i * 0.5)), 1, 0);
                sound(p, SoundEvents.CHAIN_PLACE, 1f, 0.7f);
            }
            default -> {}
        }
        float scale = switch (parts.head()) {
            case CLUB -> 1.5f;
            case SAW -> 1.3f;
            case GEAR, CHAIN -> 0.5f;
            case CONCRETE -> 0.6f;
            default -> 1;
        };
        return WeaponCombat.strike(p, stack, parts, moves, swing, hit, scale);
    }

    static void after(Player p, LivingEntity e, Head head) {
        boolean duel = e instanceof Player;
        double dx = p.getX() - e.getX(), dz = p.getZ() - e.getZ();
        switch (head) {
            case CLUB -> {
                e.knockback(duel ? 0.7 : 1.1, dx, dz);
                if (e instanceof UndeadEntity u) u.knockOver();
                sound(e, SoundEvents.MACE_SMASH_AIR, 0.8f, 0.9f);
            }
            case SAW -> WeaponCombat.bleed(e, 120, p);
            case GEAR -> {
                e.knockback(duel ? 0.7 : 1.1, dx, dz);
                if (e instanceof UndeadEntity u) u.knockOver();
            }
            case CONCRETE -> stun(e, duel ? 15 : 35);
            case CHAIN -> {
                double far = Math.hypot(dx, dz), hold = 1 - e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), pull = Math.min(1.3, Math.max(0, far - 1.6) * 0.32) * hold;
                if (far > 0.1) e.setDeltaMovement(dx / far * pull, 0.22 * hold, dz / far * pull);
                WeaponCombat.slow(e, 2, duel ? 30 : 60);
            }
            case SHARD -> WeaponCombat.bleed(e, 160, p);
            default -> {}
        }
        e.hurtMarked = true;
    }

    private static List<LivingEntity> around(Player p, double r) {
        return p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r, 1.2, r),
                e -> WeaponCombat.canHit(p, e) && e.distanceToSqr(p) <= (r + 0.5) * (r + 0.5) && p.hasLineOfSight(e)).stream().limit(8).toList();
    }

    private static void slam(Player p, Vec3 flat) {
        BlockPos under = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
        var state = p.level().getBlockState(under);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI / 12, r = i % 2 == 0 ? 1.6 : 3;
            Vec3 at = p.position().add(Math.cos(a) * r, 0.1, Math.sin(a) * r);
            show(p, state.getRenderShape() == RenderShape.INVISIBLE ? ParticleTypes.CLOUD : new BlockParticleOption(ParticleTypes.BLOCK, state), at, 5, 0.2);
        }
        sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.8f);
    }

    private static void launch(Player p, ItemStack stack) {
        stack.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        ItemStack thrown = stack.copyWithCount(1);
        p.getInventory().removeItem(stack);
        draw(p.getInventory());
        if (thrown.isEmpty()) return;
        ThrownWeapon e = new ThrownWeapon(p, thrown);
        e.shootFromRotation(p, p.getXRot(), p.getYRot(), 0, 2.2f, 0.6f);
        p.level().addFreshEntity(e);
        sound(p, SoundEvents.TRIDENT_THROW.value(), 1f, 0.9f);
    }

    private static boolean isSpear(ItemStack stack) {
        return stack.getItem() instanceof WeaponItem && WeaponItem.parts(stack).head() == Head.TIP;
    }

    public static int spears(Player p) {
        return (int) p.getInventory().items.stream().filter(WeaponSkills::isSpear).count();
    }

    private static void draw(Inventory inv) {
        int size = inv.items.size(), bar = Inventory.getSelectionSize();
        if (!inv.getSelected().isEmpty()) return;
        for (int i = 0; i < size; i++) {
            int slot = (i + bar) % size;
            ItemStack stack = inv.getItem(slot);
            if (!isSpear(stack)) continue;
            inv.setItem(slot, ItemStack.EMPTY);
            inv.setItem(inv.selected, stack);
            return;
        }
    }

    static void spear(ThrownWeapon spear, @Nullable LivingEntity owner, LivingEntity e, WeaponParts parts) {
        boolean last = e.getHealth() <= e.getMaxHealth() * FINISH;
        float damage = parts.hit() * (last ? 2.4f : 1.2f);
        if (e instanceof Player) damage = Math.min(damage, 17.5f);
        if (!hurt(e, spear.damageSources().trident(spear, owner), damage, true)) return;
        if (last) {
            show(e, ParticleTypes.CRIT, e.position().add(0, e.getBbHeight() * 0.6, 0), 20, 0.3);
            sound(e, SoundEvents.PLAYER_ATTACK_CRIT, 1f, 0.8f);
        }
        if (owner != null) owner.setLastHurtMob(e);
        WeaponCombat.extra(e, parts.extra(), e instanceof Player, owner);
    }

    static void show(Entity by, ParticleOptions what, Vec3 at, int count, double spread) {
        if (by.level() instanceof ServerLevel level) level.sendParticles(what, at.x, at.y, at.z, count, spread, spread * 0.6, spread, 0.08);
    }

    static void sound(Entity by, SoundEvent what, float volume, float pitch) {
        by.level().playSound(null, by.getX(), by.getY(0.6), by.getZ(), what, SoundSource.PLAYERS, volume, pitch);
    }
}
