package com.sqc.nuclearsq.progression;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class Guide {
    private Guide() {}

    public record Step(String key, String page, List<String> need, List<String> show) {}

    public enum Track { PWR, RBMK }

    public record Chapter(String id, @javax.annotation.Nullable Track track, List<Step> steps) {
        public String page() {
            return "guide_" + id;
        }
    }

    public static final String OVERVIEW = "guide_overview";

    private static Step machine(String id, String page) {
        return new Step(id, page, List.of("i:" + id + "_kit_sqc", "m:formed:" + id), List.of(id + "_kit_sqc"));
    }

    private static Step item(String key, String page, String... items) {
        List<String> need = new ArrayList<>();
        for (String i : items) need.add("i:" + i);
        return new Step(key, page, need, List.of(items));
    }

    private static Step circuit() {
        return item("circuit", "micro_assembler", "basic_circuit_sqc");
    }

    private static Step step(String key, String page, List<String> need, List<String> show) {
        return new Step(key, page, need, show);
    }

    private static Chapter chapter(String id, Step... steps) {
        return new Chapter(id, null, List.of(steps));
    }

    private static Chapter chapter(Track track, String id, Step... steps) {
        return new Chapter(id, track, List.of(steps));
    }

    private static Step machines(String key, String page, String... ids) {
        List<String> need = new ArrayList<>(), show = new ArrayList<>();
        for (String id : ids) {
            need.add("i:" + id + "_kit_sqc");
            need.add("m:formed:" + id);
            show.add(id + "_kit_sqc");
        }
        return new Step(key, page, need, show);
    }

    private static final Step PIPES = item("pipes", "transport_pipes", "pipe_basic_sqc", "pipe_reinforced_sqc");
    private static final Step SEPARATOR = machine("steam_separator", "big_separator");
    private static final Step TURBINE = machine("turbine", "energy_turbine");
    private static final Step SHAFT = step("shaft", "energy_shaft", List.of("i:shaft_generator_kit_sqc", "i:shaft_coupling_sqc", "m:formed:shaft_generator"),
            List.of("shaft_generator_kit_sqc", "shaft_coupling_sqc"));
    private static final Step POWER_CABLE = item("power_cable", "transport_cables", "cable_reinforced_sqc");
    private static final Step REPROCESSING = machine("reprocessing_plant", "reprocessing_plant");
    private static final Step CASTOR = item("castor", "rod_castor", "castor_large_sqc");
    private static final Step REPOSITORY = machine("waste_repository", "rod_repository");

    public static final List<Chapter> CHAPTERS = List.of(
            chapter("start",
                    item("small_kit", "small_parts_assembler", "small_parts_assembler_kit_sqc"),
                    item("coal_kit", "energy_start", "coal_generator_kit_sqc"),
                    step("coal_place", "energy_start", List.of("m:formed:coal_generator"), List.of("coal_generator_kit_sqc")),
                    step("small_place", "small_parts_assembler", List.of("m:formed:small_parts_assembler"), List.of("small_parts_assembler_kit_sqc")),
                    step("power_small", "energy_start", List.of("m:power:coal_generator"), List.of("cable_basic_sqc", "coal_generator_kit_sqc")),
                    step("terminal", "mach_terminals", List.of("m:terminal"), List.of()),
                    item("wrench", "mach_blueprint", "wrench_sqc"),
                    machine("kiln", "kiln"),
                    machine("greenhouse_mini", "greenhouse_mini"),
                    machine("greenhouse_small", "greenhouse_small"),
                    machine("greenhouse_large", "greenhouse_large")),
            chapter("first",
                    machine("micro_assembler", "micro_assembler"),
                    circuit(),
                    item("steel", "intro_materials", "steel_sheet_sqc"),
                    item("plate", "intro_materials", "reactor_plate_sqc"),
                    item("casing", "intro_materials", "reactor_casing_sqc"),
                    item("board", "intro_materials", "control_board_1_sqc"),
                    item("ports", "cool_plant", "machine_port_energy_sqc", "machine_port_item_sqc"),
                    machine("plate_mill", "plate_mill"),
                    machine("cnc_mill", "cnc_mill"),
                    machine("hammer_mill", "hammer_mill"),
                    machine("composter", "composter"),
                    item("reactor_kit", "reactor_assembler", "reactor_assembler_kit_sqc"),
                    step("reactor_place", "reactor_assembler", List.of("m:formed:reactor_assembler"), List.of("reactor_assembler_kit_sqc"))),
            chapter("materials",
                    item("zirc_dust", "intro_materials", "zirconium_dust_sqc"),
                    item("zirc_ingot", "intro_materials", "zirconium_ingot_sqc"),
                    item("zircaloy", "intro_materials", "zircaloy_sheet_sqc"),
                    machine("heavy_assembler", "mach_heavy"),
                    machine("blast_furnace", "blast_furnace")),
            chapter("chem",
                    machine("acid_plant", "rod_acid"),
                    machine("polymer_plant", "rod_polymer"),
                    machine("oil_derrick", "oil_derrick"),
                    machine("distillation_column", "distillation_column"),
                    machine("cracker", "cracker"),
                    machine("gas_generator", "gas_generator"),
                    machine("emergency_diesel", "emergency_diesel"),
                    machine("storage_tank_small", "storage_tank_small"),
                    machine("storage_tank_large", "storage_tank_large"),
                    machine("storage_tank_huge", "storage_tank_huge")),
            chapter("chips",
                    machine("foundry", "rod_foundry"),
                    machine("chemical_lab", "rod_chemlab"),
                    item("silicon", "chips_chain", "silicon_raw_sqc", "silicon_pure_sqc"),
                    item("wafer", "chips_chain", "silicon_wafer_sqc"),
                    item("chip_1", "chips_chain", "chip_1_sqc"),
                    item("arm", "robot_arm", "robot_arm_sqc"),
                    machine("solder_machine", "solder_machine"),
                    item("chip_2", "chips_chain", "chip_2_sqc"),
                    machine("clean_room", "clean_room"),
                    item("chip_3", "chips_chain", "chip_3_sqc")),
            chapter("storage",
                    item("cable", "data_net", "data_cable_sqc"),
                    machine("server_rack_small", "storage_racks"),
                    item("compute", "storage_compute", "cpu_module_1_sqc", "ram_module_512mb_sqc"),
                    item("drive", "storage_drives", "hard_drive_1_sqc"),
                    item("storage_terminal", "storage_terminal", "storage_terminal_sqc"),
                    item("storage_monitor", "storage_monitor", "data_power_sqc")),
            chapter("control",
                    step("terminal_open", "data_net", List.of("i:data_terminal_sqc", "m:data_terminal"), List.of("data_terminal_sqc")),
                    step("terminal_net", "data_net", List.of("m:data_terminal_net"), List.of("data_cable_sqc", "data_terminal_sqc")),
                    item("scanner", "data_scanner", "net_scanner_sqc"),
                    step("console", "data_console", List.of("i:data_console_sqc", "m:console"), List.of("data_console_sqc")),
                    step("gauge", "data_instruments", List.of("i:data_value_panel_sqc"), List.of("data_value_sqc", "data_value_panel_sqc", "data_gauge_sqc", "data_bar_sqc", "data_display_sqc")),
                    step("controls", "data_instruments", List.of("i:data_button_sqc"), List.of("data_button_sqc", "data_lever_sqc", "data_slider_sqc")),
                    machine("control_desk", "data_desk"),
                    item("wall", "data_wall", "control_wall_sqc")),
            chapter("assemblers",
                    machine("component_assembler", "component_assembler"),
                    item("crafting", "storage_crafting", "crafting_terminal_sqc"),
                    machine("pattern_rack", "pattern_rack"),
                    machine("particle_assembler", "particle_assembler"),
                    machine("compute_assembler", "compute_assembler"),
                    machine("equipment_assembler", "equipment_assembler")),
            chapter("fuel",
                    machine("ore_mill", "rod_ore_mill"),
                    machine("enrichment_centrifuge", "rod_centrifuge"),
                    item("yellowcake", "hammer_mill", "yellowcake_sqc"),
                    item("enriched", "rod_centrifuge", "enriched_uranium_sqc"),
                    machine("leaching_plant", "rod_leaching"),
                    machine("hydrotreater", "hydrotreater"),
                    machine("uf6_converter", "rod_uf6"),
                    machine("pellet_factory", "rod_pellets"),
                    item("core", "rod_pellets", "uranium_core_sqc"),
                    item("rod_hull", "rod_build", "fuel_rod_block_sqc"),
                    item("rod_head", "rod_build", "fuel_rod_head_sqc"),
                    machine("isotope_centrifuge", "isotope_centrifuge")),
            chapter("safety",
                    item("geiger", "prot_geiger", "geiger_counter_sqc"),
                    item("dosimeter", "prot_dosimeter", "dosimeter_sqc"),
                    item("medicine", "prot_sickness", "anti_rad_medicine_sqc"),
                    item("suit", "prot_suit", "hazmat_1_helmet_sqc", "hazmat_1_chestplate_sqc", "hazmat_1_leggings_sqc", "hazmat_1_boots_sqc"),
                    item("mask", "prot_mask", "respirator_filter_sqc"),
                    item("shower", "prot_shower", "decon_shower_sqc"),
                    machine("decon_dock", "decon_dock")),
            chapter(Track.PWR, "reactor",
                    machine("control_rod_drive", "rod_drive"),
                    machine("steam_generator", "big_steam_generator"),
                    machine("main_coolant_pump", "cool_bigpumps"),
                    machine("pressurizer", "big_pressurizer"),
                    machine("emergency_cooling", "big_emergency"),
                    machine("relief_tank", "big_relief_tank"),
                    machine("high_pressure_injection", "big_hp_injection"),
                    PIPES,
                    machine("containment", "big_containment")),
            chapter(Track.PWR, "steam",
                    SEPARATOR,
                    machine("steam_dryer", "big_dryer"),
                    TURBINE,
                    SHAFT,
                    POWER_CABLE),
            chapter(Track.PWR, "loop",
                    machine("condenser", "plant_condenser"),
                    machine("cooling_tower_large", "big_tower"),
                    machine("water_treatment", "plant_treatment"),
                    machine("feedwater_pump", "plant_fwpump")),
            chapter(Track.PWR, "run",
                    step("rods", "rod_drive", List.of("i:fuel_rod_block_sqc", "i:fuel_rod_head_sqc", "m:rods"), List.of("fuel_rod_block_sqc", "fuel_rod_head_sqc")),
                    step("heat", "reactor_core", List.of("m:reactor_power"), List.of()),
                    step("first_power", "energy_chain", List.of("m:power:turbine"), List.of("turbine_kit_sqc"))),
            chapter(Track.RBMK, "rbmk_core",
                    machine("rbmk", "rbmk"),
                    item("rbmk_channels", "rbmk_inserts", "rbmk_graphite_sqc", "rbmk_fuel_channel_sqc"),
                    item("rbmk_rods", "rbmk_inserts", "rbmk_control_rod_sqc", "rbmk_scram_rod_sqc"),
                    item("rbmk_sensor", "rbmk_inserts", "rbmk_sensor_sqc"),
                    step("rbmk_filled", "rbmk_core_layout", List.of("m:rbmk_filled"), List.of("rbmk_graphite_sqc", "rbmk_fuel_channel_sqc", "rbmk_control_rod_sqc", "rbmk_scram_rod_sqc"))),
            chapter(Track.RBMK, "rbmk_desk",
                    machines("rbmk_main_desk", "rbmk_desks", "rbmk_main_desk", "rbmk_rod_desk"),
                    machines("rbmk_pump_desk", "rbmk_desks", "rbmk_pump_desk", "rbmk_aux_desk"),
                    machines("rbmk_screen_desk", "rbmk_displays", "rbmk_screen_desk", "rbmk_core_map_panel"),
                    machines("rbmk_panels", "rbmk_displays", "rbmk_alarm_panel", "rbmk_gauge_panel", "rbmk_recorder_panel"),
                    machines("rbmk_monitors", "rbmk_displays", "rbmk_monitor_1", "rbmk_monitor_2"),
                    item("rbmk_protocols", "rbmk_protocols", "rbmk_protocols_sqc")),
            chapter(Track.RBMK, "rbmk_steam",
                    machines("rbmk_intake", "plant_intake", "intake_pump"),
                    machines("rbmk_treatment", "plant_treatment", "water_treatment"),
                    PIPES,
                    SEPARATOR,
                    machine("vent_stack", "vent_stack"),
                    TURBINE,
                    SHAFT,
                    POWER_CABLE),
            chapter(Track.RBMK, "rbmk_run",
                    step("rbmk_fuel", "rbmk_core_layout", List.of("i:fuel_rod_block_sqc", "i:fuel_rod_head_sqc", "m:rbmk_fuel"), List.of("fuel_rod_block_sqc", "fuel_rod_head_sqc")),
                    step("rbmk_start", "rbmk_operation", List.of("m:rbmk_power"), List.of("rbmk_main_desk_kit_sqc")),
                    step("rbmk_first_power", "rbmk_steam", List.of("m:rbmk_power", "m:power:turbine"), List.of("turbine_kit_sqc"))),
            chapter("distribute",
                    machine("battery_small", "transport_battery"),
                    item("mast", "transport_grid", "power_mast_sqc", "overhead_wire_sqc"),
                    machine("substation", "transport_substation")),
            chapter(Track.PWR, "cycle",
                    machine("spent_fuel_rack", "rod_spent"),
                    machine("spent_fuel_rack_large", "rod_spent_large"),
                    REPROCESSING,
                    CASTOR,
                    REPOSITORY,
                    machine("fast_breeder", "fast_breeder")),
            chapter(Track.RBMK, "rbmk_cycle",
                    item("rbmk_crane", "crane", "crane_rail_sqc", "crane_end_sqc", "crane_power_port_sqc", "crane_panel_sqc"),
                    machine("rbmk_pool", "rbmk_pool"),
                    machine("rbmk_disassembly_plant", "rbmk_plants"),
                    machine("rbmk_assembly_plant", "rbmk_plants"),
                    REPROCESSING,
                    CASTOR,
                    REPOSITORY),
            chapter("fusion",
                    machine("air_separation", "chem_air_separation"),
                    machine("ammonia_plant", "chem_ammonia"),
                    machine("steam_reformer", "chem_steam_reformer"),
                    machine("chlor_alkali", "chem_chlor_alkali"),
                    machine("chlorinator", "chem_chlorinator"),
                    machine("deuterium_separator", "fusion_deuterium"),
                    item("pellet", "fusion_fuel", "lithium_pellet_sqc"),
                    machine("fusion_reactor", "fusion_reactor"),
                    step("fusion_power", "fusion_reactor", List.of("m:power:fusion_reactor"), List.of("fusion_reactor_kit_sqc"))));

    public static final int MAIN = 14;

    private static final List<Chapter> PWR = of(Track.PWR), RBMK = of(Track.RBMK);

    private static List<Chapter> of(Track t) {
        return CHAPTERS.stream().filter(c -> c.track() == null || c.track() == t).toList();
    }

    public static List<Chapter> chapters(Track t) {
        return t == Track.RBMK ? RBMK : PWR;
    }

    public static List<Step> all(Track t) {
        List<Step> out = new ArrayList<>();
        for (Chapter c : chapters(t)) out.addAll(c.steps());
        return out;
    }

    @javax.annotation.Nullable
    public static Chapter chapter(String id) {
        for (Chapter c : CHAPTERS) if (c.id().equals(id)) return c;
        return null;
    }

    public static boolean met(String need, Predicate<String> item, Predicate<String> milestone) {
        if (need.startsWith("i:")) return item.test(need.substring(2));
        return milestone.test(need.substring(2));
    }

    public static boolean done(Step s, Predicate<String> item, Predicate<String> milestone) {
        for (String n : s.need()) if (!met(n, item, milestone)) return false;
        return true;
    }

    public static int next(Chapter c, Predicate<String> item, Predicate<String> milestone) {
        for (int i = 0; i < c.steps().size(); i++) if (!done(c.steps().get(i), item, milestone)) return i;
        return -1;
    }

    public static int count(Chapter c, Predicate<String> item, Predicate<String> milestone) {
        int n = 0;
        for (Step s : c.steps()) if (done(s, item, milestone)) n++;
        return n;
    }
}
