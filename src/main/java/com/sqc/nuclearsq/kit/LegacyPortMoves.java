package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

public final class LegacyPortMoves {
    private LegacyPortMoves() {}

    private static final Set<BigMachine> MACHINES = Set.of(BigMachine.FOUNDRY, BigMachine.ACID_PLANT, BigMachine.CHEMICAL_LAB, BigMachine.UF6_CONVERTER, BigMachine.LEACHING_PLANT, BigMachine.ISOTOPE_CENTRIFUGE, BigMachine.PELLET_FACTORY, BigMachine.ENRICHMENT_CENTRIFUGE, BigMachine.RBMK_ASSEMBLY_PLANT, BigMachine.RBMK_DISASSEMBLY_PLANT, BigMachine.EMERGENCY_COOLING, BigMachine.QUANTUM_COMPUTER, BigMachine.CLEAN_ROOM, BigMachine.REPROCESSING_PLANT);

    private static Map<BigMachine, MachineKits.Def> olds;

    private static MachineKits.Def def(BigMachine m, Map<String, String> legend, List<List<String>> layers, int[][] cells) {
        List<String> first = layers.get(0);
        MultiblockStructure.Data data = new MultiblockStructure.Data(List.of(first.get(0).length(), layers.size(), first.size()), List.of(),
                legend, layers);
        return new MachineKits.Def(m.id, MultiblockStructure.fixed(m.id + "_ports4", data), cells, m.shellBlock());
    }

