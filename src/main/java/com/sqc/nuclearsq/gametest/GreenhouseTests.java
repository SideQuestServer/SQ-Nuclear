package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.GreenhouseCore;
import com.sqc.nuclearsq.machine.big.GreenhouseJoin;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class GreenhouseTests {
    private GreenhouseTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h) {
        return build(h, BigMachine.GREENHOUSE_SMALL);
    }

    private static BigMachineBlockEntity build(GameTestHelper h, BigMachine m) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 2, 1)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("kein BlockEntity");
        return be;
    }

    private static void supply(GameTestHelper h, BigMachineBlockEntity be) {
        h.onEachTick(() -> {
            be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false);
            be.tank("water_in").fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
        });
    }

    private static BlockPos freeSpot(GameTestHelper h, BigMachineBlockEntity be) {
        BlockPos p = be.machine().structure.world(be.getBlockPos(), be.formedRot(), 5, 0, 6);
        for (int y = 0; y < 5; y++) h.getLevel().setBlockAndUpdate(p.above(y), Blocks.AIR.defaultBlockState());
        return p;
    }

    @GameTest(template = FLOOR, batch = "greenhouse_auto_lock", timeoutTicks = 100)
    public static void autoHarvestOffUntilPowerAndSeeds(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        if (g == null) throw new GameTestAssertException("kein Gewaechshaus-Kern");
        if (g.auto()) throw new GameTestAssertException("Ernte-Automatik ist ab Werk an");
        g.setAuto(true);
        if (g.auto()) throw new GameTestAssertException("Automatik ohne Strom und Samen eingeschaltet");
        be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false);
        g.setAuto(true);
        if (g.auto()) throw new GameTestAssertException("Automatik ohne Samen eingeschaltet");
        g.seeds().insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 4), false);
        g.setAuto(true);
        if (!g.auto()) throw new GameTestAssertException("Automatik trotz Strom und Samen aus");
        g.setAuto(false);
        if (g.auto()) throw new GameTestAssertException("Automatik laesst sich nicht ausschalten");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "greenhouse_factor", timeoutTicks = 200)
    public static void factorNeedsWaterAndDoublesWithFertilizer(GameTestHelper h) {
        h.getLevel().setDayTime(1000L);
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
        h.runAfterDelay(20, () -> {
            if (!"no_water".equals(g.state()) || g.factor() != 0) throw new GameTestAssertException("ohne Wasser: " + g.state() + " Faktor " + g.factor());
            supply(h, be);
        });
        h.runAfterDelay(60, () -> {
            if (!"running".equals(g.state()) || g.factor() != 4) throw new GameTestAssertException("mit Wasser: " + g.state() + " Faktor " + g.factor());
            if (!GreenhouseCore.isFertilizer(new ItemStack(Items.BONE_MEAL)) || !GreenhouseCore.isFertilizer(new ItemStack(Items.WHEAT_SEEDS))) throw new GameTestAssertException("Duenger nicht erkannt");
            g.fertilizer().insertItem(0, new ItemStack(Items.BONE_MEAL, 2), false);
        });
        h.runAfterDelay(100, () -> {
            if (g.factor() != 8 || g.fertSeconds() <= 0) throw new GameTestAssertException("mit Duenger: Faktor " + g.factor() + ", " + g.fertSeconds() + " s");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_modules", timeoutTicks = 100)
    public static void growthModulesStackToFourAndCostPower(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        ItemStack mod = new ItemStack(com.sqc.nuclearsq.greenhouse.GreenhouseRegistry.GROWTH_MODULE.get(), 6);
        if (!g.moduleSlot().insertItem(0, new ItemStack(Items.WHEAT_SEEDS), true).is(Items.WHEAT_SEEDS)) throw new GameTestAssertException("Modul-Feld nimmt Samen");
        ItemStack rest = g.moduleSlot().insertItem(0, mod, false);
        if (g.modules() != 4 || rest.getCount() != 2) throw new GameTestAssertException("Module: " + g.modules() + ", Rest " + rest.getCount());
        if (g.moduleUse() != 4800) throw new GameTestAssertException("Mehrverbrauch " + g.moduleUse() + " statt 4800 FE/t");
        if (be.machine().energy.maxReceive() < be.machine().energy.use() * 2 + g.moduleUse()) throw new GameTestAssertException("Strom-Anschluss zu klein fuer 4 Module");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "greenhouse_night", timeoutTicks = 200)
    public static void nightGrowsLikeNormalPlants(GameTestHelper h) {
        h.getLevel().setDayTime(18000L);
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        supply(h, be);
        g.fertilizer().insertItem(0, new ItemStack(Items.BONE_MEAL, 2), false);
        h.runAfterDelay(80, () -> {
            int sec = g.fertSeconds();
            if (!"running".equals(g.state()) || g.factor() != 1) throw new GameTestAssertException("nachts: " + g.state() + " Faktor " + g.factor());
            h.runAfterDelay(40, () -> {
                if (g.fertSeconds() != sec) throw new GameTestAssertException("Duenger nachts verbraucht");
                h.getLevel().setDayTime(1000L);
                h.succeed();
            });
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_harvest", timeoutTicks = 300)
    public static void autoHarvestReplantsWheat(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        supply(h, be);
        BlockPos[] crop = new BlockPos[1];
        h.runAfterDelay(25, () -> {
            if (be.formedRot() < 0) throw new GameTestAssertException("Haus nicht geformt");
            crop[0] = freeSpot(h, be);
            h.getLevel().setBlockAndUpdate(crop[0].below(), Blocks.FARMLAND.defaultBlockState());
            h.getLevel().setBlockAndUpdate(crop[0], ((CropBlock) Blocks.WHEAT).getStateForAge(7));
            g.seeds().insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 4), false);
            g.setAuto(true);
            if (!g.auto()) throw new GameTestAssertException("Automatik nicht an");
        });
        h.succeedWhen(() -> {
            if (crop[0] == null) throw new GameTestAssertException("noch nicht gepflanzt");
            int wheat = 0;
            for (int i = 0; i < g.output().getSlots(); i++) if (g.output().getStackInSlot(i).is(Items.WHEAT)) wheat += g.output().getStackInSlot(i).getCount();
            if (wheat < 1) throw new GameTestAssertException("noch kein Weizen in der Ernte, Pflanzen " + g.plants() + ", reif " + g.ripe());
            var st = h.getLevel().getBlockState(crop[0]);
            if (!st.is(Blocks.WHEAT) || ((CropBlock) Blocks.WHEAT).isMaxAge(st)) throw new GameTestAssertException("nicht neu gepflanzt: " + st);
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_till", timeoutTicks = 300)
    public static void seedsGetPlantedOnGrassWithAutoOn(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        supply(h, be);
        BlockPos[] spot = new BlockPos[1];
        h.runAfterDelay(25, () -> {
            if (be.formedRot() < 0) throw new GameTestAssertException("Haus nicht geformt");
            spot[0] = freeSpot(h, be);
            h.getLevel().setBlockAndUpdate(spot[0].below(), Blocks.GRASS_BLOCK.defaultBlockState());
            g.seeds().insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 4), false);
        });
        h.runAfterDelay(80, () -> {
            if (g.hint() != 1) throw new GameTestAssertException("Hinweis Automatik aus fehlt: " + g.hint());
            if (h.getLevel().getBlockState(spot[0]).is(Blocks.WHEAT)) throw new GameTestAssertException("gepflanzt obwohl Automatik aus");
            g.setAuto(true);
            if (!g.auto() || g.hint() == 1) throw new GameTestAssertException("Automatik nicht an, Hinweis " + g.hint());
        });
        h.succeedWhen(() -> {
            if (spot[0] == null || !g.auto()) throw new GameTestAssertException("noch nicht bereit");
            if (!h.getLevel().getBlockState(spot[0].below()).is(Blocks.FARMLAND)) throw new GameTestAssertException("Gras nicht zu Ackerboden: " + h.getLevel().getBlockState(spot[0].below()));
            if (!h.getLevel().getBlockState(spot[0]).is(Blocks.WHEAT)) throw new GameTestAssertException("kein Weizen gepflanzt");
            if (!net.neoforged.neoforge.common.FarmlandWaterManager.hasBlockWaterTicket(h.getLevel(), spot[0].below())) throw new GameTestAssertException("Ackerboden nicht dauerhaft bewaessert");
            if (g.seeds().getStackInSlot(0).getCount() != 3) throw new GameTestAssertException("Samen nicht verbraucht: " + g.seeds().getStackInSlot(0));
        });
    }

    private static BlockPos cell(BigMachineBlockEntity be, int x, int y, int z) {
        return be.machine().structure.world(be.getBlockPos(), be.formedRot(), x, y, z);
    }

    private static void clear(GameTestHelper h, BlockPos ground, net.minecraft.world.level.block.Block soil, int up) {
        h.getLevel().setBlockAndUpdate(ground, soil.defaultBlockState());
        for (int y = 1; y <= up; y++) h.getLevel().setBlockAndUpdate(ground.above(y), Blocks.AIR.defaultBlockState());
    }

    @GameTest(template = FLOOR, batch = "greenhouse_tree", timeoutTicks = 300)
    public static void saplingsGetPlantedOnTreeSpot(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        supply(h, be);
        BlockPos[] ground = new BlockPos[1];
        h.runAfterDelay(25, () -> {
            ground[0] = cell(be, 3, -1, 2);
            clear(h, ground[0], Blocks.GRASS_BLOCK, 7);
            g.seeds().insertItem(0, new ItemStack(Items.OAK_SAPLING, 2), false);
            g.setAuto(true);
            if (!g.auto()) throw new GameTestAssertException("Automatik nicht an");
        });
        h.succeedWhen(() -> {
            if (ground[0] == null) throw new GameTestAssertException("noch nicht bereit");
            var st = h.getLevel().getBlockState(ground[0].above());
            if (!st.is(Blocks.OAK_SAPLING) && !st.is(Blocks.OAK_LOG)) throw new GameTestAssertException("kein Setzling gepflanzt: " + st);
            if (h.getLevel().getBlockState(ground[0]).is(Blocks.FARMLAND)) throw new GameTestAssertException("Baumplatz wurde Ackerboden");
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_melon", timeoutTicks = 300)
    public static void melonStemsKeepAFreeFieldBeside(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        supply(h, be);
        BlockPos[] row = new BlockPos[3];
        h.runAfterDelay(25, () -> {
            for (int i = 0; i < 3; i++) {
                row[i] = cell(be, 4 + i, -1, 5);
                clear(h, row[i], Blocks.FARMLAND, 3);
            }
            g.seeds().insertItem(0, new ItemStack(Items.MELON_SEEDS, 8), false);
            g.setAuto(true);
        });
        h.succeedWhen(() -> {
            if (row[2] == null) throw new GameTestAssertException("noch nicht bereit");
            boolean a = h.getLevel().getBlockState(row[0].above()).is(Blocks.MELON_STEM);
            boolean b = h.getLevel().getBlockState(row[1].above()).is(Blocks.MELON_STEM);
            boolean c = h.getLevel().getBlockState(row[2].above()).is(Blocks.MELON_STEM);
            if (b) throw new GameTestAssertException("Stiel direkt neben Stiel gepflanzt");
            if (!a || !c) throw new GameTestAssertException("Stiele fehlen: " + a + " " + c);
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_join", timeoutTicks = 200)
    public static void neighboursJoinUpToFive(GameTestHelper h) {
        BigMachine m = BigMachine.GREENHOUSE_MINI;
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 2, 1)).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        BlockPos x = m.structure.world(BlockPos.ZERO, 0, 1, 0, 0).subtract(m.structure.world(BlockPos.ZERO, 0, 0, 0, 0));
        BigMachineBlockEntity[] all = new BigMachineBlockEntity[6];
        for (int k = 0; k < 6; k++) {
            BlockPos c = ctrl.offset(x.getX() * m.w * k, 0, x.getZ() * m.w * k);
            h.getLevel().setChunkForced(c.getX() >> 4, c.getZ() >> 4, true);
            for (int yy = 0; yy < m.h; yy++) for (int xx = 0; xx < m.w; xx++) for (int zz = 0; zz < m.d; zz++) h.getLevel().setBlockAndUpdate(m.structure.world(c, 0, xx, yy, zz), Blocks.AIR.defaultBlockState());
            for (MultiblockStructure.Cell cell : m.structure.cells(c, 0)) h.getLevel().setBlockAndUpdate(cell.pos(), cell.block().defaultBlockState());
            if (!(h.getLevel().getBlockEntity(c) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException("kein BlockEntity " + k);
            all[k] = be;
        }
        h.succeedWhen(() -> {
            for (BigMachineBlockEntity be : all) if (!be.isFormed()) throw new GameTestAssertException("nicht geformt");
            if (GreenhouseJoin.openSide(h.getLevel(), all[0], false)) throw new GameTestAssertException("linke Aussenwand offen");
            for (int k = 0; k < 4; k++) {
                if (!GreenhouseJoin.openSide(h.getLevel(), all[k], true) || !GreenhouseJoin.openSide(h.getLevel(), all[k + 1], false))
                    throw new GameTestAssertException("Wand zwischen " + k + " und " + (k + 1) + " zu");
            }
            if (GreenhouseJoin.openSide(h.getLevel(), all[4], true) || GreenhouseJoin.openSide(h.getLevel(), all[5], false))
                throw new GameTestAssertException("sechstes Haus angekoppelt");
            BlockPos wall = m.structure.world(all[0].getBlockPos(), all[0].formedRot(), m.w - 1, 2, 2);
            if (!h.getLevel().getBlockState(wall).getCollisionShape(h.getLevel(), wall).isEmpty()) throw new GameTestAssertException("offene Wand hat Kollision");
            BlockPos outer = m.structure.world(all[0].getBlockPos(), all[0].formedRot(), 0, 2, 2);
            if (h.getLevel().getBlockState(outer).getCollisionShape(h.getLevel(), outer).isEmpty()) throw new GameTestAssertException("Aussenwand ohne Kollision");
            for (BigMachineBlockEntity be : all) h.getLevel().setChunkForced(be.getBlockPos().getX() >> 4, be.getBlockPos().getZ() >> 4, false);
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_mini", timeoutTicks = 400)
    public static void miniPlantsNineFields(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.GREENHOUSE_MINI);
        GreenhouseCore g = be.greenhouse();
        supply(h, be);
        h.runAfterDelay(25, () -> {
            if (be.formedRot() < 0) throw new GameTestAssertException("Mini-Haus nicht geformt");
            for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) clear(h, cell(be, x, -1, z), Blocks.GRASS_BLOCK, 3);
            g.seeds().insertItem(0, new ItemStack(Items.WHEAT_SEEDS, 16), false);
            g.setAuto(true);
        });
        h.succeedWhen(() -> {
            if (!g.auto()) throw new GameTestAssertException("Automatik aus");
            int planted = 0;
            for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) if (h.getLevel().getBlockState(cell(be, x, 0, z)).is(Blocks.WHEAT)) planted++;
            if (planted != 9) throw new GameTestAssertException("erst " + planted + " von 9 Feldern");
            if (g.seeds().getStackInSlot(0).getCount() != 7) throw new GameTestAssertException("Samen: " + g.seeds().getStackInSlot(0));
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_fruit", timeoutTicks = 300)
    public static void fruitStaysInsideTheHouse(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.GREENHOUSE_MINI);
        supply(h, be);
        BlockPos[] spot = new BlockPos[2];
        h.runAfterDelay(25, () -> {
            if (be.formedRot() < 0) throw new GameTestAssertException("Mini-Haus nicht geformt");
            BlockPos stem = cell(be, 2, 0, 1), door = cell(be, 2, 0, 0);
            clear(h, stem.below(), Blocks.FARMLAND, 3);
            h.getLevel().setBlockAndUpdate(door.below(), Blocks.GRASS_BLOCK.defaultBlockState());
            Direction d = Direction.fromDelta(door.getX() - stem.getX(), 0, door.getZ() - stem.getZ());
            h.getLevel().setBlock(stem, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState().setValue(net.minecraft.world.level.block.AttachedStemBlock.FACING, d), 2);
            h.getLevel().setBlock(door, Blocks.PUMPKIN.defaultBlockState(), 2);
            spot[0] = stem;
            spot[1] = door;
        });
        h.succeedWhen(() -> {
            if (spot[1] == null) throw new GameTestAssertException("noch nicht bereit");
            if (h.getLevel().getBlockState(spot[1]).is(Blocks.PUMPKIN)) throw new GameTestAssertException("Kuerbis liegt noch in der Tuer");
            if (!h.getLevel().getBlockState(spot[0]).is(Blocks.PUMPKIN_STEM)) throw new GameTestAssertException("Stiel nicht zurueckgesetzt: " + h.getLevel().getBlockState(spot[0]));
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_snow", timeoutTicks = 300)
    public static void snowInsideGetsCleared(GameTestHelper h) {
        BigMachineBlockEntity be = build(h);
        supply(h, be);
        BlockPos[] ground = new BlockPos[1];
        h.runAfterDelay(25, () -> {
            if (be.formedRot() < 0) throw new GameTestAssertException("Haus nicht geformt");
            ground[0] = cell(be, 3, -1, 3);
            clear(h, ground[0], Blocks.GRASS_BLOCK, 3);
            h.getLevel().setBlockAndUpdate(ground[0].above(), Blocks.SNOW.defaultBlockState());
            h.getLevel().setBlockAndUpdate(cell(be, 4, -1, 3), Blocks.SNOW_BLOCK.defaultBlockState());
        });
        h.succeedWhen(() -> {
            if (ground[0] == null) throw new GameTestAssertException("noch nicht bereit");
            if (!h.getLevel().getBlockState(ground[0].above()).isAir()) throw new GameTestAssertException("Schnee liegt noch: " + h.getLevel().getBlockState(ground[0].above()));
            if (!h.getLevel().getBlockState(cell(be, 4, -1, 3)).is(Blocks.DIRT)) throw new GameTestAssertException("Schneeblock nicht zu Erde");
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_idle", timeoutTicks = 300)
    public static void noPowerWithoutPlants(GameTestHelper h) {
        h.getLevel().setDayTime(1000L);
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        h.onEachTick(() -> be.tank("water_in").fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE));
        int max = be.energy().getMaxEnergyStored();
        be.energy().setStored(max);
        BlockPos[] ground = new BlockPos[1];
        h.runAfterDelay(100, () -> {
            if (be.energy().getEnergyStored() != max || "no_power".equals(g.state())) throw new GameTestAssertException("ohne Pflanzen Strom verbraucht: " + be.energy().getEnergyStored() + "/" + max + " " + g.state());
            ground[0] = cell(be, 3, -1, 3);
            clear(h, ground[0], Blocks.FARMLAND, 3);
            h.getLevel().setBlockAndUpdate(ground[0].above(), Blocks.WHEAT.defaultBlockState());
        });
        h.runAfterDelay(200, () -> {
            if (be.energy().getEnergyStored() >= max) throw new GameTestAssertException("mit Pflanze kein Strom verbraucht");
            h.succeed();
        });
    }
    private static void flowerBed(GameTestHelper h, BlockPos mother) {
        clear(h, mother.below(), Blocks.FARMLAND, 3);
        for (Direction d : Direction.Plane.HORIZONTAL) clear(h, mother.relative(d).below(), Blocks.FARMLAND, 3);
    }

    private static boolean bloomed(GameTestHelper h, BlockPos mother, net.minecraft.world.level.block.Block b) {
        for (Direction d : Direction.Plane.HORIZONTAL) if (h.getLevel().getBlockState(mother.relative(d)).is(b)) return true;
        return false;
    }

    private static void fastTicks(GameTestHelper h, int speed) {
        h.getLevel().getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING).set(speed, h.getLevel().getServer());
    }

    private static BlockPos bed(GameTestHelper h, BigMachineBlockEntity be, int cx, int cz, int r, net.minecraft.world.level.block.Block soil) {
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) clear(h, cell(be, x, -1, z), soil, 3);
        return cell(be, cx, 0, cz);
    }

    private static int count(GameTestHelper h, BigMachineBlockEntity be, int cx, int cz, int r, net.minecraft.world.level.block.Block b) {
        int n = 0;
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) if (h.getLevel().getBlockState(cell(be, x, 0, z)).is(b)) n++;
        return n;
    }

    private static int out(GreenhouseCore g, net.minecraft.world.item.Item item) {
        int n = 0;
        for (int i = 0; i < g.output().getSlots(); i++) if (g.output().getStackInSlot(i).is(item)) n += g.output().getStackInSlot(i).getCount();
        return n;
    }

    @GameTest(template = FLOOR, batch = "greenhouse_flowers", timeoutTicks = 1200)
    public static void flowersSpreadWithoutAuto(GameTestHelper h) {
        h.getLevel().setDayTime(1000L);
        BigMachineBlockEntity be = build(h);
        supply(h, be);
        BlockPos[] spot = new BlockPos[2];
        h.runAfterDelay(25, () -> {
            if (be.formedRot() < 0) throw new GameTestAssertException("Haus nicht geformt");
            spot[0] = bed(h, be, 3, 3, 2, Blocks.FARMLAND);
            spot[1] = cell(be, 7, 0, 9);
            flowerBed(h, spot[1]);
            h.getLevel().setBlockAndUpdate(spot[0], Blocks.DANDELION.defaultBlockState());
            net.minecraft.world.level.block.DoublePlantBlock.placeAt(h.getLevel(), Blocks.PEONY.defaultBlockState(), spot[1], 3);
            fastTicks(h, 300);
        });
        h.succeedWhen(() -> {
            if (spot[0] == null) throw new GameTestAssertException("noch nicht bereit");
            int n = count(h, be, 3, 3, 2, Blocks.DANDELION);
            if (n < GreenhouseCore.SPREAD_MAX) throw new GameTestAssertException("erst " + n + " Loewenzahn");
            if (!bloomed(h, spot[1], Blocks.PEONY)) throw new GameTestAssertException("keine neue Pfingstrose");
            if (out(be.greenhouse(), Items.DANDELION) > 0) throw new GameTestAssertException("geerntet obwohl Automatik aus");
            fastTicks(h, 3);
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_flowers_auto", timeoutTicks = 1200)
    public static void flowersGetThinnedToOne(GameTestHelper h) {
        h.getLevel().setDayTime(1000L);
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        supply(h, be);
        BlockPos[] spot = new BlockPos[1];
        h.runAfterDelay(25, () -> {
            if (be.formedRot() < 0) throw new GameTestAssertException("Haus nicht geformt");
            spot[0] = bed(h, be, 5, 6, 2, Blocks.FARMLAND);
            h.getLevel().setBlockAndUpdate(spot[0], Blocks.POPPY.defaultBlockState());
            if (!GreenhouseCore.plantable(new ItemStack(Items.POPPY)) || !GreenhouseCore.plantable(new ItemStack(Items.PEONY))) throw new GameTestAssertException("Blumen nicht als Saat erkannt");
            g.seeds().insertItem(0, new ItemStack(Items.POPPY, 1), false);
            g.setAuto(true);
            if (!g.auto()) throw new GameTestAssertException("Automatik nicht an");
            fastTicks(h, 300);
        });
        h.succeedWhen(() -> {
            if (spot[0] == null) throw new GameTestAssertException("noch nicht bereit");
            int poppy = out(g, Items.POPPY);
            if (poppy < GreenhouseCore.SPREAD_MAX - 1) throw new GameTestAssertException("erst " + poppy + " Mohn in der Ernte");
            if (count(h, be, 5, 6, 2, Blocks.POPPY) < 1) throw new GameTestAssertException("keine Blume stehen gelassen");
            fastTicks(h, 3);
        });
    }

    @GameTest(template = FLOOR, batch = "greenhouse_sand_mushroom", timeoutTicks = 1200)
    public static void cactusSugarCaneAndMushroomsGrow(GameTestHelper h) {
        h.getLevel().setDayTime(1000L);
        BigMachineBlockEntity be = build(h);
        GreenhouseCore g = be.greenhouse();
        supply(h, be);
        BlockPos[] spot = new BlockPos[3];
        h.runAfterDelay(25, () -> {
            if (be.formedRot() < 0) throw new GameTestAssertException("Haus nicht geformt");
            spot[0] = cell(be, 3, 0, 3);
            for (BlockPos q : new BlockPos[] {cell(be, 3, -2, 3), cell(be, 4, -2, 3), cell(be, 7, -2, 3)})
                h.getLevel().setBlockAndUpdate(q, Blocks.STONE.defaultBlockState());
            clear(h, spot[0].below(), Blocks.SAND, 3);
            clear(h, cell(be, 4, -1, 3), Blocks.WATER, 3);
            spot[1] = cell(be, 7, 0, 3);
            clear(h, spot[1].below(), Blocks.SAND, 3);
            for (Direction d : Direction.Plane.HORIZONTAL) clear(h, spot[1].relative(d).below(), Blocks.STONE, 3);
            spot[2] = bed(h, be, 6, 9, 1, Blocks.PODZOL);
            for (net.minecraft.world.item.Item i : new net.minecraft.world.item.Item[] {Items.CACTUS, Items.SUGAR_CANE, Items.BROWN_MUSHROOM, Items.RED_MUSHROOM})
                if (!GreenhouseCore.plantable(new ItemStack(i))) throw new GameTestAssertException(i + " nicht als Saat erkannt");
            g.seeds().insertItem(0, new ItemStack(Items.SUGAR_CANE, 4), false);
            g.seeds().insertItem(1, new ItemStack(Items.CACTUS, 4), false);
            g.seeds().insertItem(2, new ItemStack(Items.BROWN_MUSHROOM, 4), false);
            g.setAuto(true);
            if (!g.auto()) throw new GameTestAssertException("Automatik nicht an");
            fastTicks(h, 300);
        });
        h.succeedWhen(() -> {
            if (spot[0] == null) throw new GameTestAssertException("noch nicht bereit");
            if (!h.getLevel().getBlockState(spot[0]).is(Blocks.SUGAR_CANE)) throw new GameTestAssertException("kein Zuckerrohr auf Sand am Wasser");
            if (!h.getLevel().getBlockState(spot[1]).is(Blocks.CACTUS)) throw new GameTestAssertException("kein Kaktus auf Sand");
            if (out(g, Items.SUGAR_CANE) < 1) throw new GameTestAssertException("kein Zuckerrohr geerntet");
            if (out(g, Items.CACTUS) < 1) throw new GameTestAssertException("kein Kaktus geerntet");
            if (out(g, Items.BROWN_MUSHROOM) < GreenhouseCore.SPREAD_MAX - 1) throw new GameTestAssertException("erst " + out(g, Items.BROWN_MUSHROOM) + " Pilze geerntet");
            if (count(h, be, 6, 9, 6, Blocks.BROWN_MUSHROOM) < 1) throw new GameTestAssertException("kein Pilz stehen gelassen");
            fastTicks(h, 3);
        });
    }

    private static net.minecraft.world.item.Item click(GameTestHelper h, BlockPos at, net.minecraft.world.item.Item held) {
        net.minecraft.world.entity.player.Player p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        net.minecraft.world.InteractionHand hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        p.setItemInHand(hand, new ItemStack(held));
        h.getLevel().getBlockState(at).useItemOn(p.getItemInHand(hand), h.getLevel(), p, hand,
                new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at), Direction.UP, at, false));
        return p.getItemInHand(hand).getItem();
    }

    @GameTest(template = FLOOR, batch = "greenhouse_bucket", timeoutTicks = 100)
    public static void waterBucketFillsByHand(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, BigMachine.GREENHOUSE_MINI);
        h.runAfterDelay(20, () -> {
            var tank = be.tank("water_in");
            BlockPos ctrl = be.getBlockPos();
            BlockPos port = be.machine().structure.world(ctrl, be.formedRot(), 1, 0, 4);
            tank.setFluid(FluidStack.EMPTY);
            for (BlockPos at : new BlockPos[] {ctrl, port}) {
                int before = tank.getFluidAmount();
                if (click(h, at, Items.WATER_BUCKET) != Items.BUCKET || tank.getFluidAmount() != before + 1000) throw new GameTestAssertException("Eimer fuellt nicht: " + tank.getFluidAmount());
                if (click(h, at, Items.BUCKET) != Items.BUCKET || click(h, at, Items.LAVA_BUCKET) != Items.LAVA_BUCKET
                        || tank.getFluidAmount() != before + 1000) throw new GameTestAssertException("Falscher Eimer aendert den Tank: " + tank.getFluidAmount());
            }
            int almost = tank.getCapacity() - 500;
            tank.setFluid(new FluidStack(Fluids.WATER, almost));
            if (click(h, ctrl, Items.WATER_BUCKET) != Items.WATER_BUCKET || tank.getFluidAmount() != almost) throw new GameTestAssertException("Voller Tank nimmt Eimer: " + tank.getFluidAmount());
            h.succeed();
        });
    }
}
