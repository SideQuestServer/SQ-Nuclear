package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.KitRegistry;
import com.sqc.nuclearsq.kit.LegacyPump;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class LegacyPumpTests {
    private LegacyPumpTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "legacy_pump", timeoutTicks = 60)
    public static void oldPumpBecomesKitInChest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MachineKits.Placement pl = MachineKits.placement(MachineKits.def(BigMachine.MAIN_COOLANT_PUMP.id), h.absolutePos(new BlockPos(2, 2, 2)), Direction.SOUTH);
        MachineKits.place(level, pl);
        BlockPos ctrl = pl.anchor();
        if (!LegacyPump.convert(level, ctrl)) throw new GameTestAssertException("Pumpe nicht umgewandelt");
        for (MultiblockStructure.Cell c : pl.cells()) {
            if (c.ok(level.getBlockState(c.pos()))) throw new GameTestAssertException("Bauteil bleibt bei " + c.pos());
        }
        for (BlockPos p : pl.shellCells()) {
            if (pl.def().shell() != null && level.getBlockState(p).is(pl.def().shell())) throw new GameTestAssertException("Huelle bleibt bei " + p);
        }
        for (BlockPos p : BlockPos.betweenClosed(ctrl.offset(-3, -1, -3), ctrl.offset(3, 6, 3))) {
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest
                    && chest.getItem(0).is(KitRegistry.KITS.get(BigMachine.MAIN_COOLANT_PUMP.id).get())) {
                h.succeed();
                return;
            }
        }
        throw new GameTestAssertException("Keine Kiste mit Pumpen-Kit");
    }
}
