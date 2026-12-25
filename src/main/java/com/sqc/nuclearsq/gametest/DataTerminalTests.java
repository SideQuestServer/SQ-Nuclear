package com.sqc.nuclearsq.gametest;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataEntry;
import com.sqc.nuclearsq.data.DataRegistry;
import com.sqc.nuclearsq.data.DataSearch;
import com.sqc.nuclearsq.data.DataTree;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.storage.ItemKey;
import com.sqc.nuclearsq.storage.StorageNet;
import com.sqc.nuclearsq.storage.StorageRegistry;

import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class DataTerminalTests {
    private DataTerminalTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "data_terminal", timeoutTicks = 100)
    public static void dataTerminalTreeShowsRackFolders(GameTestHelper h) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 2, 2));
        BigMachine m = BigMachine.SERVER_RACK_SMALL;
        for (MultiblockStructure.Cell c : m.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        if (!(h.getLevel().getBlockEntity(ctrl) instanceof BigMachineBlockEntity rack) || rack.rack() == null) {
            throw new GameTestAssertException("kein Rack-Controller");
        }
        BlockPos port = m.structure.world(ctrl, 0, 0, 0, 1), cable = port.offset(port.subtract(ctrl)), terminal = cable.offset(port.subtract(ctrl));
        h.getLevel().setBlockAndUpdate(cable, DataRegistry.CABLE.get().defaultBlockState());
        h.getLevel().setBlockAndUpdate(terminal, DataRegistry.TERMINAL.get().defaultBlockState());
        rack.rack().drives().setStackInSlot(0, new ItemStack(StorageRegistry.HARD_DRIVE_1.get()));
        rack.rack().drives().setStackInSlot(1, new ItemStack(StorageRegistry.CPU_MODULE.get()));
        rack.energy().add(rack.energy().getMaxEnergyStored());
        h.runAfterDelay(25, () -> {
            if (!rack.rack().online()) throw new GameTestAssertException("Rack mit Strom nicht online");
            var access = StorageNet.access(h.getLevel(), terminal);
            access.insert(ItemKey.of(new ItemStack(Items.COBBLESTONE)), 300, false);
            access.insert(ItemKey.of(new ItemStack(Items.DIAMOND)), 7, false);

            List<DataEntry> tree = DataTree.scan(h.getLevel(), terminal);
            DataEntry e = tree.stream().filter(x -> x.pos().equals(ctrl)).findFirst()
                    .orElseThrow(() -> new GameTestAssertException("Rack fehlt im Terminal: " + tree.size() + " Anlagen"));
            if (!e.rack() || e.slots().size() != rack.rack().slots()) throw new GameTestAssertException("Schaechte: " + e.slots().size() + " statt " + rack.rack().slots());
            DataEntry.Slot drive = e.slots().get(0), module = e.slots().get(1), empty = e.slots().get(2);
            if (drive.kind() != DataEntry.DRIVE || module.kind() != DataEntry.MODULE || empty.kind() != DataEntry.EMPTY) {
                throw new GameTestAssertException("Schacht-Arten " + drive.kind() + "/" + module.kind() + "/" + empty.kind() + " statt Platte/Modul/leer");
            }
            if (drive.items().size() != 2 || !drive.items().get(0).item().is(Items.COBBLESTONE) || drive.items().get(0).count() != 300
                    || drive.items().get(1).count() != 7) {
                throw new GameTestAssertException("Platten-Ordner zeigt " + drive.items() + " statt 300 Bruchstein, 7 Diamanten");
            }
            if (e.line("storage_used") == null || e.line("storage_used").value() != 307) throw new GameTestAssertException("Speicher belegt fehlt oder falsch");
            DataEntry.Line prio = e.line("priority"), enable = e.line("enable");
            if (prio == null || prio.kind() != DataEntry.STEP || enable == null || enable.kind() != DataEntry.SWITCH) {
                throw new GameTestAssertException("Steuerung: Prioritaet als Stufe und Ein/Aus als Schalter erwartet, hat " + e.controls());
            }
            if (e.values().stream().anyMatch(l -> l.key().equals("enable") || l.key().equals("priority"))) {
                throw new GameTestAssertException("Stellgroessen stehen doppelt unter Messwerten");
            }

            RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess(),
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            DataEntry.LIST_CODEC.encode(buf, tree);
            List<DataEntry> back = DataEntry.LIST_CODEC.decode(buf);
            DataEntry eb = back.stream().filter(x -> x.pos().equals(ctrl)).findFirst().orElseThrow();
            if (eb.slots().get(0).items().get(1).count() != 7 || !eb.slots().get(0).items().get(1).item().is(Items.DIAMOND)
                    || eb.controls().size() != e.controls().size() || buf.readableBytes() != 0) {
                throw new GameTestAssertException("Liste kommt nicht heil ueber das Netz");
            }

            if (DataTree.control(h.getLevel(), terminal, ctrl, "priority", 7) != null || rack.rack().priority() != 7) {
                throw new GameTestAssertException("Prioritaet laesst sich nicht stellen: " + rack.rack().priority());
            }
            if (DataTree.control(h.getLevel(), terminal, ctrl, "priority", 12) == null || rack.rack().priority() != 7) {
                throw new GameTestAssertException("Prioritaet 12 ausserhalb 0-9 angenommen");
            }
            if (DataTree.control(h.getLevel(), terminal, ctrl, "enable", 0) != null || rack.enabled()) {
                throw new GameTestAssertException("Ausschalten aus dem Ordner geht nicht");
            }
            if (DataTree.control(h.getLevel(), terminal, ctrl, "scram", 1) == null || DataTree.control(h.getLevel(), terminal, ctrl, "dump.power", 1) == null) {
                throw new GameTestAssertException("Terminal darf nur Schalter und Stufen stellen");
            }
            if (DataTree.control(h.getLevel(), terminal, ctrl.above(20), "enable", 1) == null) {
                throw new GameTestAssertException("Anlage ausserhalb des Netzes angenommen");
            }
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "data_terminal")
    public static void terminalSwitchesProductionTogether(GameTestHelper h) {
        BlockPos terminal = h.absolutePos(new BlockPos(1, 1, 1)), arm = terminal.east(), filter = terminal.north();
        h.getLevel().setBlockAndUpdate(terminal, DataRegistry.TERMINAL.get().defaultBlockState());
        h.getLevel().setBlockAndUpdate(arm, com.sqc.nuclearsq.robotics.RoboticsRegistry.ARM.get().defaultBlockState());
        h.getLevel().setBlockAndUpdate(filter, com.sqc.nuclearsq.registry.ReactorRegistry.XENON_FILTER.get().defaultBlockState());
        List<DataEntry> tree = DataTree.scan(h.getLevel(), terminal);
        DataEntry a = tree.stream().filter(e -> e.pos().equals(arm)).findFirst().orElseThrow(() -> new GameTestAssertException("Greifarm fehlt"));
        DataEntry f = tree.stream().filter(e -> e.pos().equals(filter)).findFirst().orElseThrow(() -> new GameTestAssertException("Filter fehlt"));
        if (!a.production() || a.power() == null || f.production() || f.power() == null) {
            throw new GameTestAssertException("Produktion: Greifarm " + a.production() + ", Filter " + f.production() + ", Schalter " + a.power() + "/" + f.power());
        }
        int n = DataTree.switchAll(h.getLevel(), terminal, java.util.Set.of(arm, filter), false, null);
        var ab = (com.sqc.nuclearsq.robotics.RobotArmBlockEntity) h.getLevel().getBlockEntity(arm);
        var fb = (com.sqc.nuclearsq.reactor.XenonFilterBlockEntity) h.getLevel().getBlockEntity(filter);
        if (n != 1 || ab.enabled() || !fb.enabled()) throw new GameTestAssertException("Alle aus darf nur die Produktion schalten: " + n);
        if (DataTree.control(h.getLevel(), terminal, filter, "enable", 0) != null || fb.enabled()) throw new GameTestAssertException("Xenon-Filter laesst sich nicht ausschalten");
        var tag = ab.saveWithoutMetadata(h.getLevel().registryAccess());
        ab.setEnabled(true);
        ab.loadWithComponents(tag, h.getLevel().registryAccess());
        if (ab.enabled()) throw new GameTestAssertException("Aus wird nicht gespeichert");
        if (DataTree.switchAll(h.getLevel(), terminal, java.util.Set.of(arm), true, null) != 1 || !ab.enabled()) throw new GameTestAssertException("Greifarm geht nicht wieder an");
        h.succeed();
    }

    private static String group(GameTestHelper h, BlockPos terminal, BlockPos at) {
        return DataTree.scan(h.getLevel(), terminal).stream().filter(e -> e.pos().equals(at)).findFirst().orElseThrow().group();
    }

    @GameTest(template = FLOOR, batch = "data_terminal")
    public static void terminalGroupsSwitchTogether(GameTestHelper h) {
        BlockPos terminal = h.absolutePos(new BlockPos(1, 1, 1)), arm = terminal.east(), filter = terminal.north();
        var level = h.getLevel();
        level.setBlockAndUpdate(terminal, DataRegistry.TERMINAL.get().defaultBlockState());
        level.setBlockAndUpdate(arm, com.sqc.nuclearsq.robotics.RoboticsRegistry.ARM.get().defaultBlockState());
        level.setBlockAndUpdate(filter, com.sqc.nuclearsq.registry.ReactorRegistry.XENON_FILTER.get().defaultBlockState());
        var fb = (com.sqc.nuclearsq.reactor.XenonFilterBlockEntity) level.getBlockEntity(filter);
        var both = java.util.Set.of(arm, filter);
        if (DataTree.switchAll(level, terminal, java.util.Set.of(filter), false, null) != 0) throw new GameTestAssertException("Filter ohne Gruppe mitgeschaltet");
        com.sqc.nuclearsq.data.DataGroups.set(level, terminal, "", "  Halle 1 ", both, null);
        if (!group(h, terminal, arm).equals("Halle 1") || !group(h, terminal, filter).equals("Halle 1")) throw new GameTestAssertException("Gruppe nicht angelegt");
        if (DataTree.switchAll(level, terminal, both, false, null) != 2 || fb.enabled()) throw new GameTestAssertException("Gruppe schaltet nicht zusammen ab");
        com.sqc.nuclearsq.data.DataGroups.set(level, terminal, "Halle 1", "Wasser", java.util.Set.of(arm), null);
        if (!group(h, terminal, arm).equals("Wasser") || !group(h, terminal, filter).isEmpty()) throw new GameTestAssertException("Umbenennen und Herausnehmen geht nicht");
        var reg = level.registryAccess();
        var saved = com.sqc.nuclearsq.data.DataGroups.get(level).save(new net.minecraft.nbt.CompoundTag(), reg);
        var again = com.sqc.nuclearsq.data.DataGroups.load(saved, reg).save(new net.minecraft.nbt.CompoundTag(), reg);
        if (!saved.contains("Wasser") || !java.util.Arrays.equals(saved.getLongArray("Wasser"), again.getLongArray("Wasser"))) throw new GameTestAssertException("Gruppen werden nicht gespeichert");
        com.sqc.nuclearsq.data.DataGroups.set(level, terminal, "Wasser", "", java.util.Set.of(), null);
        if (!group(h, terminal, arm).isEmpty()) throw new GameTestAssertException("Aufloesen geht nicht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "data_terminal")
    public static void everyFactoryCanBeSwitched(GameTestHelper h) {
        BlockPos ctrl = h.absolutePos(new BlockPos(2, 2, 2));
        StringBuilder bad = new StringBuilder();
        int factories = 0;
        for (BigMachine m : BigMachine.values()) {
            h.getLevel().setBlockAndUpdate(ctrl, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, m.id + "_controller_sqc")).defaultBlockState());
            var s = com.sqc.nuclearsq.data.DataSources.at(h.getLevel(), ctrl);
            if (s == null || !s.production()) continue;
            factories++;
            var be = (BigMachineBlockEntity) h.getLevel().getBlockEntity(ctrl);
            if (s.set("enable", 0) != null || be.enabled() || s.set("enable", 1) != null || !be.enabled()) bad.append(m.id).append(' ');
        }
        h.getLevel().removeBlock(ctrl, false);
        if (factories < 40 || !bad.isEmpty()) throw new GameTestAssertException(factories + " Fabriken, nicht schaltbar: " + bad);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "data_terminal")
    public static void dataSearchFindsByNameIdAndUmlaut(GameTestHelper h) {
        String name = "Speisewasservorwärmer";
        String id = "feed_water_preheater";
        check(DataSearch.hasAll(name + " " + id, DataSearch.terms("speisewasser")), "deutscher Teilname");
        check(DataSearch.hasAll(name + " " + id, DataSearch.terms("Vorwaermer")), "Umschreibung ae");
        check(DataSearch.hasAll(name + " " + id, DataSearch.terms("feedwater")), "englisch ohne Leerzeichen");
        check(DataSearch.hasAll(name + " " + id, DataSearch.terms("feed preheater")), "zwei Woerter");
        check(!DataSearch.hasAll(name + " " + id, DataSearch.terms("turbine")), "kein Treffer bei anderem Namen");
        check(DataSearch.terms("  ").isEmpty(), "leere Suche ohne Woerter");
        h.succeed();
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new GameTestAssertException("Suche: " + what);
    }
}
