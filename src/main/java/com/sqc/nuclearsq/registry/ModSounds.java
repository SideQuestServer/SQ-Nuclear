package com.sqc.nuclearsq.registry;

import java.util.LinkedHashMap;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    private ModSounds() {}

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, NuclearSQ.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> TURBINE = sound("turbine");
    public static final DeferredHolder<SoundEvent, SoundEvent> PUMP = sound("pump");
    public static final DeferredHolder<SoundEvent, SoundEvent> SURVEY_DRONE = sound("survey_drone");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER = sound("geiger");
    public static final DeferredHolder<SoundEvent, SoundEvent> REACTOR_ALARM = sound("reactor_alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_SQUEAK = sound("ball_squeak");
    public static final DeferredHolder<SoundEvent, SoundEvent> BALL_BOUNCE = sound("ball_bounce");

    public static final String[] MACHINE_IDS = {
            "ore_mill", "hammer_mill", "composter", "coal_generator", "fusion_reactor", "derrick", "cooling_tower", "gas_generator",
            "centrifuge", "steam_generator", "turbine_start", "fusion_ignition", "wind_small", "wind_medium", "wind_large",
            "shaft_generator", "fuel_cell", "rtg", "battery", "buffer_storage", "solar_field", "solar_module", "solar_collector",
            "rolling_mill", "cnc_mill", "blast_furnace", "foundry", "kiln", "waste_shredder", "soldering", "soldering_done",
            "big_assembler", "reactor_assembler", "small_parts_assembler", "micro_assembler", "equipment_assembler",
            "component_assembler", "compute_assembler", "particle_assembler", "assembler_done", "electrolysis", "acid_plant",
            "boric_acid", "ion_exchanger", "heavy_water", "polymer", "vitrification", "chem_lab", "leaching", "uf6",
            "fuel_factory", "reprocessing", "weapons_material", "deuterium", "high_column", "cracker", "reactor_core",
            "fast_breeder", "cooling_tower_xl", "feedwater_pump", "extraction_pump", "emergency_cooling", "hp_injection",
            "pressurizer_blowoff", "relief_tank", "recombiner", "xenon_filter", "decay_rack", "repository", "steam_separator",
            "steam_dryer", "steam_cleaner", "reheater", "feedwater_heater", "condenser", "water_treatment", "substation",
            "server_rack", "compute_cluster", "quantum_computer", "control_desk", "pattern_rack", "containment_door",
            "crane_motor", "crane_start", "crane_stop", "portal_hum", "portal_rollers", "portal_open", "portal_close",
            "grabber_arm", "rod_grabber", "camera_pan", "exo_dock", "decon_dock", "greenhouse_rain", "quarry",
            "isotope_centrifuge", "large_electrolyzer", "chiller", "fuel_assembly", "fuel_disassembly", "rbmk_assembly",
            "rbmk_disassembly", "rbmk", "rbmk_console", "rbmk_pool", "battery_huge", "decay_rack_large",
            "rbmk_siren", "rbmk_bell", "contamination_alarm", "dosimeter_alarm", "meltdown_alarm"
    };
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> MACHINE = new LinkedHashMap<>();

    static {
        for (String id : MACHINE_IDS) MACHINE.put(id, sound(id));
    }

    public static SoundEvent get(String id) {
        return MACHINE.get(id).get();
    }

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String id) {
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, id)));
    }

    public static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