    public static synchronized MachineKits.Def oldDef(BigMachine m) {
        if (olds == null) {
            Map<BigMachine, MachineKits.Def> o = new EnumMap<>(BigMachine.class);
            o.put(BigMachine.FOUNDRY, def(BigMachine.FOUNDRY, Map.ofEntries(Map.entry("@", "nuclearsq:foundry_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("g", "nuclearsq:machine_port_gas_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RRR@RRR", "RRRRRRR", "RRRRRRR", "RRRRRRR", "eRRRRRi"),
                            List.of("RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRR ", "RRRRRRR"),
                            List.of("RRRRRR ", "RRRRRR ", "RRRRRR ", "RRRRRR ", "RtRRiRR"),
                            List.of("RRRRRR ", "RRRRRR ", "RRRRRR ", "RRRRRR ", "RRRgRRR"),
                            List.of("       ", " RRR   ", " RRR   ", "       ", "RRRRRRR")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 1, 4}, {0, 2, 0}, {0, 2, 1}, {0, 2, 2}, {0, 2, 3}, {0, 2, 4}, {0, 3, 0}, {0, 3, 1}, {0, 3, 2}, {0, 3, 3}, {0, 3, 4}, {0, 4, 4}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 1, 4}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {1, 2, 3}, {1, 2, 4}, {1, 3, 0}, {1, 3, 1}, {1, 3, 2}, {1, 3, 3}, {1, 3, 4}, {1, 4, 4}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 1, 4}, {2, 2, 0}, {2, 2, 1}, {2, 2, 2}, {2, 2, 3}, {2, 2, 4}, {2, 3, 0}, {2, 3, 1}, {2, 3, 2}, {2, 3, 3}, {2, 3, 4}, {2, 4, 1}, {2, 4, 2}, {2, 4, 4}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 1, 4}, {3, 2, 0}, {3, 2, 1}, {3, 2, 2}, {3, 2, 3}, {3, 2, 4}, {3, 3, 0}, {3, 3, 1}, {3, 3, 2}, {3, 3, 3}, {3, 3, 4}, {3, 4, 4}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 1, 0}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 1, 4}, {4, 2, 0}, {4, 2, 1}, {4, 2, 2}, {4, 2, 3}, {4, 2, 4}, {4, 3, 0}, {4, 3, 1}, {4, 3, 2}, {4, 3, 3}, {4, 3, 4}, {4, 4, 4}, {5, 0, 0}, {5, 0, 1}, {5, 0, 2}, {5, 0, 3}, {5, 0, 4}, {5, 1, 0}, {5, 1, 1}, {5, 1, 2}, {5, 1, 3}, {5, 1, 4}, {5, 2, 0}, {5, 2, 1}, {5, 2, 2}, {5, 2, 3}, {5, 2, 4}, {5, 3, 0}, {5, 3, 1}, {5, 3, 2}, {5, 3, 3}, {5, 3, 4}, {5, 4, 4}, {6, 0, 0}, {6, 0, 1}, {6, 0, 2}, {6, 0, 3}, {6, 0, 4}, {6, 1, 0}, {6, 1, 4}, {6, 2, 4}, {6, 3, 4}, {6, 4, 4}}));
            o.put(BigMachine.ACID_PLANT, def(BigMachine.ACID_PLANT, Map.ofEntries(Map.entry("@", "nuclearsq:acid_plant_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("a", "nuclearsq:machine_port_acid_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc"), Map.entry("w", "nuclearsq:machine_port_water_sqc")),
                    List.of(List.of("RRRR@RRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RRRRRRRRR", "RiwRRRaRa"),
                            List.of("    R  RR", "RRRRRRRRR", "RRRRRRRRR", "R RR  RRR", "R        ", "RRRRRRRRR", "iRRRRRRRR"),
                            List.of("    R    ", "RRRRRRRRR", "RRRRRRRR ", "      RRR", "         ", " RRR RRRR", "RRRReRtRR"),
                            List.of("         ", "    RRR  ", "    RRR  ", "      R  ", "         ", " RR  RR  ", "RRRRRRRRR"),
                            List.of("         ", "     RR  ", "     RR  ", "     RR  ", "     RR  ", " RRRRRR  ", "RRRRRRRRR")),
                    new int[][] {{0, 0, 1}, {0, 0, 2}, {0, 0, 6}, {0, 1, 1}, {0, 1, 2}, {0, 1, 6}, {0, 2, 6}, {0, 3, 6}, {0, 4, 6}, {1, 0, 1}, {1, 0, 2}, {1, 0, 5}, {1, 0, 6}, {1, 1, 1}, {1, 1, 2}, {1, 1, 5}, {1, 1, 6}, {1, 2, 1}, {1, 2, 2}, {1, 2, 5}, {1, 2, 6}, {1, 3, 5}, {1, 3, 6}, {1, 4, 6}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 0, 5}, {2, 0, 6}, {2, 1, 1}, {2, 1, 2}, {2, 1, 4}, {2, 1, 5}, {2, 1, 6}, {2, 2, 1}, {2, 2, 2}, {2, 2, 4}, {2, 2, 5}, {2, 2, 6}, {2, 3, 4}, {2, 3, 5}, {2, 3, 6}, {2, 4, 6}, {3, 0, 1}, {3, 0, 2}, {3, 0, 5}, {3, 0, 6}, {3, 1, 1}, {3, 1, 2}, {3, 1, 5}, {3, 1, 6}, {3, 2, 1}, {3, 2, 2}, {3, 2, 6}, {3, 3, 6}, {3, 4, 6}, {4, 0, 1}, {4, 0, 2}, {4, 0, 5}, {4, 0, 6}, {4, 1, 1}, {4, 1, 2}, {4, 1, 5}, {4, 1, 6}, {4, 2, 1}, {4, 2, 2}, {4, 2, 6}, {4, 3, 6}, {4, 4, 6}, {5, 0, 1}, {5, 0, 2}, {5, 0, 5}, {5, 0, 6}, {5, 1, 1}, {5, 1, 2}, {5, 1, 5}, {5, 1, 6}, {5, 2, 1}, {5, 2, 2}, {5, 2, 6}, {5, 3, 1}, {5, 3, 2}, {5, 3, 6}, {5, 4, 6}, {6, 0, 1}, {6, 0, 2}, {6, 0, 5}, {6, 0, 6}, {6, 1, 1}, {6, 1, 2}, {6, 1, 5}, {6, 1, 6}, {6, 2, 1}, {6, 2, 2}, {6, 2, 5}, {6, 2, 6}, {6, 3, 1}, {6, 3, 2}, {6, 3, 5}, {6, 3, 6}, {6, 4, 6}, {7, 0, 0}, {7, 0, 1}, {7, 0, 2}, {7, 0, 3}, {7, 0, 5}, {7, 0, 6}, {7, 1, 0}, {7, 1, 1}, {7, 1, 3}, {7, 1, 5}, {7, 1, 6}, {7, 2, 1}, {7, 2, 3}, {7, 2, 5}, {7, 2, 6}, {7, 3, 6}, {7, 4, 6}, {8, 0, 0}, {8, 0, 1}, {8, 0, 2}, {8, 0, 3}, {8, 0, 4}, {8, 0, 5}, {8, 0, 6}, {8, 1, 0}, {8, 1, 1}, {8, 1, 2}, {8, 1, 3}, {8, 1, 4}, {8, 1, 5}, {8, 1, 6}, {8, 2, 1}, {8, 2, 2}, {8, 2, 3}, {8, 2, 4}, {8, 2, 5}, {8, 2, 6}, {8, 3, 6}, {8, 4, 6}}));
            o.put(BigMachine.CHEMICAL_LAB, def(BigMachine.CHEMICAL_LAB, Map.ofEntries(Map.entry("@", "nuclearsq:chemical_lab_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("a", "nuclearsq:machine_port_acid_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("g", "nuclearsq:machine_port_gas_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc"), Map.entry("w", "nuclearsq:machine_port_water_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "RRRRR", "RRRRR", "aRiRa"),
                            List.of("RR  R", "R    ", " RRRR", "R RRR", "RgwaR"),
                            List.of("     ", "RRR  ", " RRRR", "RRRRR", "aRiRa"),
                            List.of("     ", "RRR  ", " RRR ", "RRRRR", "ReRtR")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 4}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 1, 4}, {0, 2, 1}, {0, 2, 2}, {0, 2, 3}, {0, 2, 4}, {0, 3, 4}, {1, 0, 0}, {1, 0, 2}, {1, 0, 4}, {1, 1, 0}, {1, 1, 2}, {1, 1, 4}, {1, 2, 2}, {1, 2, 4}, {1, 3, 4}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 1, 4}, {2, 2, 1}, {2, 2, 2}, {2, 2, 3}, {2, 2, 4}, {2, 3, 2}, {2, 3, 4}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 2}, {3, 1, 3}, {3, 1, 4}, {3, 2, 2}, {3, 2, 3}, {3, 2, 4}, {3, 3, 3}, {3, 3, 4}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 4}, {4, 1, 0}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 1, 4}, {4, 2, 3}, {4, 2, 4}, {4, 3, 4}}));
            o.put(BigMachine.UF6_CONVERTER, def(BigMachine.UF6_CONVERTER, Map.ofEntries(Map.entry("@", "nuclearsq:uf6_converter_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("a", "nuclearsq:machine_port_acid_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("g", "nuclearsq:machine_port_gas_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "RRRRR", "RRRRR", "RaeRg"),
                            List.of("    R", "RRRR ", "R    ", "RRRRR", "RRRRR"),
                            List.of("     ", "RR   ", "  RR ", "RRRRR", "iRRtR"),
                            List.of("     ", "     ", "  RR ", "RRRR ", "RRRRR")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 1, 4}, {0, 2, 0}, {0, 2, 1}, {0, 2, 2}, {0, 2, 3}, {0, 2, 4}, {0, 3, 2}, {0, 3, 3}, {0, 3, 4}, {1, 0, 1}, {1, 0, 3}, {1, 0, 4}, {1, 1, 1}, {1, 1, 3}, {1, 1, 4}, {1, 2, 1}, {1, 2, 3}, {1, 2, 4}, {1, 3, 3}, {1, 3, 4}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 1, 2}, {2, 1, 3}, {2, 1, 4}, {2, 2, 2}, {2, 2, 3}, {2, 2, 4}, {2, 3, 4}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 1, 4}, {3, 2, 2}, {3, 2, 3}, {3, 2, 4}, {3, 3, 4}, {4, 0, 0}, {4, 0, 3}, {4, 0, 4}, {4, 1, 0}, {4, 1, 4}, {4, 2, 4}, {4, 3, 4}}));
            o.put(BigMachine.LEACHING_PLANT, def(BigMachine.LEACHING_PLANT, Map.ofEntries(Map.entry("@", "nuclearsq:leaching_plant_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("a", "nuclearsq:machine_port_acid_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc"), Map.entry("w", "nuclearsq:machine_port_water_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "RRRRR", "RRRRR", "RReiR"),
                            List.of("RR  R", "RRR  ", "     ", "RRRRR", "RaRRR"),
                            List.of("     ", " R   ", "     ", "RRRRR", "iRRtw"),
                            List.of("     ", "     ", "     ", "R R R", "RRRRR")),
                    new int[][] {{0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 1, 4}, {0, 2, 2}, {0, 2, 3}, {0, 2, 4}, {0, 3, 3}, {0, 3, 4}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 1, 4}, {1, 2, 3}, {1, 2, 4}, {1, 3, 4}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 1, 4}, {2, 2, 2}, {2, 2, 3}, {2, 2, 4}, {2, 3, 3}, {2, 3, 4}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 3}, {3, 1, 4}, {3, 2, 3}, {3, 2, 4}, {3, 3, 4}, {4, 0, 0}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 1, 0}, {4, 1, 2}, {4, 1, 3}, {4, 1, 4}, {4, 2, 2}, {4, 2, 3}, {4, 2, 4}, {4, 3, 3}, {4, 3, 4}}));
            o.put(BigMachine.ISOTOPE_CENTRIFUGE, def(BigMachine.ISOTOPE_CENTRIFUGE, Map.ofEntries(Map.entry("@", "nuclearsq:isotope_centrifuge_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "RRRRR", "RRRRR", "RReRR"),
                            List.of("    R", "     ", "RRRRR", "R   R", "RRRtR"),
                            List.of("    R", "     ", "RRRRR", "R   R", "RRRRR"),
                            List.of("     ", "     ", "RRRRR", "R   R", "RRRRR"),
                            List.of("     ", "     ", "RRRRR", "RRRRR", "RRRRR"),
                            List.of("     ", "     ", "RRRRR", "R   R", "iRRRi")),
                    new int[][] {{0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 1, 2}, {0, 1, 4}, {0, 2, 2}, {0, 2, 4}, {0, 3, 2}, {0, 3, 4}, {0, 4, 2}, {0, 4, 4}, {0, 5, 4}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 1, 2}, {1, 1, 4}, {1, 2, 2}, {1, 2, 4}, {1, 3, 2}, {1, 3, 4}, {1, 4, 2}, {1, 4, 4}, {1, 5, 4}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 1, 2}, {2, 1, 4}, {2, 2, 2}, {2, 2, 4}, {2, 3, 2}, {2, 3, 4}, {2, 4, 2}, {2, 4, 4}, {2, 5, 4}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 2}, {3, 1, 4}, {3, 2, 2}, {3, 2, 4}, {3, 3, 2}, {3, 3, 4}, {3, 4, 2}, {3, 4, 4}, {3, 5, 4}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 1, 0}, {4, 1, 2}, {4, 1, 4}, {4, 2, 2}, {4, 2, 4}, {4, 3, 2}, {4, 3, 4}, {4, 4, 2}, {4, 4, 4}, {4, 5, 4}}));
            o.put(BigMachine.PELLET_FACTORY, def(BigMachine.PELLET_FACTORY, Map.ofEntries(Map.entry("@", "nuclearsq:pellet_factory_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "RRRRR", "RRRRR", "RReRi"),
                            List.of("R    ", "RRRRR", "RRRRR", "RRRRR", "RRRRR"),
                            List.of("     ", "RRR  ", "RRRRR", "RRR  ", "RRRtR"),
                            List.of("     ", "RRR  ", "RRR  ", "RRR  ", "iRRRR")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 1, 0}, {0, 1, 2}, {0, 1, 3}, {0, 1, 4}, {0, 2, 4}, {0, 3, 1}, {0, 3, 2}, {0, 3, 3}, {0, 3, 4}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 1, 2}, {1, 1, 3}, {1, 1, 4}, {1, 2, 4}, {1, 3, 1}, {1, 3, 2}, {1, 3, 3}, {1, 3, 4}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 1, 4}, {2, 2, 4}, {2, 3, 1}, {2, 3, 2}, {2, 3, 3}, {2, 3, 4}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 1, 4}, {3, 2, 2}, {3, 2, 4}, {3, 3, 4}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 1, 4}, {4, 2, 2}, {4, 2, 4}, {4, 3, 4}}));
            o.put(BigMachine.ENRICHMENT_CENTRIFUGE, def(BigMachine.ENRICHMENT_CENTRIFUGE, Map.ofEntries(Map.entry("@", "nuclearsq:enrichment_centrifuge_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("g", "nuclearsq:machine_port_gas_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "RRRRR", "RRRRR", "RRReR"),
                            List.of("    R", "RRRRR", "     ", "RRRRR", "RRRRt"),
                            List.of("     ", "RRRRR", "     ", "RRRRR", "RRRRR"),
                            List.of("     ", "RRRRR", "RRRRR", "RRRRR", "iRigR")),
                    new int[][] {{0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 1, 1}, {0, 1, 3}, {0, 1, 4}, {0, 2, 1}, {0, 2, 3}, {0, 2, 4}, {0, 3, 1}, {0, 3, 2}, {0, 3, 3}, {0, 3, 4}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 1, 4}, {1, 2, 1}, {1, 2, 2}, {1, 2, 3}, {1, 2, 4}, {1, 3, 1}, {1, 3, 2}, {1, 3, 3}, {1, 3, 4}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 1, 4}, {2, 2, 1}, {2, 2, 2}, {2, 2, 3}, {2, 2, 4}, {2, 3, 1}, {2, 3, 2}, {2, 3, 3}, {2, 3, 4}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 1, 4}, {3, 2, 1}, {3, 2, 2}, {3, 2, 3}, {3, 2, 4}, {3, 3, 1}, {3, 3, 2}, {3, 3, 3}, {3, 3, 4}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 1, 0}, {4, 1, 1}, {4, 1, 3}, {4, 1, 4}, {4, 2, 1}, {4, 2, 3}, {4, 2, 4}, {4, 3, 1}, {4, 3, 2}, {4, 3, 3}, {4, 3, 4}}));
            o.put(BigMachine.RBMK_ASSEMBLY_PLANT, def(BigMachine.RBMK_ASSEMBLY_PLANT, Map.ofEntries(Map.entry("@", "nuclearsq:rbmk_assembly_plant_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RRRRR@RRRRR", "RRRRRRRRRRR", "RRRRRRRRRRR", "RRRRRRReRRR"),
                            List.of("RRRRRRRRRRR", "RRRRRRRRRRR", "RRRRRRRRRRR", "iRRRRtRRRRi"),
                            List.of("RRRRRRRRRRR", "RRRRRRRRRRR", "RRRRRRRRRRR", "RRRRRRRRRRR"),
                            List.of("           ", "         R ", "           ", "RRRRRRRRRRR")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 2, 1}, {0, 2, 2}, {0, 2, 3}, {0, 3, 3}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {1, 2, 3}, {1, 3, 3}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 2, 0}, {2, 2, 1}, {2, 2, 2}, {2, 2, 3}, {2, 3, 3}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 2, 0}, {3, 2, 1}, {3, 2, 2}, {3, 2, 3}, {3, 3, 3}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 1, 0}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 2, 0}, {4, 2, 1}, {4, 2, 2}, {4, 2, 3}, {4, 3, 3}, {5, 0, 0}, {5, 0, 1}, {5, 0, 2}, {5, 0, 3}, {5, 1, 0}, {5, 1, 1}, {5, 1, 2}, {5, 1, 3}, {5, 2, 0}, {5, 2, 1}, {5, 2, 2}, {5, 2, 3}, {5, 3, 3}, {6, 0, 0}, {6, 0, 1}, {6, 0, 2}, {6, 0, 3}, {6, 1, 0}, {6, 1, 1}, {6, 1, 2}, {6, 1, 3}, {6, 2, 0}, {6, 2, 1}, {6, 2, 2}, {6, 2, 3}, {6, 3, 3}, {7, 0, 0}, {7, 0, 1}, {7, 0, 2}, {7, 0, 3}, {7, 1, 0}, {7, 1, 1}, {7, 1, 2}, {7, 1, 3}, {7, 2, 0}, {7, 2, 1}, {7, 2, 2}, {7, 2, 3}, {7, 3, 3}, {8, 0, 0}, {8, 0, 1}, {8, 0, 2}, {8, 0, 3}, {8, 1, 0}, {8, 1, 1}, {8, 1, 2}, {8, 1, 3}, {8, 2, 0}, {8, 2, 1}, {8, 2, 2}, {8, 2, 3}, {8, 3, 3}, {9, 0, 0}, {9, 0, 1}, {9, 0, 2}, {9, 0, 3}, {9, 1, 0}, {9, 1, 1}, {9, 1, 2}, {9, 1, 3}, {9, 2, 0}, {9, 2, 1}, {9, 2, 2}, {9, 2, 3}, {9, 3, 1}, {9, 3, 3}, {10, 0, 0}, {10, 0, 1}, {10, 0, 2}, {10, 0, 3}, {10, 1, 1}, {10, 1, 2}, {10, 1, 3}, {10, 2, 1}, {10, 2, 2}, {10, 2, 3}, {10, 3, 3}}));
            o.put(BigMachine.RBMK_DISASSEMBLY_PLANT, def(BigMachine.RBMK_DISASSEMBLY_PLANT, Map.ofEntries(Map.entry("@", "nuclearsq:rbmk_disassembly_plant_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RRRRR@RRRRR", "RRRRRRRRRRR", "RRRRRRRRRRR", "RRRRRRReRRR"),
                            List.of(" RRRRRRRRR ", "RRRRRRRRRRR", "RRRRRRRRRRR", "iRRRRtRRRRi"),
                            List.of("RRRRRRRRRRR", "RRRRRRRRRRR", "RRRRRRRRRRR", "RRRRRRRRRRR"),
                            List.of("           ", "         R ", "           ", "RRRRRRRRRRR")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 2, 1}, {0, 2, 2}, {0, 2, 3}, {0, 3, 3}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {1, 2, 3}, {1, 3, 3}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 2, 0}, {2, 2, 1}, {2, 2, 2}, {2, 2, 3}, {2, 3, 3}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 2, 0}, {3, 2, 1}, {3, 2, 2}, {3, 2, 3}, {3, 3, 3}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 1, 0}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 2, 0}, {4, 2, 1}, {4, 2, 2}, {4, 2, 3}, {4, 3, 3}, {5, 0, 0}, {5, 0, 1}, {5, 0, 2}, {5, 0, 3}, {5, 1, 0}, {5, 1, 1}, {5, 1, 2}, {5, 1, 3}, {5, 2, 0}, {5, 2, 1}, {5, 2, 2}, {5, 2, 3}, {5, 3, 3}, {6, 0, 0}, {6, 0, 1}, {6, 0, 2}, {6, 0, 3}, {6, 1, 0}, {6, 1, 1}, {6, 1, 2}, {6, 1, 3}, {6, 2, 0}, {6, 2, 1}, {6, 2, 2}, {6, 2, 3}, {6, 3, 3}, {7, 0, 0}, {7, 0, 1}, {7, 0, 2}, {7, 0, 3}, {7, 1, 0}, {7, 1, 1}, {7, 1, 2}, {7, 1, 3}, {7, 2, 0}, {7, 2, 1}, {7, 2, 2}, {7, 2, 3}, {7, 3, 3}, {8, 0, 0}, {8, 0, 1}, {8, 0, 2}, {8, 0, 3}, {8, 1, 0}, {8, 1, 1}, {8, 1, 2}, {8, 1, 3}, {8, 2, 0}, {8, 2, 1}, {8, 2, 2}, {8, 2, 3}, {8, 3, 3}, {9, 0, 0}, {9, 0, 1}, {9, 0, 2}, {9, 0, 3}, {9, 1, 0}, {9, 1, 1}, {9, 1, 2}, {9, 1, 3}, {9, 2, 0}, {9, 2, 1}, {9, 2, 2}, {9, 2, 3}, {9, 3, 1}, {9, 3, 3}, {10, 0, 0}, {10, 0, 1}, {10, 0, 2}, {10, 0, 3}, {10, 1, 1}, {10, 1, 2}, {10, 1, 3}, {10, 2, 3}, {10, 3, 3}}));
            o.put(BigMachine.EMERGENCY_COOLING, def(BigMachine.EMERGENCY_COOLING, Map.ofEntries(Map.entry("@", "nuclearsq:emergency_cooling_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("a", "nuclearsq:machine_port_acid_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("p", "nuclearsq:machine_port_primary_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc"), Map.entry("w", "nuclearsq:machine_port_water_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "RRRRR", "RRRRR", "RRRRR", "RRRRR", "aRRRe"),
                            List.of("RRRRR", "RRRRR", "RRRRR", "RRRRR", "RRRRR", " R   ", "RwRRR"),
                            List.of("RRRR ", "RRRR ", "RRRRR", "RRRR ", "RRRR ", " R   ", "RRtRR"),
                            List.of("RRRR ", "RRR R", "RRRRR", "RRR R", "RRRRR", "    R", "RRRRp")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 0, 5}, {0, 0, 6}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 1, 4}, {0, 1, 6}, {0, 2, 0}, {0, 2, 1}, {0, 2, 2}, {0, 2, 3}, {0, 2, 4}, {0, 2, 6}, {0, 3, 0}, {0, 3, 4}, {0, 3, 6}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 0, 5}, {1, 0, 6}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 1, 4}, {1, 1, 5}, {1, 1, 6}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {1, 2, 3}, {1, 2, 4}, {1, 2, 6}, {1, 3, 0}, {1, 3, 1}, {1, 3, 2}, {1, 3, 3}, {1, 3, 4}, {1, 3, 6}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 0, 5}, {2, 0, 6}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 1, 4}, {2, 1, 6}, {2, 2, 0}, {2, 2, 1}, {2, 2, 2}, {2, 2, 3}, {2, 2, 4}, {2, 2, 6}, {2, 3, 0}, {2, 3, 1}, {2, 3, 2}, {2, 3, 3}, {2, 3, 4}, {2, 3, 6}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 0, 5}, {3, 0, 6}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 1, 4}, {3, 1, 6}, {3, 2, 0}, {3, 2, 1}, {3, 2, 2}, {3, 2, 3}, {3, 2, 4}, {3, 2, 6}, {3, 3, 6}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 0, 5}, {4, 0, 6}, {4, 1, 0}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 1, 4}, {4, 1, 6}, {4, 2, 6}, {4, 3, 6}}));
            o.put(BigMachine.QUANTUM_COMPUTER, def(BigMachine.QUANTUM_COMPUTER, Map.ofEntries(Map.entry("@", "nuclearsq:quantum_computer_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RRR@RRR", "RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRRR", "RRRRRRR", "eRRRRRi"),
                            List.of("RRR  RR", "RRR RR ", " R   R ", " R R RR", " RRRRRR", "     RR", "RRtRiRR"),
                            List.of("RRR    ", "RRR RR ", " R R R ", " RRRRRR", " RRRRRR", "     RR", "RRRRRRR"),
                            List.of("RRR    ", "RRR RR ", " R R R ", "RRRRRR ", " RRRRR ", "       ", "RRRRRRR"),
                            List.of("       ", "RRRRRR ", "RR R R ", "RRRRRR ", " RRRRR ", "       ", "RRRRRRR"),
                            List.of("       ", " RRRRR ", " RRRRR ", " RRRRR ", " RRRRR ", "       ", "RRRRRRR")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 6}, {0, 1, 0}, {0, 1, 1}, {0, 1, 6}, {0, 2, 0}, {0, 2, 1}, {0, 2, 6}, {0, 3, 0}, {0, 3, 1}, {0, 3, 6}, {0, 4, 6}, {0, 5, 6}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 0, 6}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 1, 4}, {1, 1, 6}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {1, 2, 3}, {1, 2, 4}, {1, 2, 6}, {1, 3, 0}, {1, 3, 1}, {1, 3, 2}, {1, 3, 3}, {1, 3, 4}, {1, 3, 6}, {1, 4, 2}, {1, 4, 3}, {1, 4, 4}, {1, 4, 6}, {1, 5, 2}, {1, 5, 3}, {1, 5, 4}, {1, 5, 6}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 0, 6}, {2, 1, 0}, {2, 1, 1}, {2, 1, 6}, {2, 2, 0}, {2, 2, 1}, {2, 2, 6}, {2, 3, 0}, {2, 3, 1}, {2, 3, 6}, {2, 4, 6}, {2, 5, 2}, {2, 5, 3}, {2, 5, 4}, {2, 5, 6}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 0, 6}, {3, 1, 6}, {3, 2, 6}, {3, 3, 6}, {3, 4, 6}, {3, 5, 2}, {3, 5, 3}, {3, 5, 4}, {3, 5, 6}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 0, 6}, {4, 1, 6}, {4, 2, 6}, {4, 3, 6}, {4, 4, 6}, {4, 5, 2}, {4, 5, 3}, {4, 5, 4}, {4, 5, 6}, {5, 0, 0}, {5, 0, 2}, {5, 0, 3}, {5, 0, 4}, {5, 0, 5}, {5, 0, 6}, {5, 1, 0}, {5, 1, 2}, {5, 1, 3}, {5, 1, 4}, {5, 1, 5}, {5, 1, 6}, {5, 2, 0}, {5, 2, 2}, {5, 2, 3}, {5, 2, 4}, {5, 2, 5}, {5, 2, 6}, {5, 3, 2}, {5, 3, 3}, {5, 3, 4}, {5, 3, 6}, {5, 4, 2}, {5, 4, 3}, {5, 4, 4}, {5, 4, 6}, {5, 5, 2}, {5, 5, 3}, {5, 5, 4}, {5, 5, 6}, {6, 0, 0}, {6, 0, 4}, {6, 0, 5}, {6, 0, 6}, {6, 1, 0}, {6, 1, 4}, {6, 1, 5}, {6, 1, 6}, {6, 2, 0}, {6, 2, 4}, {6, 2, 5}, {6, 2, 6}, {6, 3, 6}, {6, 4, 6}, {6, 5, 6}}));
            o.put(BigMachine.CLEAN_ROOM, def(BigMachine.CLEAN_ROOM, Map.ofEntries(Map.entry("@", "nuclearsq:clean_room_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "RRRRR", "RRRRR", "eRRRi"),
                            List.of("RRRRR", "RRRRR", "RRRRR", "RRRRR", "RtRRR"),
                            List.of("RRRRR", "RRRRR", "RRRRR", "RRRRR", "RRiRR"),
                            List.of("RRRRR", "RRRRR", "RRRRR", "RRRRR", "RRRRR"),
                            List.of("RRRRR", "RRRRR", "RRRRR", "RRRRR", "RRRRR")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 1, 4}, {0, 2, 0}, {0, 2, 1}, {0, 2, 2}, {0, 2, 3}, {0, 2, 4}, {0, 3, 0}, {0, 3, 1}, {0, 3, 2}, {0, 3, 3}, {0, 3, 4}, {0, 4, 0}, {0, 4, 1}, {0, 4, 2}, {0, 4, 3}, {0, 4, 4}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 1, 4}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {1, 2, 3}, {1, 2, 4}, {1, 3, 0}, {1, 3, 1}, {1, 3, 2}, {1, 3, 3}, {1, 3, 4}, {1, 4, 0}, {1, 4, 1}, {1, 4, 2}, {1, 4, 3}, {1, 4, 4}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {2, 1, 0}, {2, 1, 1}, {2, 1, 2}, {2, 1, 3}, {2, 1, 4}, {2, 2, 0}, {2, 2, 1}, {2, 2, 2}, {2, 2, 3}, {2, 2, 4}, {2, 3, 0}, {2, 3, 1}, {2, 3, 2}, {2, 3, 3}, {2, 3, 4}, {2, 4, 0}, {2, 4, 1}, {2, 4, 2}, {2, 4, 3}, {2, 4, 4}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 1, 3}, {3, 1, 4}, {3, 2, 0}, {3, 2, 1}, {3, 2, 2}, {3, 2, 3}, {3, 2, 4}, {3, 3, 0}, {3, 3, 1}, {3, 3, 2}, {3, 3, 3}, {3, 3, 4}, {3, 4, 0}, {3, 4, 1}, {3, 4, 2}, {3, 4, 3}, {3, 4, 4}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 1, 0}, {4, 1, 1}, {4, 1, 2}, {4, 1, 3}, {4, 1, 4}, {4, 2, 0}, {4, 2, 1}, {4, 2, 2}, {4, 2, 3}, {4, 2, 4}, {4, 3, 0}, {4, 3, 1}, {4, 3, 2}, {4, 3, 3}, {4, 3, 4}, {4, 4, 0}, {4, 4, 1}, {4, 4, 2}, {4, 4, 3}, {4, 4, 4}}));
            o.put(BigMachine.REPROCESSING_PLANT, def(BigMachine.REPROCESSING_PLANT, Map.ofEntries(Map.entry("@", "nuclearsq:reprocessing_plant_controller_sqc"), Map.entry("R", "nuclearsq:reactor_casing_sqc"), Map.entry("e", "nuclearsq:machine_port_energy_sqc"), Map.entry("i", "nuclearsq:machine_port_item_sqc"), Map.entry("t", "nuclearsq:machine_port_terminal_sqc")),
                    List.of(List.of("RR@RR", "RRRRR", "eRRRi", "RRRRR", "RRRRR"),
                            List.of("RR RR", "RR RR", "     ", "RR RR", "Rt RR"),
                            List.of("   R ", " R R ", "     ", "RR RR", "RR RR"),
                            List.of("     ", " i R ", "     ", "     ", "     ")),
                    new int[][] {{0, 0, 0}, {0, 0, 1}, {0, 0, 2}, {0, 0, 3}, {0, 0, 4}, {0, 1, 0}, {0, 1, 1}, {0, 1, 2}, {0, 1, 3}, {0, 1, 4}, {0, 2, 0}, {0, 2, 1}, {0, 2, 2}, {0, 2, 3}, {0, 2, 4}, {0, 3, 3}, {0, 3, 4}, {1, 0, 0}, {1, 0, 1}, {1, 0, 2}, {1, 0, 3}, {1, 0, 4}, {1, 1, 0}, {1, 1, 1}, {1, 1, 2}, {1, 1, 3}, {1, 1, 4}, {1, 2, 0}, {1, 2, 1}, {1, 2, 2}, {1, 2, 3}, {1, 2, 4}, {1, 3, 1}, {1, 3, 3}, {1, 3, 4}, {2, 0, 0}, {2, 0, 1}, {2, 0, 2}, {2, 0, 3}, {2, 0, 4}, {3, 0, 0}, {3, 0, 1}, {3, 0, 2}, {3, 0, 3}, {3, 0, 4}, {3, 1, 0}, {3, 1, 1}, {3, 1, 2}, {3, 2, 0}, {3, 2, 1}, {3, 2, 2}, {3, 3, 1}, {4, 0, 0}, {4, 0, 1}, {4, 0, 2}, {4, 0, 3}, {4, 0, 4}, {4, 1, 0}, {4, 1, 1}, {4, 1, 2}, {4, 2, 0}, {4, 2, 1}, {4, 2, 2}, {4, 3, 1}}));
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
        MachineKits.Def legacy = oldDef(be.machine());
        if (legacy == null) return false;
        MachineKits.Placement mark = KitMarks.at(level, pos);
        MultiblockStructure s = legacy.structure();
        int rot = mark != null ? mark.rot() : s.bestRot(level, pos);
        if (s.matched(level, pos, rot) < s.size) return false;
        var kit = KitRegistry.KITS.get(be.machine().id);
        if (kit == null) return false;
        KitRefund.dismantle(level, new MachineKits.Placement(legacy, pos, rot), new ItemStack(kit.get()), () -> {}, () -> {});
        return true;
    }
}
