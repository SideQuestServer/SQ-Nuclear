package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

public final class LegacyAssembler {
    private LegacyAssembler() {}

    private static final Set<BigMachine> MACHINES = Set.of(BigMachine.SMALL_PARTS_ASSEMBLER, BigMachine.REACTOR_ASSEMBLER,
            BigMachine.HEAVY_ASSEMBLER, BigMachine.COMPONENT_ASSEMBLER, BigMachine.MICRO_ASSEMBLER, BigMachine.EQUIPMENT_ASSEMBLER,
            BigMachine.COMPUTE_ASSEMBLER, BigMachine.PARTICLE_ASSEMBLER, BigMachine.COAL_GENERATOR, BigMachine.ORE_MILL,
            BigMachine.HAMMER_MILL, BigMachine.PLATE_MILL, BigMachine.FUEL_CELL, BigMachine.GAS_GENERATOR,
            BigMachine.SHAFT_GENERATOR, BigMachine.ACID_PLANT, BigMachine.CHEMICAL_LAB, BigMachine.HEAVY_WATER_PLANT,
            BigMachine.POLYMER_PLANT, BigMachine.VITRIFICATION_PLANT, BigMachine.ELECTROLYZER, BigMachine.DEUTERIUM_SEPARATOR,
            BigMachine.CRACKER, BigMachine.KILN, BigMachine.BLAST_FURNACE, BigMachine.FOUNDRY, BigMachine.SLAG_CRUSHER,
            BigMachine.CNC_MILL, BigMachine.SOLDER_MACHINE, BigMachine.LEACHING_PLANT,
            BigMachine.UF6_CONVERTER, BigMachine.ENRICHMENT_CENTRIFUGE, BigMachine.PELLET_FACTORY, BigMachine.BORIC_ACID_PLANT,
            BigMachine.CONDENSER, BigMachine.EMERGENCY_COOLING, BigMachine.FEEDWATER_HEATER, BigMachine.FEEDWATER_PUMP,
            BigMachine.HIGH_PRESSURE_INJECTION, BigMachine.HIGH_PRESSURE_PUMP, BigMachine.ION_EXCHANGER, BigMachine.MAIN_COOLANT_PUMP,
            BigMachine.PRESSURIZER, BigMachine.REHEATER, BigMachine.STEAM_PURIFIER, BigMachine.STEAM_SEPARATOR, BigMachine.CLEAN_ROOM,
            BigMachine.QUANTUM_COMPUTER, BigMachine.SUBSTATION, BigMachine.COOLING_TOWER_LARGE, BigMachine.COOLING_TOWER_XL,
            BigMachine.DISTILLATION_COLUMN);

    private static final Map<String, String> LEGEND = Map.of("R", "nuclearsq:reactor_casing_sqc", "i", "nuclearsq:machine_port_item_sqc",
            "e", "nuclearsq:machine_port_energy_sqc", "t", "nuclearsq:machine_port_terminal_sqc", "g", "nuclearsq:machine_port_gas_sqc", "a", "nuclearsq:machine_port_acid_sqc",
            "w", "nuclearsq:machine_port_water_sqc");

