package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.weapon.SizeKnockback;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class SizeKnockbackTests {
    private SizeKnockbackTests() {}

    private static double push(GameTestHelper h, EntityType<? extends Mob> type) {
        Mob mob = h.spawnWithNoFreeWill(type, new Vec3(4, 3, 4));
        mob.setDeltaMovement(Vec3.ZERO);
        mob.knockback(0.4, 1, 0);
        double speed = mob.getDeltaMovement().horizontalDistance();
        mob.discard();
        return speed;
    }

    private static void near(double is, double should, String what) {
        if (Math.abs(is - should) > 0.01) throw new GameTestAssertException(what + " " + is + " statt " + should);
    }

    @GameTest(template = "floor")
    public static void knockbackFollowsSize(GameTestHelper h) {
        near(push(h, EntityType.ZOMBIE), 0.4, "Zombie");
        near(push(h, EntityType.CHICKEN), 0.8, "Huhn");
        near(push(h, EntityType.COW), 0.315, "Kuh");
        near(push(h, EntityType.IRON_GOLEM), 0, "Eisengolem");
        if (push(h, EntityType.CAVE_SPIDER) <= push(h, EntityType.SPIDER)) throw new GameTestAssertException("Höhlenspinne fliegt nicht weiter als Spinne");
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setDeltaMovement(Vec3.ZERO);
        p.knockback(0.4, 1, 0);
        near(p.getDeltaMovement().horizontalDistance(), 0.4, "Spieler");
        near(SizeKnockback.factor(p), 1.04, "Faktor Spieler");
        h.succeed();
    }
}
