package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.registry.ReactorRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class FuelRodWaterTests {
    private FuelRodWaterTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "rod_water", timeoutTicks = 100)
    public static void waterFlowsIntoFuelRods(GameTestHelper h) {
        BlockPos source = new BlockPos(3, 1, 7), rod1 = source.east(), rod2 = rod1.east(), head = rod2.east(), after = head.east();
        h.setBlock(rod1, ReactorRegistry.FUEL_ROD_BLOCK.get());
        h.setBlock(rod2, ReactorRegistry.FUEL_ROD_BLOCK_REINFORCED.get());
        h.setBlock(head, ReactorRegistry.FUEL_ROD_HEAD.get());
        h.setBlock(after, Blocks.AIR);
        h.setBlock(source, Blocks.WATER);
        h.succeedWhen(() -> {
            for (BlockPos p : new BlockPos[] {rod1, rod2, head}) {
                h.assertTrue(h.getLevel().getFluidState(h.absolutePos(p)).is(Fluids.WATER), "kein Wasser im Stab bei " + p);
            }
            h.assertTrue(h.getLevel().getFluidState(h.absolutePos(after)).is(Fluids.FLOWING_WATER)
                    || h.getLevel().getFluidState(h.absolutePos(after)).is(Fluids.WATER), "Wasser fliesst nicht aus dem Docker weiter");
        });
    }

    @GameTest(template = FLOOR, batch = "rod_cool", timeoutTicks = 200)
    public static void spentRodCoolsAndWaterShields(GameTestHelper h) {
        BlockPos dry = new BlockPos(6, 2, 6), wet = new BlockPos(3, 2, 3);
        for (int x = 2; x <= 4; x++) for (int y = 2; y <= 6; y++) for (int z = 2; z <= 4; z++) h.setBlock(new BlockPos(x, y, z), Blocks.WATER);
        h.setBlock(dry, ReactorRegistry.FUEL_ROD_BLOCK.get());
        h.setBlock(wet, ReactorRegistry.FUEL_ROD_BLOCK.get().defaultBlockState().setValue(com.sqc.nuclearsq.multiblock.Waterlog.WATERLOGGED, true));
        com.sqc.nuclearsq.reactor.FuelRodBlockEntity d = h.getBlockEntity(dry), w = h.getBlockEntity(wet);
        d.setRemaining(0);
        w.setRemaining(0);
        h.runAfterDelay(45, () -> {
            double a = com.sqc.nuclearsq.radiation.RadiationManager.emitted(h.getLevel(), h.absolutePos(dry));
            double b = com.sqc.nuclearsq.radiation.RadiationManager.emitted(h.getLevel(), h.absolutePos(wet));
            h.assertTrue(Math.abs(a - com.sqc.nuclearsq.radiation.RadiationValues.SPENT_ROD_SV_H) < 1e-6, "Stab an der Luft strahlt " + a);
            h.assertTrue(b == 0, "Stab unter 3 Bloecken Wasser strahlt " + b);
            h.assertTrue(!d.isCooled() && !w.isCooled(), "Stab sofort abgeklungen");
            var reg = h.getLevel().registryAccess();
            for (var be : new com.sqc.nuclearsq.reactor.FuelRodBlockEntity[] {d, w}) {
                net.minecraft.nbt.CompoundTag tag = be.saveWithoutMetadata(reg);
                tag.putDouble("cool", 0.99999);
                be.loadWithComponents(tag, reg);
            }
            h.runAfterDelay(45, () -> {
                h.assertTrue(d.isCooled(), "Stab an der Luft nicht abgeklungen");
                h.assertTrue(w.isCooled(), "Stab im Wasser nicht abgeklungen");
                h.succeed();
            });
        });
    }
}
