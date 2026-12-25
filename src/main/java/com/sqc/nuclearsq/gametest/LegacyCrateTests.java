package com.sqc.nuclearsq.gametest;

import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.apps.AppRegistry;
import com.sqc.nuclearsq.economy.EconomyRegistry;
import com.sqc.nuclearsq.economy.LegacyBankTerminal;
import com.sqc.nuclearsq.kit.KitMarks;
import com.sqc.nuclearsq.kit.KitRefund;
import com.sqc.nuclearsq.kit.KitRegistry;
import com.sqc.nuclearsq.kit.LegacyAssembler;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class LegacyCrateTests {
    private LegacyCrateTests() {}

    private static final String FLOOR = "floor", BATCH = "legacy_crate";

    private static int count(ServerLevel level, BlockPos from, BlockPos to, net.minecraft.world.item.Item item) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(from, to)) {
            if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) {
                for (int i = 0; i < chest.getContainerSize(); i++) if (chest.getItem(i).is(item)) n += chest.getItem(i).getCount();
            }
        }
        return n;
    }

    private static void noLooseItems(GameTestHelper h, BlockPos from, BlockPos to) {
        List<ItemEntity> loose = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(from.getCenter(), to.getCenter()).inflate(2));
        if (!loose.isEmpty()) throw new GameTestAssertException("Items am Boden: " + loose.size());
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void caughtDropsStayOutOfTheWorld(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(4, 2, 4));
        List<ItemStack> got = KitRefund.keep(() -> Block.popResource(level, at, new ItemStack(Items.DIAMOND, 5)));
        if (got.size() != 1 || got.get(0).getCount() != 5 || !got.get(0).is(Items.DIAMOND)) throw new GameTestAssertException("Abgefangen: " + got);
        noLooseItems(h, at, at);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void manyStacksFillMoreChests(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(7, 2, 7));
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < 40; i++) stacks.add(new ItemStack(Items.IRON_INGOT, 64));
        KitRefund.crate(level, at, null, stacks);
        int n = count(level, at.offset(-2, -1, -2), at.offset(2, 8, 2), Items.IRON_INGOT);
        if (n != 40 * 64) throw new GameTestAssertException("In Kisten " + n + " statt " + 40 * 64);
        noLooseItems(h, at, at);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void oldMachineContentGoesIntoTheChest(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BigMachine m = BigMachine.COAL_GENERATOR;
        MachineKits.Def old = LegacyAssembler.oldDef(m);
        if (old == null) throw new GameTestAssertException("Kein altes Muster fuer " + m.id);
        MachineKits.Placement pl = MachineKits.placement(old, h.absolutePos(new BlockPos(7, 2, 5)), Direction.SOUTH);
        MachineKits.place(level, pl);
        BlockPos ctrl = pl.anchor();
        if (!(level.getBlockEntity(ctrl) instanceof BigMachineBlockEntity be) || be.items() == null) throw new GameTestAssertException("Keine Fächer");
        be.items().setStackInSlot(0, new ItemStack(Items.COAL, 17));
        if (!LegacyAssembler.convert(level, ctrl)) throw new GameTestAssertException(m.id + " nicht umgewandelt");
        BlockPos a = ctrl.offset(-4, -1, -6), b = ctrl.offset(4, 8, 6);
        if (count(level, a, b, KitRegistry.KITS.get(m.id).get()) != 1) throw new GameTestAssertException("Kit nicht genau einmal in der Kiste");
        if (count(level, a, b, Items.COAL) != 17) throw new GameTestAssertException("Kohle nicht in der Kiste: " + count(level, a, b, Items.COAL));
        noLooseItems(h, a, b);
        if (LegacyAssembler.convert(level, ctrl)) throw new GameTestAssertException("Zweimal umgewandelt");
        h.succeed();
    }

    private static CompoundTag oldTerminal(GameTestHelper h) {
        ListTag list = new ListTag();
        CompoundTag coins = (CompoundTag) new ItemStack(EconomyRegistry.COIN.get(), 23).save(h.getLevel().registryAccess(), new CompoundTag());
        coins.putByte("Slot", (byte) 3);
        list.add(coins);
        CompoundTag tag = new CompoundTag();
        tag.put("Items", list);
        tag.putString("id", NuclearSQ.MODID + ":bank_terminal");
        return tag;
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void oldBankTerminalBecomesChestOnce(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        for (var block : List.of(EconomyRegistry.LEGACY_TERMINAL.get(), EconomyRegistry.LEGACY_TERMINAL_PANEL.get())) {
            BlockPos pos = h.absolutePos(new BlockPos(block == EconomyRegistry.LEGACY_TERMINAL.get() ? 3 : 9, 2, 5));
            level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
            BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof LegacyBankTerminal.Entity)) throw new GameTestAssertException("Kein altes Terminal");
            be.loadWithComponents(oldTerminal(h), level.registryAccess());
            if (!LegacyBankTerminal.convert(level, pos)) throw new GameTestAssertException("Nicht umgewandelt");
            if (LegacyBankTerminal.convert(level, pos)) throw new GameTestAssertException("Zweimal umgewandelt");
            int coins = count(level, pos.offset(-1, -1, -1), pos.offset(1, 3, 1), EconomyRegistry.COIN.get());
            if (coins != 23) throw new GameTestAssertException("Münzen in der Kiste: " + coins);
            var next = block == EconomyRegistry.LEGACY_TERMINAL.get() ? AppRegistry.LOGIN_BLOCK.get().asItem() : AppRegistry.LOGIN_MONITOR.get().asItem();
            if (count(level, pos, pos, next) != 1) throw new GameTestAssertException("Nachfolger fehlt in der Kiste");
            noLooseItems(h, pos, pos);
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void oldBankTerminalConvertsItselfAfterLoading(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(pos, EconomyRegistry.LEGACY_TERMINAL.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(pos) instanceof LegacyBankTerminal.Entity be)) throw new GameTestAssertException("Kein altes Terminal");
        be.loadWithComponents(oldTerminal(h), level.registryAccess());
        h.runAfterDelay(5, () -> {
            if (count(level, pos, pos, EconomyRegistry.COIN.get()) != 23) throw new GameTestAssertException("Nicht von selbst zur Kiste");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 20)
    public static void oldTerminalItemsBecomeMonitors(GameTestHelper h) {
        for (String[] pair : new String[][] {{"bank_terminal_sqc", "app_monitor_block_sqc"}, {"bank_terminal_panel_sqc", "login_monitor_sqc"}}) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, pair[0]));
            if (!BuiltInRegistries.ITEM.getKey(item).getPath().equals(pair[1])) throw new GameTestAssertException(pair[0] + " wird zu " + BuiltInRegistries.ITEM.getKey(item));
        }
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void emptyBankTerminalStillLeavesItsSuccessor(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(5, 2, 5));
        level.setBlock(pos, EconomyRegistry.LEGACY_TERMINAL.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!LegacyBankTerminal.convert(level, pos)) throw new GameTestAssertException("Nicht umgewandelt");
        if (count(level, pos, pos, AppRegistry.LOGIN_BLOCK.get().asItem()) != 1) throw new GameTestAssertException("Leeres Terminal ohne Nachfolger");
        h.succeed();
    }

    private static MachineKits.Placement unmarked(GameTestHelper h, BigMachine m, Direction look) {
        ServerLevel level = h.getLevel();
        MachineKits.Def old = LegacyAssembler.oldDef(m);
        if (old == null) throw new GameTestAssertException("Kein altes Muster fuer " + m.id);
        MachineKits.Placement pl = MachineKits.placement(old, h.absolutePos(new BlockPos(8, 2, 8)), look);
        MachineKits.place(level, pl);
        KitMarks.forget(level, pl.anchor(), new ArrayList<>(pl.footprint()));
        return pl;
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 60)
    public static void neverFormedOldMachineStaysWithItsContent(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        MachineKits.Placement pl = unmarked(h, BigMachine.COAL_GENERATOR, Direction.SOUTH);
        BlockPos ctrl = pl.anchor();
        if (!(level.getBlockEntity(ctrl) instanceof BigMachineBlockEntity be) || be.items() == null) throw new GameTestAssertException("Keine Fächer");
        be.items().setStackInSlot(0, new ItemStack(Items.COAL, 9));
        if (be.hiddenRot() >= 0) throw new GameTestAssertException("Schon geformt");
        if (LegacyAssembler.convert(level, ctrl)) throw new GameTestAssertException("Nie fertig gebaute Anlage wird zum Kit");
        if (!(level.getBlockEntity(ctrl) instanceof BigMachineBlockEntity still) || still.items().getStackInSlot(0).getCount() != 9) throw new GameTestAssertException("Inhalt weg");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 80)
    public static void formedOldMachineWithoutMarkUsesItsSavedTurn(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BigMachine m = BigMachine.COAL_GENERATOR;
        for (Direction look : new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            MachineKits.Placement pl = unmarked(h, m, look);
            BlockPos ctrl = pl.anchor();
            if (!(level.getBlockEntity(ctrl) instanceof BigMachineBlockEntity be) || be.items() == null) throw new GameTestAssertException("Keine Fächer");
            CompoundTag tag = be.saveWithoutMetadata(level.registryAccess());
            tag.putInt("hiddenRot", pl.rot());
            be.loadWithComponents(tag, level.registryAccess());
            be.items().setStackInSlot(0, new ItemStack(Items.COAL, 11));
            if (!LegacyAssembler.convert(level, ctrl)) throw new GameTestAssertException(look + ": nicht umgewandelt");
            BlockPos a = ctrl.offset(-6, -1, -6), b = ctrl.offset(6, 8, 6);
            if (count(level, a, b, KitRegistry.KITS.get(m.id).get()) != 1) throw new GameTestAssertException(look + ": Kit nicht genau einmal");
            if (count(level, a, b, Items.COAL) != 11) throw new GameTestAssertException(look + ": Kohle fehlt");
            for (var c : pl.cells()) if (c.ok(level.getBlockState(c.pos()))) throw new GameTestAssertException(look + ": altes Bauteil bleibt bei " + c.pos());
            noLooseItems(h, a, b);
            for (BlockPos p : BlockPos.betweenClosed(a, b)) {
                if (level.getBlockEntity(p) instanceof ChestBlockEntity chest) chest.clearContent();
                level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        h.succeed();
    }
}
