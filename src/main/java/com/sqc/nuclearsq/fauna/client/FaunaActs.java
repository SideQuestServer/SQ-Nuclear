package com.sqc.nuclearsq.fauna.client;

import com.sqc.nuclearsq.fauna.client.FaunaAnimator.Visual;
import com.sqc.nuclearsq.fauna.client.FaunaMotion.Clip;
import com.sqc.nuclearsq.mixin.IllagerSpellAccessor;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Bee;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Panda;
import net.minecraft.world.entity.animal.Parrot;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.SnowGolem;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.allay.Allay;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.animal.horse.Horse;
import net.minecraft.world.entity.animal.horse.Llama;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Guardian;
import net.minecraft.world.entity.monster.Illusioner;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.hoglin.HoglinBase;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.piglin.PiglinArmPose;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class FaunaActs {
    private FaunaActs() {}

    private static final String[] HOPS = {"geht0", "geht1", "geht3", "jagd1", "jagd2", "jagd0"};
    private static final float[][] SLIME_AIR = {{0.38f, 1.08f}, {1.67f, 2.5f}, {1.38f, 2}, {1.21f, 1.75f}, {0.5f, 0.83f}, {1.04f, 1.42f}}, MAGMA_AIR = {{0.38f, 1.08f}, {0.46f, 1.3f}, {0.38f, 1}, {0.25f, 0.62f}, {0.21f, 0.5f}, {0.29f, 0.83f}};
    private static final String[] GEAR = {"ruest", "zaum", "kisten"};

    static Clip base(FaunaPose p, Mob e, Visual v, FaunaKind kind, int hash, float speed, double dy) {
        boolean wet = e.isInWater(), moves = v.moves;
        String c = switch (kind) {
            case COD, TROPICAL_FISH, TADPOLE -> !wet ? "tut0" : null;
            case SALMON -> !wet ? "tut1" : null;
            case PUFFERFISH -> !wet ? "tut2" : switch (((Pufferfish) e).getPuffState()) {
                case 0 -> moves ? "geht" + hash % 3 : "steht" + (hash % 3 == 1 ? 0 : hash % 3);
                case 1 -> "geht3";
                default -> "jagd" + hash % 3;
            };
            case SQUID, GLOW_SQUID -> !wet ? "tut3" : null;
            case BAT -> ((Bat) e).isResting() ? "steht2" : moves ? null : "steht0";
            case PARROT -> ((Parrot) e).isPartyParrot() ? "tut0" : ((Parrot) e).isFlying() ? "jagd" + hash % 4 : null;
            case TURTLE -> wet ? moves ? "jagd" + hash % 4 : "tut2" : moves ? "geht" + hash % 4 : null;
            case AXOLOTL -> wet && moves ? "jagd" + hash % 4 : moves ? "geht" + hash % 4 : null;
            case FROG -> wet && moves ? "tut3" : !e.onGround() && !wet ? "jagd" + hash % 2 : null;
            case BEE -> ((Bee) e).isAngry() ? "jagd" + hash % 4 : ((Bee) e).hasNectar() && moves ? "geht2" : null;
            case BREEZE -> ((Breeze) e).longJump.isStarted() || !e.onGround() ? "jagd1" : null;
            case ALLAY -> {
                boolean carries = !e.getMainHandItem().isEmpty();
                yield !moves ? carries ? "steht2" : "steht" + (hash % 3 == 2 ? 3 : hash % 3) : carries ? v.runs ? "jagd1" : "geht2" : null;
            }
            case FOX -> ((Fox) e).isCrouching() && moves ? "geht3" : null;
            case CAT -> e.isCrouching() && moves ? "geht3" : null;
            case PIGLIN -> ((Piglin) e).isDancing() ? "steht0" : null;
            case CAMEL -> ((Camel) e).isDashing() ? "jagd1" : null;
            case HORSE, DONKEY, MULE, SKELETON_HORSE, ZOMBIE_HORSE -> e.isVehicle() && !moves ? "steht0" : null;
            case SHULKER -> "steht0";
            default -> null;
        };
        return c == null ? null : p.shape.clip(c);
    }

    static boolean hops(FaunaPose p, Mob e, Visual v, FaunaKind kind, int hash, double dy) {
        if (kind != FaunaKind.SLIME && kind != FaunaKind.MAGMA_CUBE) return false;
        float[][] air = kind == FaunaKind.SLIME ? SLIME_AIR : MAGMA_AIR;
        if (!e.onGround() && !e.isInWater()) {
            if (v.hop < 0 || v.landed >= 0) {
                v.hop = (hash + ++v.rests * 7 & 0xFFFF) % 3 + (e.isAggressive() || v.speed > 2.4f ? 3 : 0);
                v.hopTime = air[v.hop][0];
                v.landed = -1;
            }
            float u = Mth.clamp((0.42f - (float) dy) / 0.84f, 0, 1);
            v.hopTime = Math.max(v.hopTime, Mth.lerp(u, air[v.hop][0], air[v.hop][1]));
        } else if (v.hop >= 0) {
            if (v.landed < 0) v.hopTime = air[v.hop][1];
            v.landed = Math.max(0, v.landed) + v.dt;
            v.hopTime += v.dt;
            if (v.landed > 0.4f) v.hop = -1;
        }
        if (v.hop < 0) return false;
        Clip c = p.shape.clip(HOPS[v.hop]);
        float w = v.landed < 0 ? FaunaAnimator.smooth((v.hopTime - air[v.hop][0]) / 0.12f + 0.3f) : FaunaAnimator.smooth((0.4f - v.landed) / 0.2f);
        p.blend(c, v.hopTime, w, null, false);
        p.ground("rumpf");
        v.show(c, v.hopTime, w);
        return true;
    }

    static void drive(FaunaPose p, Mob e, Visual v, FaunaKind kind, int hash, float pt, float yaw, float pitch, boolean riding) {
        float t = (e.tickCount + pt) / 20;
        for (String s : GEAR) if (kind != FaunaKind.RAVAGER && kind != FaunaKind.SKELETON_HORSE && kind != FaunaKind.ZOMBIE_HORSE && !(kind == FaunaKind.TRADER_LLAMA && s.equals("ruest") && e.getBodyArmorItem().isEmpty())) p.hide(s);
        float look = 1;
        switch (e) {
            case Witch w -> hold(p, v, w.isDrinkingPotion(), "steht2", 1, 3, 1);
            case Guardian g -> {
                if (g.hasActiveAttackTarget()) at(p, v, "tut0", 0.4f + 2.6f * g.getAttackAnimationScale(pt), FaunaAnimator.smooth(g.getAttackAnimationScale(pt) * 8));
                p.aim("rumpf", Mth.clamp(yaw, -40, 40) * 0.5f, Mth.clamp(pitch, -50, 50), 0);
            }
            case Warden w -> warden(p, w, v, e.tickCount + pt);
            case Breeze b -> {
                float s = state(b.shoot, e.tickCount + pt);
                if (s >= 0) at(p, v, "tut0", s < 0.75f ? s * 1.44f : s + 0.33f, edge(s, 2.2f));
            }
            case Pillager i -> {
                crossbow(p, i, v, pt, "tut0", 1.9f);
                hold(p, v, i.isCelebrating(), "tut3", 0.4f, 2, 1);
                weapon(p, i, "armbrust", i.getMainHandItem().getItem() instanceof CrossbowItem);
                p.hide("fahne");
            }
            case SpellcasterIllager i -> spells(p, i, v, pt);
            case AbstractIllager i -> {
                hold(p, v, i.isCelebrating(), "tut4", 0.4f, 2.2f, 1);
                weapon(p, i, "axt", i.getMainHandItem().getItem() instanceof AxeItem);
            }
            case Vex x -> {
                if (x.isCharging() && v.before == 0) FaunaAnimator.start(v, p.shape.clip("tut3"), 0.1f, 1.2f, true);
                v.before = x.isCharging() ? 1 : 0;
                weapon(p, x, "schwert", x.getMainHandItem().is(Items.IRON_SWORD));
            }
            case Ravager r -> {
                if (r.getStunnedTick() > 0) at(p, v, "steht3", (40 - r.getStunnedTick() + pt) / 20, 0.9f);
                float roar = (20 - r.getRoarTick() + pt) / 20;
                if (r.getRoarTick() > 0) v.roar = 0;
                if (v.roar >= 0 && (v.roar += v.dt) < 1.9f) at(p, v, "tut1", r.getRoarTick() > 0 ? roar * 2.2f : v.roar + 0.6f, FaunaAnimator.smooth(Math.min(v.roar / 0.15f, (1.9f - v.roar) / 0.3f)));
                if (r.getAttackTick() > v.before) FaunaAnimator.strike(p, v, kind, hash, e.tickCount);
                v.before = r.getAttackTick();
            }
            case Blaze b -> hold(p, v, b.isOnFire(), "tut0", 1.2f, 1.7f, 0.8f);
            case Ghast g -> hold(p, v, g.isCharging(), "tut0", 1.8f, 2.2f, 2.4f);
            case AbstractPiglin i -> piglin(p, i, v, pt, t);
            case EnderMan m -> {
                boolean carries = m.getCarriedBlock() != null;
                if (carries) at(p, v, "steht2", t, 1, p.shape.upper);
                hold(p, v, m.isCreepy() && v.act == null, "tut4", 0.9f, 1.9f, 1);
                if (m.isCreepy()) p.turn("kiefer", 18, 0, 0);
                p.hide("block");
            }
            case Shulker s -> {
                float peek = s.getClientPeekAmount(pt);
                if (peek > 0) at(p, v, "steht1", 0.62f + 0.75f * peek, 1);
                p.turn("deckel", 0, peek > 0.3f ? Mth.square(Mth.square((peek - 0.3f) / 0.7f)) * 40 * Mth.sin(t * 2) : 0, 0);
                p.hide("geschoss");
            }
            case Horse h -> horse(p, h, v, pt, "tut0", "tut1");
            case Camel c -> hold(p, v, c.isCamelVisuallySitting(), "tut0", 2.4f, 5.4f, 1);
            case AbstractHorse h -> horse(p, h, v, pt, switch (kind) {
                case DONKEY, LLAMA, TRADER_LLAMA -> "tut1";
                case SKELETON_HORSE -> "tut3";
                default -> "tut2";
            }, kind == FaunaKind.MULE || kind == FaunaKind.SKELETON_HORSE || kind == FaunaKind.ZOMBIE_HORSE ? "tut0" : "tut9");
            case Goat g -> {
                float low = g.getRammingXHeadRot() / 0.5235988f;
                if (low > 0) at(p, v, "tut0", 0.95f * Math.min(1, low), FaunaAnimator.smooth(low * 4));
                if (low == 0 && v.before > 0.6f) FaunaAnimator.start(v, p.shape.clip("tut0"), 1.1f, 2.3f, true);
                v.before = low;
                if (!g.hasLeftHorn()) p.hide("hoa_l");
                if (!g.hasRightHorn()) p.hide("hoa_r");
            }
            case MushroomCow m -> {
                if (m.isBaby()) for (int i = 0; i < 5; i++) p.hide("pilz" + i);
            }
            case IronGolem g -> {
                if (g.getAttackAnimationTick() > v.before) FaunaAnimator.strike(p, v, kind, hash, e.tickCount);
                v.before = g.getAttackAnimationTick();
                hold(p, v, g.getOfferFlowerTick() > 0, "tut4", 0.9f, 3.3f, 0.6f);
                if (g.getOfferFlowerTick() == 0) p.hide("mohn");
            }
            case SnowGolem g -> {
                if (!g.hasPumpkin()) p.hide("muetze");
            }
            case Fox f -> {
                hold(p, v, f.isSleeping() || f.isSitting(), "tut1", 1.9f, 5.3f, 1);
                hold(p, v, f.isFaceplanted(), "tut2", 0.8f, 3.5f, 1);
                if (f.isPouncing()) at(p, v, "jagd1", 0.2f, 1);
                if (f.isSitting() && !f.isSleeping()) p.set("kopf", -10, 0, 0, 0.8f);
                p.aim("kopf", 0, 0, f.getHeadRollAngle(pt) * Mth.RAD_TO_DEG);
                if (f.isSleeping()) look = 0;
            }
            case Cat c -> {
                hold(p, v, c.isLying(), "tut4", 1.6f, 5.4f, 1);
                hold(p, v, c.isInSittingPose() && !c.isLying(), "tut1", 1.2f, 5, 1);
                if (c.isLying()) look = 0;
                p.hide("band");
            }
            case Panda a -> look = panda(p, a, v, pt);
            case PolarBear b -> {
                float s = b.getStandingAnimationScale(pt);
                if (s > 0) at(p, v, "tut1", 0.2f + 1.1f * s, FaunaAnimator.smooth(s * 3));
                if (v.before > 0.9f && s < v.before) FaunaAnimator.start(v, p.shape.clip("tut1"), 1.6f, 2.8f, false);
                v.before = s;
            }
            case Armadillo a -> {
                hold(p, v, a.shouldHideInShell(), "tut1", 1.1f, 3.6f, 2);
                if (a.shouldHideInShell()) look = 0;
            }
            case Sniffer s -> {
                float age = e.tickCount + pt, dig = state(s.diggingAnimationState, age), sniff = state(s.sniffingAnimationState, age), happy = state(s.feelingHappyAnimationState, age), scent = state(s.scentingAnimationState, age);
                if (dig >= 0) at(p, v, "tut0", Math.min(5.9f, dig), edge(dig, 6));
                else if (sniff >= 0) at(p, v, "tut2", sniff % 5, edge(sniff, 9));
                else if (happy >= 0) at(p, v, "tut3", happy % 3, edge(happy, 9));
                else if (scent >= 0) at(p, v, "tut2", 0.5f + scent % 4, edge(scent, 9));
                if (dig >= 0 || sniff >= 0) look = 0;
            }
            case Strider s -> hold(p, v, s.isSuffocating(), "tut0", 0.5f, 2.2f, 1);
            case Turtle u -> {
                hold(p, v, u.isLayingEgg(), "tut0", 0.6f, 5.8f, 1);
                if (!u.isLayingEgg()) p.hide("eier");
            }
            case Bee b -> {
                if (b.hasStung()) p.hide("stachel");
                float roll = b.getRollAmount(pt);
                if (roll > 0) p.aim("rumpf", 0, 0, 25 * roll * Mth.sin(t * 9));
            }
            case Allay a -> {
                hold(p, v, a.isDancing(), "tut0", 0.4f, 3.6f, 1);
                float spin = a.isSpinning() ? a.getSpinningProgress(pt) : 0;
                if (spin > 0) p.turn("rumpf", 0, 720 * spin, 0);
                p.hide("ding");
            }
            case Frog f -> {
                float age = e.tickCount + pt, tongue = state(f.tongueAnimationState, age), croak = state(f.croakAnimationState, age);
                if (tongue >= 0 && tongue < 1.5f) at(p, v, "tut0", 0.7f + tongue, edge(tongue, 1.5f));
                else if (croak >= 0 && croak < 2.8f) at(p, v, "tut1", croak, edge(croak, 2.8f));
            }
            case Axolotl a -> {
                hold(p, v, a.isPlayingDead(), "tut0", 1.4f, 4, 1);
                if (a.isPlayingDead()) look = 0;
            }
            case AbstractVillager i -> {
                hold(p, v, i.getUnhappyCounter() > 0, "tut3", 0.5f, 2, 1);
                hold(p, v, i instanceof WanderingTrader && i.isUsingItem(), "tut1", 1, 3.4f, 1);
                if (!i.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) p.hide("hut");
            }
            default -> {}
        }
        if (v.shot != null) {
            v.hold = null;
            v.bow = 0;
            FaunaAnimator.start(v, p.shape.clip(v.shot.clip), v.shot.from, v.shot.to, v.speed > 0.4f && p.shape.mesh.node("brust") >= 0);
            v.shot = null;
        }
        if (e instanceof HoglinBase h) {
            if (h.getAttackAnimationRemainingTicks() > v.before) FaunaAnimator.strike(p, v, kind, hash, e.tickCount);
            v.before = h.getAttackAnimationRemainingTicks();
        }
        if (e.isSleeping()) look = 0;
        if (kind.hits.length > 0 && !(e.getAttackAnim(pt) > 0) && v.act == null && touches(e)) FaunaAnimator.strike(p, v, kind, hash, e.tickCount);
        if (riding && !kind.afloat) sit(p);
        float sink = switch (kind) {
            case TURTLE -> e.isInWater() ? 7 : 0;
            case AXOLOTL -> e.isInWater() && v.moves ? 5 : 0;
            case PARROT -> ((Parrot) e).isFlying() ? 6 : 0;
            case BAT -> ((Bat) e).isResting() ? 5 : 0;
            default -> 0;
        };
        v.sink = v.age < 0.5f ? sink : v.sink + (sink - v.sink) * Math.min(1, v.dt * 6);
        p.move("rumpf", 0, v.sink, 0);
        p.shift += v.sink;
        v.look = Mth.clamp(v.look + (v.held() || v.clip.name.startsWith("tut") ? -v.dt : v.dt) * 3, 0, look);
    }

    private static boolean touches(Mob e) {
        Player near = Minecraft.getInstance().player;
        return near != null && near.hurtTime > 0 && near.hurtTime == near.hurtDuration && e.isAlive() && near.getLastDamageSource() != null && near.getLastDamageSource().getDirectEntity() == e;
    }

    private static void sit(FaunaPose p) {
        for (int i = 0; i < 2; i++) {
            p.set("ob" + i, -81, i == 0 ? 18 : -18, 0, 1);
            p.set("un" + i, 62, 0, 0, 1);
        }
    }

    static float state(AnimationState s, float age) {
        s.updateTime(age, 1);
        return s.isStarted() ? s.getAccumulatedTime() / 1000f : -1;
    }

    private static float edge(float t, float end) {
        return FaunaAnimator.smooth(Math.min(t / 0.15f + 0.1f, (end - t) / 0.25f));
    }

    static void at(FaunaPose p, Visual v, String clip, float time, float weight) {
        at(p, v, clip, time, weight, null);
    }

    private static void at(FaunaPose p, Visual v, String clip, float time, float weight, boolean[] only) {
        if (!p.shape.has(clip)) return;
        Clip c = p.shape.clip(clip);
        p.blend(c, time, weight, only, false);
        v.show(c, time, weight);
    }

    static void hold(FaunaPose p, Visual v, boolean on, String clip, float in, float out, float rate) {
        if (v.hold == null) {
            if (!on || !p.shape.has(clip)) return;
            v.hold = clip;
            v.holdTime = v.age < 0.5f ? in : 0;
            v.holdWeight = v.age < 0.5f ? 1 : 0;
            v.holdBack = false;
        } else if (!v.hold.equals(clip)) return;
        Clip c = p.shape.clip(clip);
        if (on) {
            v.holdTime = Math.min(out, v.holdTime) + (v.holdBack ? -v.dt : v.dt) * rate;
            if (v.holdTime >= out) v.holdBack = true;
            else if (v.holdTime <= in) v.holdBack = false;
            v.holdWeight = Math.min(1, v.holdWeight + v.dt * 6);
        } else {
            boolean early = v.holdTime < in * 0.6f;
            if (!early) v.holdTime = Math.max(v.holdTime, out) + v.dt;
            v.holdWeight = early ? v.holdWeight - v.dt * 5 : Math.min(v.holdWeight, (c.length - v.holdTime) / 0.25f);
            if (v.holdWeight <= 0) {
                v.hold = null;
                return;
            }
        }
        at(p, v, clip, v.holdTime, FaunaAnimator.smooth(v.holdWeight));
    }

    private static void warden(FaunaPose p, Warden w, Visual v, float age) {
        float roar = state(w.roarAnimationState, age), sniff = state(w.sniffAnimationState, age), emerge = state(w.emergeAnimationState, age), dig = state(w.diggingAnimationState, age), hit = state(w.attackAnimationState, age), boom = state(w.sonicBoomAnimationState, age);
        if (emerge >= 0 && emerge < 6.7f) at(p, v, "tut4", emerge * 5 / 6.7f, emerge > 6.2f ? (6.7f - emerge) * 2 : 1);
        else if (dig >= 0) at(p, v, "tut4", Math.max(0, 5 - dig), Math.min(1, dig * 3));
        else if (roar >= 0 && roar < 4.2f) at(p, v, "tut3", roar * 3.4f / 4.2f, edge(roar, 4.2f));
        else if (boom >= 0 && boom < 3.9f) at(p, v, "tut1", boom, edge(boom, 3.9f));
        else if (hit >= 0 && hit < 1.2f) {
            boolean both = (w.getId() + (int) ((age - hit * 20) / 7) & 1) == 0;
            at(p, v, both ? "tut2" : "tut0", (both ? 0.85f : 0.7f) + hit, edge(hit, 1.2f));
        } else if (sniff >= 0 && sniff < 4.2f) at(p, v, "steht1", 0.5f + sniff, edge(sniff, 4.2f));
    }

    private static void crossbow(FaunaPose p, Mob e, Visual v, float pt, String clip, float shot) {
        ItemStack bow = e.getMainHandItem();
        if (!(bow.getItem() instanceof CrossbowItem)) return;
        boolean loads = e.isUsingItem(), ready = CrossbowItem.isCharged(bow);
        if (loads) v.aim = Math.min(1, (e.getTicksUsingItem() + pt) / CrossbowItem.getChargeDuration(bow, e)) * (shot - 0.7f);
        else if (ready) v.aim = Math.min(shot - 0.1f, Math.max(v.aim, shot - 0.7f) + v.dt);
        v.bow = Mth.clamp(v.bow + (loads || ready && e.isAggressive() ? v.dt : -v.dt) / 0.25f, 0, 1);
        if (v.bow > 0 && v.act == null) at(p, v, clip, v.aim, FaunaAnimator.smooth(v.bow), v.speed > 0.4f ? p.shape.upper : null);
    }

    private static void weapon(FaunaPose p, Mob e, String bone, boolean fits) {
        if (!fits || e.isInvisible()) p.hide(bone);
    }

    private static void spells(FaunaPose p, SpellcasterIllager e, Visual v, float pt) {
        p.hide("armbrust");
        boolean calls = e.isCastingSpell();
        if (calls && v.spell == 0) {
            v.spell = e.getEntityData().get(IllagerSpellAccessor.nuclearsq$spell());
            v.spellTime = 0;
        } else if (v.spell != 0) v.spellTime += v.dt;
        if (v.spell != 0) {
            float close = 9;
            if (v.spell == 2) for (Player o : e.level().players()) close = Math.min(close, o.distanceTo(e));
            String clip = switch (v.spell) {
                case 1 -> "tut1";
                case 2 -> close < 3 ? "tut2" : "tut0";
                case 3 -> "tut3";
                case 4 -> "tut2";
                default -> "tut0";
            };
            float warm = v.spell == 3 ? 2 : 1, hit = switch (clip) {
                case "tut1" -> 2.03f;
                case "tut2" -> e instanceof Illusioner ? 2.03f : 0.83f;
                default -> 1.85f;
            };
            float length = p.shape.clip(clip).length, t = v.spellTime < warm ? v.spellTime * hit / warm : hit + v.spellTime - warm;
            if (t >= length) v.spell = calls ? v.spell : 0;
            else at(p, v, clip, t, edge(t, length));
        }
        hold(p, v, e.isCelebrating(), "steht1", 0.5f, 3, 1);
        boolean draws = e.isUsingItem();
        if (e.getMainHandItem().isEmpty()) return;
        if (draws) v.aim = Math.min(1, (e.getTicksUsingItem() + pt) / 20) * 1.7f;
        v.bow = Mth.clamp(v.bow + (draws ? v.dt : -v.dt) / 0.25f, 0, 1);
        if (v.bow > 0 && v.act == null && v.spell == 0) at(p, v, "tut1", v.aim, FaunaAnimator.smooth(v.bow), v.speed > 0.4f ? p.shape.upper : null);
    }

    private static void piglin(FaunaPose p, AbstractPiglin e, Visual v, float pt, float t) {
        ItemStack hand = e.getMainHandItem();
        if (e instanceof Piglin i) {
            crossbow(p, i, v, pt, "tut3", 1.9f);
            hold(p, v, i.getArmPose() == PiglinArmPose.ADMIRING_ITEM, "steht3", 1.2f, 4, 1);
            weapon(p, i, "armbrust", hand.getItem() instanceof CrossbowItem);
            weapon(p, i, "schwertg", hand.is(Items.GOLDEN_SWORD));
            if (i.isDancing()) {
                at(p, v, "geht3", t * 1.4f, 0.8f);
                p.aim("kopf", 0, 12 * Mth.sin(t * 9), 14 * Mth.sin(t * 4.5f));
                p.turn("arm_r", -70 - 25 * Mth.sin(t * 9), 0, 0);
                p.turn("arm_l", -70 + 25 * Mth.sin(t * 9), 0, 0);
            }
        } else weapon(p, e, "axt", hand.is(Items.GOLDEN_AXE));
        if (!e.getItemBySlot(EquipmentSlot.CHEST).isEmpty()) for (String s : new String[] {"kette", "sack", "panzer", "schulter_r", "schulter_l"}) p.hide(s);
        if (!e.getItemBySlot(EquipmentSlot.HEAD).isEmpty()) p.hide("reif");
    }

    private static void horse(FaunaPose p, AbstractHorse e, Visual v, float pt, String eat, String rear) {
        float stand = e.getStandAnim(pt), eats = e.getEatAnim(pt);
        if (stand > 0 && p.shape.has(rear)) at(p, v, rear, stand > v.before ? 0.2f + 0.8f * stand : 2.2f - 0.9f * stand, FaunaAnimator.smooth(stand * 2.5f));
        else if (stand > 0) p.turn("rumpf", -35 * stand, 0, 0);
        v.before = stand > 0 ? Math.max(v.before * 0.999f, stand) : 0;
        if (eats > 0 && stand <= 0) at(p, v, eat, 1.3f + (e.tickCount + pt) / 20 % 2.6f, FaunaAnimator.smooth(eats));
    }

    private static float panda(FaunaPose p, Panda e, Visual v, float pt) {
        if (!e.isSitting() || !e.getMainHandItem().is(Items.BAMBOO)) p.hide("bambus");
        if (e.isRolling()) {
            at(p, v, "tut1", (e.rollCounter + pt) / 32 * 2.4f, 1);
            return 0;
        }
        hold(p, v, e.isSneezing(), "tut2", 1.3f, 1.5f, 1.2f);
        hold(p, v, e.isOnBack(), "tut3", 0.9f, 5.2f, 1);
        hold(p, v, e.isSitting(), "tut0", 1, 4.2f, 1);
        return e.isOnBack() ? 0 : 1;
    }

    static void shot(LivingEntity e) {
        FaunaShot s = FaunaShot.of(e);
        if (s != null) FaunaAnimator.of(e).shot = s;
    }

    enum FaunaShot {
        WITCH("tut0", 0.5f, 2.4f), BLAZE("tut0", 1.75f, 3.3f), GHAST("tut0", 2.3f, 3.3f), CROSSBOW("tut0", 1.88f, 2.8f), SNOW("tut0", 0.55f, 1.8f), SHULKER("tut0", 1.18f, 2.6f), LLAMA("tut0", 0.82f, 1.8f), BREEZE("tut0", 1.05f, 2.5f), PIGLIN("tut3", 1.88f, 2.8f), ILLUSIONER("tut1", 1.88f, 2.8f);

        final String clip;
        final float from, to;

        FaunaShot(String clip, float from, float to) {
            this.clip = clip;
            this.from = from;
            this.to = to;
        }

        static FaunaShot of(LivingEntity e) {
            if (e instanceof Witch) return WITCH;
            if (e instanceof Blaze) return BLAZE;
            if (e instanceof Ghast) return GHAST;
            if (e instanceof Pillager) return CROSSBOW;
            if (e instanceof SnowGolem) return SNOW;
            if (e instanceof Shulker) return SHULKER;
            if (e instanceof Llama) return LLAMA;
            if (e instanceof Breeze) return BREEZE;
            if (e instanceof Piglin) return PIGLIN;
            return e instanceof Illusioner ? ILLUSIONER : null;
        }
    }
}
