package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigCrafter;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.registry.ModDamageTypes;
import com.sqc.nuclearsq.reprocessing.ReprocessingRecipe;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class SawmillTests {
    private SawmillTests() {}

    private static final String FLOOR = "floor";

    private static BigMachineBlockEntity build(GameTestHelper h, int rot) {
        BigMachine m = BigMachine.SAWMILL;
        BlockPos ctrl = h.absolutePos(new BlockPos(5, 4, 5)).subtract(m.structure.world(BlockPos.ZERO, rot, 2, 0, 1));
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, rot)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity be)) throw new GameTestAssertException(m.id + ": kein BlockEntity");
        return be;
    }

    private static void power(GameTestHelper h, BigMachineBlockEntity be) {
        h.onEachTick(() -> be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false));
    }

    private static Item own(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id));
    }

    private static int count(BigMachineBlockEntity be, Item item) {
        int got = 0;
        for (int i = 1; i < be.items().getSlots(); i++) if (be.items().getStackInSlot(i).is(item)) got += be.items().getStackInSlot(i).getCount();
        return got;
    }

    @GameTest(template = FLOOR, batch = "sawmill_logs", timeoutTicks = 400)
    public static void sawmillCutsBirchLogs(GameTestHelper h) {
        BigMachineBlockEntity be = build(h, 0);
        power(h, be);
        be.items().setStackInSlot(0, new ItemStack(Items.BIRCH_LOG, 2));
        h.runAfterDelay(300, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("Holzmuehle nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            if (count(be, Items.BIRCH_PLANKS) != 12) throw new GameTestAssertException(count(be, Items.BIRCH_PLANKS) + " statt 12 Bretter (Zustand " + be.crafter().status() + ")");
            if (count(be, own("sawdust_sqc")) != 2) throw new GameTestAssertException(count(be, own("sawdust_sqc")) + " statt 2 Saegemehl");
            if (!be.shown().is(Items.BIRCH_LOG)) throw new GameTestAssertException("Gezeigtes Material: " + be.shown());
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "sawmill_recipes")
    public static void sawmillTakesEveryWood(GameTestHelper h) {
        for (var log : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.LOGS)) expect(h, log.value(), 6, own("sawdust_sqc"));
        for (var planks : BuiltInRegistries.ITEM.getTagOrEmpty(ItemTags.PLANKS)) expect(h, planks.value(), 3, null);
        expect(h, Items.BAMBOO_BLOCK, 3, own("sawdust_sqc"));
        for (Item none : new Item[] {Items.STICK, Items.PAPER, own("sawdust_sqc"), own("wood_briquette_sqc"), Items.STONE})
            if (BigCrafter.findReprocessing(h.getLevel(), BigMachine.SAWMILL, new ItemStack(none)) != null) throw new GameTestAssertException(none + " darf kein Rezept haben");
        ReprocessingRecipe paper = BigCrafter.findReprocessing(h.getLevel(), BigMachine.PLATE_MILL, new ItemStack(own("sawdust_sqc"), 4));
        if (paper == null || paper.count() != 4 || !paper.results().get(0).stack().is(Items.PAPER)) throw new GameTestAssertException("Walzwerk macht kein Papier aus Saegemehl");
        ReprocessingRecipe compost = BigCrafter.findReprocessing(h.getLevel(), BigMachine.COMPOSTER, new ItemStack(own("sawdust_sqc"), 8));
        if (compost == null || compost.count() != 8) throw new GameTestAssertException("Komposter nimmt kein Saegemehl");
        int dust = new ItemStack(own("sawdust_sqc")).getBurnTime(RecipeType.SMELTING), pressed = new ItemStack(own("wood_briquette_sqc")).getBurnTime(RecipeType.SMELTING);
        if (dust != 100 || pressed != 800) throw new GameTestAssertException("Brenndauer " + dust + " und " + pressed);
        h.succeed();
    }

    private static void expect(GameTestHelper h, Item in, int n, Item extra) {
        ReprocessingRecipe r = BigCrafter.findReprocessing(h.getLevel(), BigMachine.SAWMILL, new ItemStack(in));
        if (r == null) throw new GameTestAssertException("Kein Rezept fuer " + in);
        if (r.time() != BigCrafter.SAW_TIME || r.energyPerTick() != BigCrafter.SAW_FE) throw new GameTestAssertException(in + ": " + r.time() + " Ticks, " + r.energyPerTick() + " FE/t");
        if (r.results().get(0).stack().getCount() != n) throw new GameTestAssertException(in + ": " + r.results().get(0).stack());
        if (r.results().size() != (extra == null ? 1 : 2) || extra != null && !r.results().get(1).stack().is(extra)) throw new GameTestAssertException(in + ": falsche Beigabe");
    }

    @GameTest(template = FLOOR, batch = "sawmill_hurt_0", timeoutTicks = 400)
    public static void sawmillHurtsOnlyWhileRunning(GameTestHelper h) {
        hurt(h, 0);
    }

    @GameTest(template = FLOOR, batch = "sawmill_hurt_1", timeoutTicks = 400)
    public static void sawmillHurtsWhenTurned(GameTestHelper h) {
        hurt(h, 1);
    }

    private static void hurt(GameTestHelper h, int rot) {
        BigMachineBlockEntity be = build(h, rot);
        Cow[] cow = new Cow[1];
        boolean[] on = {false};
        h.onEachTick(() -> {
            if (on[0]) be.energy().receiveEnergy(be.energy().getMaxEnergyStored(), false);
        });
        h.runAfterDelay(60, () -> {
            if (!be.isFormed()) throw new GameTestAssertException("Holzmuehle nicht aufgebaut (" + be.matched() + "/" + be.total() + ")");
            BlockPos mid = BigMachine.SAWMILL.structure.world(be.getBlockPos(), rot, 2, 0, 1);
            AABB saw = be.sawBox();
            if (!saw.contains(Vec3.atCenterOf(mid))) throw new GameTestAssertException("Saegebereich " + saw + " ohne Maschinenmitte " + mid);
            cow[0] = h.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 5, 5));
            cow[0].setNoGravity(true);
            cow[0].moveTo(mid.getX() + 0.5, mid.getY() + 0.5, mid.getZ() + 0.5);
        });
        h.runAfterDelay(110, () -> {
            if (cow[0].getHealth() != cow[0].getMaxHealth()) throw new GameTestAssertException("Schaden bei stehender Saege");
            on[0] = true;
            be.items().setStackInSlot(0, new ItemStack(Items.OAK_LOG));
        });
        h.runAfterDelay(170, () -> {
            if (cow[0].isAlive()) throw new GameTestAssertException("Kuh lebt noch mit " + cow[0].getHealth());
            if (cow[0].getLastDamageSource() == null || !cow[0].getLastDamageSource().is(ModDamageTypes.SAWMILL)) throw new GameTestAssertException("Falscher Schaden: " + cow[0].getLastDamageSource());
            h.succeed();
        });
    }
}
