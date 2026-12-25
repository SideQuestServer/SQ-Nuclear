package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.radiation.Contamination;
import com.sqc.nuclearsq.radiation.RadiationManager;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RadiationCommandTests {
    private RadiationCommandTests() {}

    @GameTest(template = "floor", batch = "rad_command_clear", timeoutTicks = 20)
    public static void clearRemovesRadiationInRadius(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        BlockPos in = h.absolutePos(new BlockPos(3, 2, 3));
        BlockPos out = in.offset(12, 0, 0);
        Contamination.add(lv, in, 0.01f);
        Contamination.add(lv, out, 0.01f);
        var pig = h.spawn(EntityType.PIG, new BlockPos(3, 2, 4));
        RadiationManager.setDose(pig, 2.0);
        try {
            RadiationManager.clear(lv, Vec3.atCenterOf(in), 5);
            if (Contamination.zones(lv).get(in) > 0) throw new GameTestAssertException("Verseuchung im Radius nicht entfernt");
            if (!(Contamination.zones(lv).get(out) > 0)) throw new GameTestAssertException("Verseuchung außerhalb entfernt");
            if (RadiationManager.doseOf(pig) > 0) throw new GameTestAssertException("Dosis nicht auf 0");
        } finally {
            RadiationManager.clear(lv, Vec3.atCenterOf(out), 1);
        }
        h.succeed();
    }

    @GameTest(template = "floor", batch = "rad_command_wreck", timeoutTicks = 100)
    public static void clearRemovesWreckRadiationButKeepsSources(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        BlockPos wreck = h.absolutePos(new BlockPos(2, 2, 2));
        BlockPos src = h.absolutePos(new BlockPos(5, 2, 5));
        lv.setBlockAndUpdate(wreck, com.sqc.nuclearsq.registry.BombRegistry.CORIUM.get().defaultBlockState());
        var item = new net.minecraft.world.entity.item.ItemEntity(lv, src.getX() + 0.5, src.getY(), src.getZ() + 0.5, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STICK));
        com.sqc.nuclearsq.radiation.ItemContamination.set(item.getItem(), 0.005f);
        lv.addFreshEntity(item);
        h.runAfterDelay(25, () -> {
            if (!RadiationManager.isActiveSource(lv, wreck)) throw new GameTestAssertException("Corium strahlt vorher nicht");
            RadiationManager.clear(lv, Vec3.atCenterOf(wreck), 8);
            if (com.sqc.nuclearsq.radiation.ItemContamination.get(item.getItem()) > 0) throw new GameTestAssertException("Item am Boden noch verseucht");
            RadiationManager.emit(lv, src, 0.001);
        });
        h.runAfterDelay(60, () -> {
            try {
                if (!NuclearConfig.radiationEnabled()) throw new GameTestAssertException("Strahlung wurde abgeschaltet");
                if (RadiationManager.isActiveSource(lv, wreck)) throw new GameTestAssertException("Corium strahlt weiter");
                if (!RadiationManager.isActiveSource(lv, src)) throw new GameTestAssertException("Neue Quelle strahlt nicht");
            } finally {
                item.discard();
                lv.removeBlock(wreck, false);
            }
            h.succeed();
        });
    }

    @GameTest(template = "floor", batch = "rad_command_off", timeoutTicks = 20)
    public static void disabledRadiationGivesNothing(GameTestHelper h) {
        ServerLevel lv = h.getLevel();
        ServerPlayer sp = AuditFixTests.testPlayer(h);
        BlockPos src = sp.blockPosition().offset(2, 0, 0);
        boolean was = NuclearConfig.RADIATION_ENABLED.get();
        NuclearConfig.RADIATION_ENABLED.set(false);
        try {
            RadiationManager.emit(lv, src, 1.0);
            Contamination.add(lv, src.above(), 0.01f);
            if (RadiationManager.rateAt(lv, sp.position()) != 0) throw new GameTestAssertException("Strahlung trotz radiationEnabled=false");
            if (!RadiationManager.immune(sp)) throw new GameTestAssertException("Spieler nicht geschützt");
            if (Contamination.zones(lv).get(src.above()) > 0) throw new GameTestAssertException("Neue Verseuchung trotz Abschaltung");
        } finally {
            NuclearConfig.RADIATION_ENABLED.set(was);
        }
        h.succeed();
    }
}