    private static final int[][] MILL_CELLS = {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 1}, {2, 0, 0},
            {2, 0, 1}, {2, 0, 2}};

    private static Map<BigMachine, MachineKits.Def> olds;

    private static MachineKits.Def old(BigMachine m, List<List<String>> layers, int[][] cells) {
        Map<String, String> legend = new HashMap<>(LEGEND);
        legend.put("@", "nuclearsq:" + m.id + "_controller_sqc");
        List<String> first = layers.get(0);
        MultiblockStructure.Data data = new MultiblockStructure.Data(List.of(first.get(0).length(), layers.size(), first.size()), List.of(),
                legend, layers);
        return new MachineKits.Def(m.id, MultiblockStructure.fixed(m.id + "_legacy", data), cells, m.shellBlock());
    }

    private static MachineKits.Def old(BigMachine m, Map<String, String> extra, List<List<String>> layers, int[][] cells) {
        Map<String, String> legend = new HashMap<>(LEGEND);
        legend.putAll(extra);
        legend.put("@", "nuclearsq:" + m.id + "_controller_sqc");
        List<String> first = layers.get(0);
        MultiblockStructure.Data data = new MultiblockStructure.Data(List.of(first.get(0).length(), layers.size(), first.size()), List.of(),
                legend, layers);
        return new MachineKits.Def(m.id, MultiblockStructure.fixed(m.id + "_legacy", data), cells, m.shellBlock());
    }

    public static int[][] grid(int w, int h, int d) {
        int[][] out = new int[w * h * d][];
        int i = 0;
        for (int x = 0; x < w; x++)
            for (int y = 0; y < h; y++)
                for (int z = 0; z < d; z++) out[i++] = new int[] {x, y, z};
        return out;
    }

    private static MachineKits.Def derived(BigMachine m, char water, List<String> floor, int[][] diff) {
        MultiblockStructure s = m.structure;
        int w = s.width(), h = s.height(), d = s.depth();
        char[][][] g = new char[h][d][w];
        for (int y = 0; y < h; y++)
            for (int z = 0; z < d; z++)
                for (int x = 0; x < w; x++) {
                    char c = y == 0 ? floor.get(z).charAt(x) : s.charAt(x, y, z);
                    g[y][z][x] = c == '~' ? water : c;
                }
        for (int[] e : diff) g[e[1]][e[2]][e[0]] = (char) e[3];
        Map<String, String> legend = new HashMap<>();
        List<List<String>> layers = new ArrayList<>();
        for (char[][] layer : g) {
            List<String> rows = new ArrayList<>();
            for (char[] row : layer) {
                rows.add(new String(row));
                for (char c : row) if (c != ' ') legend.computeIfAbsent(String.valueOf(c), k -> BuiltInRegistries.BLOCK.getKey(s.block(c)).toString());
            }
            layers.add(rows);
        }
        MultiblockStructure.Data data = new MultiblockStructure.Data(List.of(w, h, d), List.of(), legend, layers);
        return new MachineKits.Def(m.id, MultiblockStructure.fixed(m.id + "_legacy", data), m.cells, m.shellBlock());
    }

    public static synchronized MachineKits.Def oldDef(BigMachine m) {
        if (olds == null) {
            Map<BigMachine, MachineKits.Def> o = new EnumMap<>(BigMachine.class);
            o.put(BigMachine.COAL_GENERATOR, old(BigMachine.COAL_GENERATOR,
                    List.of(List.of("R@R", "iRe", "RiR"), List.of("   ", " R ", " tR"), List.of("   ", "   ", "  R")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 2, 0}, {0, 2, 1}, {1, 0, 0}, {1, 0, 1},
                            {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 2, 0}, {1, 2, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 1, 0},
                            {2, 1, 1}, {2, 1, 2}, {2, 2, 2}}));
            o.put(BigMachine.ORE_MILL, old(BigMachine.ORE_MILL,
                    List.of(List.of("R@R", "RRR", "eRi", "tRR"), List.of("   ", " R ", " R ", "   "), List.of(" i ", " R ", "   ", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 2, 0}, {0, 2, 1},
                            {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 2, 0}, {1, 2, 1},
                            {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 2, 0}, {2, 2, 1}}));
            List<List<String>> mill = List.of(List.of("R@R", "eRi", "RtR"), List.of("   ", " i ", "   "));
            o.put(BigMachine.HAMMER_MILL, old(BigMachine.HAMMER_MILL, mill, MILL_CELLS));
            o.put(BigMachine.PLATE_MILL, old(BigMachine.PLATE_MILL, mill, MILL_CELLS));
            o.put(BigMachine.FUEL_CELL, old(BigMachine.FUEL_CELL,
                    List.of(List.of("R@R", "gRR", "eRR"), List.of("   ", " RR", "  R"), List.of("   ", " tg", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 0}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0},
                            {1, 1, 1}, {1, 1, 2}, {1, 2, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2},
                            {2, 2, 1}}));
            o.put(BigMachine.GAS_GENERATOR, old(BigMachine.GAS_GENERATOR,
                    List.of(List.of("RR@RR", "RRRRe", "RRRRR", "RRRRR", "RRRRR", "RRRRR", "RRtRR"),
                            List.of("     ", "  R  ", "     ", "     ", "     ", "     ", "     "),
                            List.of("     ", "     ", "     ", "     ", "g    ", "     ", "     ")),
                    BigMachine.GAS_GENERATOR.cells));
            o.put(BigMachine.SHAFT_GENERATOR, old(BigMachine.SHAFT_GENERATOR,
                    List.of(List.of("RRR", "RRR", "RRR", "RRR"), List.of("RRR", "RRR", "RRR", "RRR"), List.of("RRR", "RRR", "RRR", "RRR"),
                            List.of("R@ ", "RRR", "RRR", "Ret"), List.of("   ", " R ", " R ", "   ")),
                    BigMachine.SHAFT_GENERATOR.cells));
            o.put(BigMachine.ACID_PLANT, old(BigMachine.ACID_PLANT,
                    List.of(List.of("eR@RR", "wRRRa", "RRRRa", "tRRRi"), List.of("     ", "     ", "R    ", "     "), List.of("     ", "     ", "i    ", "     ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 1, 2}, {0, 1, 3}, {0, 2, 2}, {0, 2, 3}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 0}, {2, 1, 2}, {2, 1, 3}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 2, 2}, {3, 2, 3}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 2, 2}, {4, 2, 3}}));
            o.put(BigMachine.CHEMICAL_LAB, old(BigMachine.CHEMICAL_LAB,
                    List.of(List.of("a@a", "eRi", "wta"), List.of("a  ", " R ", "  a"), List.of("   ", " i ", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}}));
            o.put(BigMachine.HEAVY_WATER_PLANT, old(BigMachine.HEAVY_WATER_PLANT,
                    List.of(List.of("R@R", "eRi", "wtw"), List.of("   ", " R ", "   "), List.of("   ", " i ", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 2, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}}));
            o.put(BigMachine.POLYMER_PLANT, old(BigMachine.POLYMER_PLANT,
                    List.of(List.of("a@g", "eRi", "wta"), List.of("   ", " R ", "   "), List.of("   ", " i ", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 1}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}}));
            o.put(BigMachine.VITRIFICATION_PLANT, old(BigMachine.VITRIFICATION_PLANT,
                    List.of(List.of("a@R", "eRi", "ata"), List.of("   ", " R ", "   "), List.of("   ", " i ", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}}));
            o.put(BigMachine.ELECTROLYZER, old(BigMachine.ELECTROLYZER,
                    List.of(List.of("R@R", "wRR", "eRR"), List.of("   ", " RR", "  g"), List.of("   ", " tg", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 0}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 2, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}, {2, 2, 1}}));
            o.put(BigMachine.DEUTERIUM_SEPARATOR, old(BigMachine.DEUTERIUM_SEPARATOR,
                    List.of(List.of("R@R", "wRR", "RRe"), List.of("   ", " R ", " R "), List.of("   ", " tg", " R ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 0}, {0, 1, 1}, {0, 2, 1}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 1, 0}, {2, 1, 1}, {2, 2, 1}}));
            o.put(BigMachine.CRACKER, old(BigMachine.CRACKER,
                    List.of(List.of("R@R", "aRg", "etR"), List.of("   ", " R ", "   "), List.of("   ", " R ", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 1}, {1, 2, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}}));
            o.put(BigMachine.KILN, old(BigMachine.KILN,
                    List.of(List.of("   ", "i@ ", " e "), List.of("   ", " R ", " t "), List.of("   ", " i ", "   ")),
                    new int[][] {{1, 0, 1}, {1, 0, 2}, {1, 1, 1}, {1, 1, 2}, {1, 2, 1}}));
            o.put(BigMachine.BLAST_FURNACE, old(BigMachine.BLAST_FURNACE,
                    List.of(List.of("e      ", "@      ", "   R   ", "       ", "i     i"), List.of("t      ", "       ", "       ", "       ", "       "), List.of("       ", "       ", "       ", "       ", "       "), List.of("       ", "       ", "       ", "       ", "       ")),
                    new int[][] {{0, 0, 0}, {0, 0, 4}, {0, 1, 0}, {0, 2, 0}, {0, 3, 0}, {1, 0, 0}, {1, 1, 0}, {1, 2, 0}, {1, 3, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 2, 1}, {2, 2, 2}, {2, 2, 3}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 2, 1}, {3, 2, 2}, {3, 2, 3}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 2, 1}, {4, 2, 2}, {4, 2, 3}, {6, 0, 0}, {6, 0, 1}, {6, 0, 4}, {6, 1, 0}, {6, 1, 1}}));
            o.put(BigMachine.FOUNDRY, old(BigMachine.FOUNDRY,
                    List.of(List.of("RR@RR", "eRRRR", "RRRRi", "RRtRR"), List.of("     ", "     ", " R   ", "     "), List.of("     ", "     ", " i   ", "     ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 1, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 2, 2}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 0}, {2, 1, 2}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 1, 0}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 1, 3}, {4, 2, 3}}));
            o.put(BigMachine.SLAG_CRUSHER, old(BigMachine.SLAG_CRUSHER,
                    List.of(List.of("R@R", "eRi", "RtR"), List.of("   ", " R ", "   "), List.of("   ", " i ", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 2, 1}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}}));
            o.put(BigMachine.CNC_MILL, old(BigMachine.CNC_MILL,
                    List.of(List.of("@R", "RR", "ei"), List.of("RR", "RR", "it")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 1}, {0, 1, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}}));
            o.put(BigMachine.SOLDER_MACHINE, old(BigMachine.SOLDER_MACHINE,
                    List.of(List.of("@R", "RR", "ei"), List.of("RR", "Ri", "Rt")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}}));
            o.put(BigMachine.LEACHING_PLANT, old(BigMachine.LEACHING_PLANT,
                    List.of(List.of("eR@RR", "wRRRa", "RRRRR", "tRRRi"), List.of("     ", "  R  ", "  R  ", "  R  "), List.of("     ", "     ", "  i  ", "     ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 1, 2}, {0, 1, 3}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 1, 0}, {1, 1, 2}, {1, 1, 3}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 0}, {2, 1, 2}, {2, 1, 3}, {2, 2, 2}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 1, 0}, {3, 1, 2}, {3, 1, 3}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 1, 2}, {4, 1, 3}}));
            o.put(BigMachine.UF6_CONVERTER, old(BigMachine.UF6_CONVERTER,
                    List.of(List.of("RR@RR", "eRRRR", "RRRRi", "aRtRR"), List.of("     ", "     ", " R R ", "     "), List.of("     ", "     ", " R   ", "     "), List.of("     ", "     ", " i   ", "     ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 1, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 2, 2}, {1, 3, 2}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 0}, {2, 1, 2}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 2, 2}, {3, 2, 3}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 1, 1}, {4, 1, 2}, {4, 2, 2}}));
            o.put(BigMachine.ENRICHMENT_CENTRIFUGE, old(BigMachine.ENRICHMENT_CENTRIFUGE,
                    List.of(List.of("R@R", "eRi", "RRR"), List.of("   ", "R R", "t R"), List.of("   ", "R R", "R R"), List.of("   ", " i ", "   ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 2, 0}, {0, 2, 1}, {0, 2, 2}, {0, 3, 0}, {0, 3, 1}, {0, 3, 2}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {1, 3, 0}, {1, 3, 1}, {1, 3, 2}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}, {2, 2, 0}, {2, 2, 1}, {2, 2, 2}, {2, 3, 0}, {2, 3, 1}, {2, 3, 2}}));
            o.put(BigMachine.PELLET_FACTORY, old(BigMachine.PELLET_FACTORY,
                    List.of(List.of("RR@RR", "eRRRR", "RRRRi", "RRtRR"), List.of("     ", "     ", " R   ", "     "), List.of("     ", "     ", " i   ", "     ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 1, 0}, {1, 1, 2}, {1, 2, 2}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 0}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 1, 0}, {3, 1, 2}, {3, 2, 2}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}}));
            o.put(BigMachine.BORIC_ACID_PLANT, old(BigMachine.BORIC_ACID_PLANT, Map.of(),
                    List.of(List.of("R@R", "eRi", "wta"), List.of("   ", " R ", "   "), List.of("   ", " i ", "   ")),
                    new int[][] {}));
            o.put(BigMachine.CONDENSER, old(BigMachine.CONDENSER, Map.of("C", "nuclearsq:pressure_chamber_sqc", "d", "nuclearsq:machine_port_steam_sqc", "k", "nuclearsq:machine_port_coolant_sqc"),
                    List.of(List.of("eR@RR", "RRRRR", "RRRRw", "RRRRR"), List.of("     ", "kCCCC", "kCCCC", "CCtCC"), List.of("     ", "CCCCC", "CCCCC", "CCCCC"), List.of("     ", "     ", "  d  ", "     ")),
                    new int[][] {}));
            o.put(BigMachine.EMERGENCY_COOLING, old(BigMachine.EMERGENCY_COOLING, Map.of("p", "nuclearsq:machine_port_primary_sqc"),
                    List.of(List.of(" e@RR", "R RRR", "wRRRR", "RRRRR"), List.of(" RRR ", "RRRRp", "RRRR ", "RRRR "), List.of("     ", "     ", "RRtR ", " RR  ")),
                    new int[][] {}));
            o.put(BigMachine.FEEDWATER_HEATER, old(BigMachine.FEEDWATER_HEATER, Map.of("C", "nuclearsq:pressure_chamber_sqc", "d", "nuclearsq:machine_port_steam_sqc", "f", "nuclearsq:machine_port_feedwater_sqc"),
                    List.of(List.of("     ", "CCwCC", "     "), List.of("CC@CC", "fCCCf", "CCtCC"), List.of("     ", "CdCCC", "     ")),
                    new int[][] {}));
            o.put(BigMachine.FEEDWATER_PUMP, old(BigMachine.FEEDWATER_PUMP, Map.of("f", "nuclearsq:machine_port_feedwater_sqc"),
                    List.of(List.of("R@R", "fRR", "RRR", "RRe"), List.of("   ", " tf", " R ", " R ")),
                    new int[][] {}));
            o.put(BigMachine.HIGH_PRESSURE_INJECTION, old(BigMachine.HIGH_PRESSURE_INJECTION, Map.of("p", "nuclearsq:machine_port_primary_sqc"),
                    List.of(List.of("t@R", "RRp", "pRR", "ReR"), List.of("   ", " R ", " R ", " R ")),
                    new int[][] {}));
            o.put(BigMachine.HIGH_PRESSURE_PUMP, old(BigMachine.HIGH_PRESSURE_PUMP, Map.of("p", "nuclearsq:machine_port_primary_sqc"),
                    List.of(List.of("R@R", "RRR", "RRR", "RRR", "RRe"), List.of("   ", " R ", " R ", " R ", " R "), List.of("   ", "pR ", " R ", " R ", "   "), List.of("   ", " R ", " t ", " R ", " p ")),
                    new int[][] {}));
            o.put(BigMachine.ION_EXCHANGER, old(BigMachine.ION_EXCHANGER, Map.of("p", "nuclearsq:machine_port_primary_sqc"),
                    List.of(List.of("R@R", "eRi", "ptp"), List.of("   ", " R ", "   "), List.of("   ", " i ", "   ")),
                    new int[][] {}));
            o.put(BigMachine.MAIN_COOLANT_PUMP, old(BigMachine.MAIN_COOLANT_PUMP, Map.of("p", "nuclearsq:machine_port_primary_sqc"),
                    List.of(List.of("t@R", "pRe", "RpR"), List.of("   ", " R ", "   "), List.of("   ", " R ", "   "), List.of("   ", " R ", "   "), List.of("   ", " R ", "   ")),
                    new int[][] {}));
            o.put(BigMachine.PRESSURIZER, old(BigMachine.PRESSURIZER, Map.of("R", "nuclearsq:pressure_chamber_reinforced_sqc", "p", "nuclearsq:machine_port_primary_sqc", "s", "nuclearsq:machine_port_signal_sqc"),
                    List.of(List.of(" @ ", "pRe", " R "), List.of("RRR", "RRR", "RsR"), List.of("RRR", "RRR", "RtR"), List.of("RRR", "RRR", "RRR"), List.of("RRR", "RRR", "RRR"), List.of("RRR", "RRR", "RRR"), List.of("RRR", "RRR", "RRR"), List.of("   ", " p ", "   ")),
                    new int[][] {}));
            o.put(BigMachine.REHEATER, old(BigMachine.REHEATER, Map.of("C", "nuclearsq:pressure_chamber_sqc", "d", "nuclearsq:machine_port_steam_sqc"),
                    List.of(List.of("     ", "CCwCC", "     "), List.of("CC@CC", "dCCCd", "CCtCC"), List.of("     ", "CCCCC", "     ")),
                    new int[][] {}));
            o.put(BigMachine.STEAM_PURIFIER, old(BigMachine.STEAM_PURIFIER, Map.of("C", "nuclearsq:pressure_chamber_reinforced_sqc", "d", "nuclearsq:machine_port_steam_sqc"),
                    List.of(List.of("R@R", "RRi", "RRt"), List.of("   ", " C ", "  e"), List.of("   ", "dC ", "   "), List.of("   ", " C ", "   "), List.of("   ", " d ", "   ")),
                    new int[][] {}));
            o.put(BigMachine.STEAM_SEPARATOR, old(BigMachine.STEAM_SEPARATOR, Map.of("C", "nuclearsq:pressure_chamber_reinforced_sqc", "d", "nuclearsq:machine_port_steam_sqc", "n", "nuclearsq:machine_port_wet_steam_sqc"),
                    List.of(List.of("n@C", "CCC", "tCC"), List.of(" C ", "CCw", " C "), List.of(" C ", "CCC", " C "), List.of(" C ", "CCC", " C "), List.of(" C ", "CCC", " C "), List.of(" C ", "CdC", " C ")),
                    new int[][] {}));
            o.put(BigMachine.CLEAN_ROOM, old(BigMachine.CLEAN_ROOM, Map.of(),
                    List.of(List.of("R@R", "eRi", "tRR"), List.of("R R", "   ", "R R"), List.of("RRR", "RiR", "RRR")),
                    new int[][] {}));
            o.put(BigMachine.QUANTUM_COMPUTER, old(BigMachine.QUANTUM_COMPUTER, Map.of(),
                    List.of(List.of("RR@RR", "RRRRi", "eRRRR", "tRRRR", "RRRRR"), List.of("R   R", "     ", "     ", "     ", "R   R"),
                            List.of("R   R", "     ", "     ", "     ", "R   R"), List.of("RRRRR", "R   R", "R   R", "R   R", "RRiRR")),
                    new int[][] {}));
            o.put(BigMachine.SUBSTATION, old(BigMachine.SUBSTATION,
                    List.of(List.of("eR@Re", "RRRRR", "eRRRe", "RRRRR", "ReReR"), List.of("RRRRR", "RRRRR", "RRRRR", "tRRRR", "     "),
                            List.of("     ", "RRRRR", "RRRRR", "RRRRR", "     "), List.of("     ", "     ", " RRR ", " RRR ", "     "),
                            List.of("     ", "     ", " RRR ", "     ", "     ")),
                    grid(5, 5, 5)));
            o.put(BigMachine.DISTILLATION_COLUMN, old(BigMachine.DISTILLATION_COLUMN,
                    List.of(List.of(" e@t ", "     ", "a R  ", "     ", "  i  "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  Ra ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  Ra ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", " gRa ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "  R  ", "     ", "     "),
                            List.of("     ", "     ", "     ", "     ", "     ")),
                    grid(5, 18, 5)));
            o.put(BigMachine.COOLING_TOWER_LARGE, derived(BigMachine.COOLING_TOWER_LARGE, 'P', List.of(
                            "        PP@PP        ",
                            "        P~~~P        ",
                            "     PPP~~~~~PPP     ",
                            "     P~~~~~~~~~P     ",
                            "    P~~~~~~~~~~~P    ",
                            "  PP~~~~~~~~~~~~~PP  ",
                            "  P~~~~~~~~~~~~~~~P  ",
                            "  P~~~~~~~~~~~~~~~P  ",
                            "PP~~~~~~~~~~~~~~~~~PP",
                            "P~~~~~~~~~~~~~~~~~~~P",
                            "P~~~~~~~~~~~~~~~~~~~P",
                            "P~~~~~~~~~~~~~~~~~~~P",
                            "PP~~~~~~~~~~~~~~~~~PP",
                            "  P~~~~~~~~~~~~~~~P  ",
                            "  P~~~~~~~~~~~~~~~P  ",
                            "  PP~~~~~~~~~~~~~PP  ",
                            "    P~~~~~~~~~~~P    ",
                            "     P~~~~~~~~~P     ",
                            "     PPP~~~~~PPP     ",
                            "        P~~~P        ",
                            "        PPPPP        "),
                    new int[][] {{9, 0, 0, 'k'}, {11, 0, 0, 'k'}, {9, 0, 20, 'P'}, {11, 0, 20, 'P'}}));
            o.put(BigMachine.COOLING_TOWER_XL, derived(BigMachine.COOLING_TOWER_XL, ' ', List.of(
                            "                              P@P                              ",
                            "                         PPPPP~~~PPPPP                         ",
                            "                         P~~~~~~~~~~~P                         ",
                            "                         P~~~~~~~~~~~P                         ",
                            "                         P~~~~~~~~~~~P                         ",
                            "                         P~~~~~~~~~~~P                         ",
                            "              PPPPPPPPPPP~~~~~~~~~~~~~PPPPPPPPPPP              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "      PPPPPPPP~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~PPPPPPPP      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            " PPPPP~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~PPPPP ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P ",
                            " PPPPP~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~PPPPP ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P      ",
                            "      PPPPPPPP~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~PPPPPPPP      ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              P~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~~P              ",
                            "              PPPPPPPPPPP~~~~~~~~~~~~~PPPPPPPPPPP              ",
                            "                         P~~~~~~~~~~~P                         ",
                            "                         P~~~~~~~~~~~P                         ",
                            "                         P~~~~~~~~~~~P                         ",
                            "                         P~~~~~~~~~~~P                         ",
                            "                         PPPPPPPPPPPPP                         "),
                    new int[][] {{30, 0, 0, 'k'}, {32, 0, 0, 'k'}, {30, 0, 62, 'P'}, {32, 0, 62, 'P'}, {30, 0, 1, 'P'}, {31, 0, 1, 'P'}, {32, 0, 1, 'P'}}));
            olds = o;
        }
        return olds.get(m);
    }

    private record Job(ServerLevel level, BlockPos pos) {}

    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    public static boolean handles(BigMachine m) {
        return MACHINES.contains(m);
    }

    public static void add(ServerLevel level, BlockPos pos) {
        JOBS.add(new Job(level, pos.immutable()));
    }

    static void tick() {
        int n = JOBS.size();
        while (n-- > 0) {
            Job j = JOBS.poll();
            if (j.level().isLoaded(j.pos())) convert(j.level(), j.pos());
        }
    }

    static void clear() {
        JOBS.clear();
    }

    public static boolean convert(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BigMachineBlockEntity be) || !handles(be.machine())) return false;
        MachineKits.Placement pl = KitMarks.at(level, pos);
        MachineKits.Def legacy = oldDef(be.machine());
        int saved = saved(be);
        if (legacy != null) {
            if (pl == null && saved < 0) return false;
            MultiblockStructure s = legacy.structure();
            int rot = pl != null ? pl.rot() : saved;
            if (pl == null && s.matched(level, pos, rot) * 2 < s.size) return false;
            pl = new MachineKits.Placement(legacy, pos, rot);
        } else if (pl == null) {
            MachineKits.Def def = MachineKits.def(be.machine().id);
            if (def == null || saved < 0) return false;
            pl = new MachineKits.Placement(def, pos, saved);
        }
        return toChest(level, pos, pl, be.machine().id);
    }

    static int saved(BigMachineBlockEntity be) {
        return be.formedRot() >= 0 ? be.formedRot() : be.hiddenRot();
    }

    public static boolean turbinePorts(ServerLevel level, BlockPos pos, int savedRot, Runnable before) {
        MultiblockStructure old = MultiblockStructure.TURBINE_PORTS1;
        MachineKits.Placement mark = KitMarks.at(level, pos);
        if (mark == null && savedRot < 0) return false;
        int rot = mark != null ? mark.rot() : savedRot;
        MachineKits.Def def = new MachineKits.Def("turbine", old, grid(old.width(), old.height(), old.depth()),
                com.sqc.nuclearsq.registry.MultiblockRegistry.TURBINE_SHELL.get());
        return toChest(level, pos, new MachineKits.Placement(def, pos, rot), "turbine", before);
    }

    public static boolean toChest(ServerLevel level, BlockPos pos, MachineKits.Placement pl, String kitId) {
        return toChest(level, pos, pl, kitId, () -> {});
    }

    public static boolean toChest(ServerLevel level, BlockPos pos, MachineKits.Placement pl, String kitId, Runnable before) {
        var kit = KitRegistry.KITS.get(kitId);
        if (kit == null) return false;
        KitRefund.dismantle(level, pl, new ItemStack(kit.get()), before, () -> {
            if (pl.def().shell() != null) sweep(level, pl);
        });
        return true;
    }

    private static void sweep(ServerLevel level, MachineKits.Placement pl) {
        MultiblockStructure s = pl.def().structure();
        BlockPos a = s.world(pl.anchor(), pl.rot(), 0, 0, 0), b = s.world(pl.anchor(), pl.rot(), s.width() - 1, s.height() - 1, s.depth() - 1);
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX()), y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        Block shell = pl.def().shell();
        ArrayDeque<BlockPos> open = new ArrayDeque<>(pl.footprint());
        java.util.Set<BlockPos> seen = new java.util.HashSet<>(open);
        while (!open.isEmpty()) {
            BlockPos p = open.poll();
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                BlockPos q = p.relative(dir);
                if (q.getX() < x0 || q.getX() > x1 || q.getY() < y0 || q.getY() > y1 || q.getZ() < z0 || q.getZ() > z1 || !seen.add(q)) continue;
                var st = level.getBlockState(q);
                if (!st.is(shell)) continue;
                level.setBlock(q, com.sqc.nuclearsq.multiblock.Waterlog.leftover(st), Block.UPDATE_ALL);
                open.add(q);
            }
        }
    }
}
