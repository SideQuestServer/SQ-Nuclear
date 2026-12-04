package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.LegacyRods;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.reactor.FuelRodHeadBlock;
import com.sqc.nuclearsq.reactor.ReactorProps;
import com.sqc.nuclearsq.registry.ReactorRegistry;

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
public final class LegacyRodsTests {
    private LegacyRodsTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "legacy_rods", timeoutTicks = 80)
    public static void oldRodGoesIntoChest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MachineKits.Placement pl = MachineKits.placement(MachineKits.def(BigMachine.CONTROL_ROD_DRIVE.id), h.absolutePos(new BlockPos(2, 2, 2)), Direction.SOUTH);
        MachineKits.place(level, pl);
        if (!(level.getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("kein Controller");
        h.runAfterDelay(25, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("Antrieb nicht aufgebaut");
            BlockPos head = be.rodBase(be.shafts()[4]).above(be.inletY() - 1 + FuelRodHeadBlock.ROD_BLOCKS);
            BlockPos fresh = be.rodBase(be.shafts()[0]).above(be.inletY() + FuelRodHeadBlock.ROD_BLOCKS);
            for (BlockPos top : new BlockPos[] {head, fresh}) {
                for (int i = 1; i <= FuelRodHeadBlock.ROD_BLOCKS; i++) {
                    level.setBlockAndUpdate(top.below(i), ReactorRegistry.FUEL_ROD_BLOCK.get().defaultBlockState().setValue(ReactorProps.ROD_FORMED, true));
                }
                level.setBlockAndUpdate(top, ReactorRegistry.FUEL_ROD_HEAD.get().defaultBlockState().setValue(ReactorProps.ROD_FORMED, true));
            }
            if (LegacyRods.convert(level, pl.anchor()) != 1) throw new GameTestAssertException("Alter Stab nicht abgebaut");
            for (int i = 0; i <= FuelRodHeadBlock.ROD_BLOCKS; i++) {
                if (level.getBlockState(head.below(i)).getBlock() instanceof FuelRodHeadBlock
                        || level.getBlockState(head.below(i)).is(ReactorRegistry.FUEL_ROD_BLOCK.get())) throw new GameTestAssertException("Stabteil bleibt bei " + head.below(i));
            }
            if (!level.getBlockState(fresh).is(ReactorRegistry.FUEL_ROD_HEAD.get())) throw new GameTestAssertException("Richtig sitzender Stab wurde abgebaut");
            if (!level.getBlockState(head.below(FuelRodHeadBlock.ROD_BLOCKS)).is(be.machine().shellBlock())) throw new GameTestAssertException("Deckel oben nicht wieder geschlossen");
            int count = 0;
            for (BlockPos p : BlockPos.betweenClosed(pl.anchor().offset(-3, -1, -3), pl.anchor().offset(3, 12, 3))) {
                if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) {
                    for (int s = 0; s < chest.getContainerSize(); s++) count += chest.getItem(s).getCount();
                }
            }
            if (count != 1 + FuelRodHeadBlock.ROD_BLOCKS) throw new GameTestAssertException("Kiste enthaelt " + count + " Teile, erwartet " + (1 + FuelRodHeadBlock.ROD_BLOCKS));
            h.succeed();
        });
    }
}
