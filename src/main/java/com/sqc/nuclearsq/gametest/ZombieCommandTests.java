package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.undead.UndeadEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ZombieCommandTests {
    private ZombieCommandTests() {}

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException(what);
    }

    private static void run(GameTestHelper h, String command) {
        var server = h.getLevel().getServer();
        server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(h.getLevel())
                .withPosition(Vec3.atBottomCenterOf(h.absolutePos(new BlockPos(4, 2, 4)))).withPermission(2), command);
    }

    private static int zombies(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(UndeadEntity.class, new AABB(h.absolutePos(new BlockPos(4, 2, 4))).inflate(48)).size();
    }

    @GameTest(template = "floor", batch = "zombie_command_horde", timeoutTicks = 20)
    public static void hordeSpawnsAndClearRemovesOnlyOurs(GameTestHelper h) {
        var server = h.getLevel().getServer();
        Difficulty was = h.getLevel().getDifficulty();
        server.setDifficulty(Difficulty.NORMAL, true);
        try {
            var husk = h.spawn(EntityType.ZOMBIE, new BlockPos(3, 2, 3));
            run(h, "nuclearsq zombies horde 5");
            check(zombies(h) == 5, "Horde hat " + zombies(h) + " statt 5");
            run(h, "nuclearsq zombies clear 48");
            check(zombies(h) == 0, "noch " + zombies(h) + " Zombies da");
            check(husk.isAlive() && !husk.isRemoved(), "normaler Zombie wurde entfernt");
            husk.discard();
        } finally {
            server.setDifficulty(was, true);
        }
        h.succeed();
    }

    @GameTest(template = "floor", batch = "zombie_command_spawn", timeoutTicks = 20)
    public static void spawnSwitchChangesConfig(GameTestHelper h) {
        boolean was = NuclearConfig.UNDEAD_SPAWN.get();
        try {
            run(h, "nuclearsq zombies spawn off");
            check(!NuclearConfig.UNDEAD_SPAWN.get(), "aus wirkt nicht");
            run(h, "nuclearsq zombies spawn on");
            check(NuclearConfig.UNDEAD_SPAWN.get(), "an wirkt nicht");
        } finally {
            NuclearConfig.UNDEAD_SPAWN.set(was);
            NuclearConfig.UNDEAD_SPAWN.save();
        }
        h.succeed();
    }

    @GameTest(template = "floor", batch = "zombie_command_info", timeoutTicks = 20)
    public static void radiationInfoRuns(GameTestHelper h) {
        var p = AuditFixTests.testPlayer(h);
        int[] ok = {0};
        h.getLevel().getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack().withPermission(2).withCallback((s, r) -> ok[0] = s ? r : 0), "nuclearsq radiation info");
        check(ok[0] == 1, "radiation info schlägt fehl");
        h.succeed();
    }
}
