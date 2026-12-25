package com.sqc.nuclearsq.client;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.camera.CameraBlockEntity;
import com.sqc.nuclearsq.compat.sable.SableCompat;
import com.sqc.nuclearsq.crane.CraneEndBlockEntity;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.GreenhouseCore;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.portal.PortalBlockEntity;
import com.sqc.nuclearsq.power.RtgBlock;
import com.sqc.nuclearsq.power.RtgBlockEntity;
import com.sqc.nuclearsq.power.SolarCollectorBlock;
import com.sqc.nuclearsq.power.SolarCollectorBlockEntity;
import com.sqc.nuclearsq.power.SolarMath;
import com.sqc.nuclearsq.power.SolarPanelBlockEntity;
import com.sqc.nuclearsq.registry.ModSounds;
import com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID, value = Dist.CLIENT)
public final class MachineSounds {
    private MachineSounds() {}

    private static final int CHUNK_RADIUS = 3;
    private static final int MAX_LOOPS = 48;
    private static final int TURBINE_HOLD = 120, TURBINE_FADE = 80;
    private static final int OCCLUDE_EVERY = 10, OCCLUDE_MAX = 4;
    private static final float WALL_DAMP = 0.8f, WALL_MIN = 0.2f;
    private static final float SERVER_VOLUME = 0.75f;
    private static final Map<BlockPos, Loop> PLAYING = new HashMap<>();
    private static final Map<BlockPos, Integer> CRANE_AXIS = new HashMap<>();
    private static int ticks;

    public static final Map<BigMachine, String> BIG = new EnumMap<>(BigMachine.class);

    static {
        big("ore_mill", BigMachine.ORE_MILL, BigMachine.ORE_SYNTHESIZER);
        big("hammer_mill", BigMachine.HAMMER_MILL);
        big("composter", BigMachine.COMPOSTER, BigMachine.CONCRETE_MIXER, BigMachine.ORE_WASHER);
        big("coal_generator", BigMachine.COAL_GENERATOR);
        big("fusion_reactor", BigMachine.FUSION_REACTOR);
        big("derrick", BigMachine.OIL_DERRICK);
        big("wind_small", BigMachine.WIND_TURBINE_SMALL);
        big("wind_medium", BigMachine.WIND_TURBINE_MEDIUM);
        big("wind_large", BigMachine.WIND_TURBINE_LARGE);
        big("cooling_tower", BigMachine.COOLING_TOWER_LARGE);
        big("cooling_tower_xl", BigMachine.COOLING_TOWER_XL, BigMachine.VENT_STACK);
        big("gas_generator", BigMachine.GAS_GENERATOR, BigMachine.EMERGENCY_DIESEL);
        big("centrifuge", BigMachine.ENRICHMENT_CENTRIFUGE);
        big("steam_generator", BigMachine.STEAM_GENERATOR);
        big("shaft_generator", BigMachine.SHAFT_GENERATOR);
        big("fuel_cell", BigMachine.FUEL_CELL);
        big("battery", BigMachine.BATTERY_SMALL, BigMachine.BATTERY_MEDIUM, BigMachine.BATTERY_LARGE);
        big("buffer_storage", BigMachine.STORAGE_TANK_SMALL, BigMachine.STORAGE_TANK_LARGE, BigMachine.STORAGE_TANK_HUGE);
        big("solar_field", BigMachine.SOLAR_FIELD);
        big("rolling_mill", BigMachine.PLATE_MILL);
        big("cnc_mill", BigMachine.CNC_MILL, BigMachine.SAWMILL);
        big("blast_furnace", BigMachine.BLAST_FURNACE);
        big("foundry", BigMachine.FOUNDRY);
        big("kiln", BigMachine.KILN);
        big("waste_shredder", BigMachine.SLAG_CRUSHER);
        big("soldering", BigMachine.SOLDER_MACHINE);
        big("big_assembler", BigMachine.HEAVY_ASSEMBLER);
        big("reactor_assembler", BigMachine.REACTOR_ASSEMBLER);
        big("small_parts_assembler", BigMachine.SMALL_PARTS_ASSEMBLER);
        big("micro_assembler", BigMachine.MICRO_ASSEMBLER);
        big("equipment_assembler", BigMachine.EQUIPMENT_ASSEMBLER);
        big("component_assembler", BigMachine.COMPONENT_ASSEMBLER);
        big("compute_assembler", BigMachine.COMPUTE_ASSEMBLER);
        big("particle_assembler", BigMachine.PARTICLE_ASSEMBLER);
        big("electrolysis", BigMachine.ELECTROLYZER, BigMachine.CHLOR_ALKALI);
        big("acid_plant", BigMachine.ACID_PLANT);
        big("boric_acid", BigMachine.BORIC_ACID_PLANT);
        big("ion_exchanger", BigMachine.ION_EXCHANGER);
        big("heavy_water", BigMachine.HEAVY_WATER_PLANT);
        big("polymer", BigMachine.POLYMER_PLANT);
        big("vitrification", BigMachine.VITRIFICATION_PLANT);
        big("chem_lab", BigMachine.CHEMICAL_LAB, BigMachine.AMMONIA_PLANT, BigMachine.STEAM_REFORMER, BigMachine.CHLORINATOR, BigMachine.HYDROTREATER);
        big("leaching", BigMachine.LEACHING_PLANT);
        big("uf6", BigMachine.UF6_CONVERTER);
        big("fuel_factory", BigMachine.PELLET_FACTORY);
        big("reprocessing", BigMachine.REPROCESSING_PLANT);
        big("weapons_material", BigMachine.WEAPONS_PROCESSING);
        big("deuterium", BigMachine.DEUTERIUM_SEPARATOR);
        big("high_column", BigMachine.DISTILLATION_COLUMN);
        big("cracker", BigMachine.CRACKER);
        big("reactor_core", BigMachine.CONTROL_ROD_DRIVE);
        big("fast_breeder", BigMachine.FAST_BREEDER);
        big("feedwater_pump", BigMachine.FEEDWATER_PUMP);
        big("extraction_pump", BigMachine.INTAKE_PUMP, BigMachine.GROUNDWATER_PUMP);
        big("emergency_cooling", BigMachine.EMERGENCY_COOLING);
        big("hp_injection", BigMachine.HIGH_PRESSURE_INJECTION);
        big("decay_rack", BigMachine.SPENT_FUEL_RACK);
        big("repository", BigMachine.WASTE_REPOSITORY);
        big("steam_separator", BigMachine.STEAM_SEPARATOR);
        big("steam_dryer", BigMachine.STEAM_DRYER);
        big("steam_cleaner", BigMachine.STEAM_PURIFIER);
        big("reheater", BigMachine.REHEATER);
        big("feedwater_heater", BigMachine.FEEDWATER_HEATER);
        big("condenser", BigMachine.CONDENSER);
        big("water_treatment", BigMachine.WATER_TREATMENT);
        big("substation", BigMachine.SUBSTATION);
        big("server_rack", BigMachine.SERVER_RACK_SMALL, BigMachine.SERVER_RACK, BigMachine.SERVER_RACK_LARGE);
        big("compute_cluster", BigMachine.COMPUTE_CLUSTER);
        big("quantum_computer", BigMachine.QUANTUM_COMPUTER);
        big("control_desk", BigMachine.CONTROL_DESK);
        big("pattern_rack", BigMachine.PATTERN_RACK);
        big("decon_dock", BigMachine.DECON_DOCK);
        big("relief_tank", BigMachine.RELIEF_TANK);
        big("quarry", BigMachine.QUARRY);
        big("isotope_centrifuge", BigMachine.ISOTOPE_CENTRIFUGE);
        big("large_electrolyzer", BigMachine.LARGE_ELECTROLYZER);
        big("chiller", BigMachine.CHILLER, BigMachine.AIR_SEPARATION);
        big("fuel_assembly", BigMachine.FUEL_ASSEMBLY_PLANT);
        big("fuel_disassembly", BigMachine.FUEL_DISASSEMBLY_PLANT);
        big("rbmk_assembly", BigMachine.RBMK_ASSEMBLY_PLANT);
        big("rbmk_disassembly", BigMachine.RBMK_DISASSEMBLY_PLANT);
        big("rbmk", BigMachine.RBMK, BigMachine.RBMK_MEDIUM, BigMachine.RBMK_LARGE);
        big("rbmk_console", BigMachine.RBMK_CORE_MAP_PANEL, BigMachine.RBMK_ROD_DESK, BigMachine.RBMK_MAIN_DESK, BigMachine.RBMK_GAUGE_PANEL,
                BigMachine.RBMK_RECORDER_PANEL, BigMachine.RBMK_ALARM_PANEL, BigMachine.RBMK_PUMP_DESK, BigMachine.RBMK_AUX_DESK, BigMachine.RBMK_SCREEN_DESK,
                BigMachine.RBMK_MONITOR_1, BigMachine.RBMK_MONITOR_2);
        big("rbmk_pool", BigMachine.RBMK_POOL, BigMachine.RBMK_POOL_MEDIUM, BigMachine.RBMK_POOL_LARGE);
        big("battery_huge", BigMachine.BATTERY_HUGE);
        big("decay_rack_large", BigMachine.SPENT_FUEL_RACK_LARGE);
    }

    private static void big(String sound, BigMachine... machines) {
        for (BigMachine m : machines) BIG.put(m, sound);
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            PLAYING.clear();
            CRANE_AXIS.clear();
            return;
        }
        PLAYING.values().removeIf(l -> l.isStopped() || ticks - l.started > 20 && !mc.getSoundManager().isActive(l));
        if (ticks++ % 10 != 0) return;
        ChunkPos c = mc.player.chunkPosition();
        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                LevelChunk ch = mc.level.getChunkSource().getChunk(c.x + dx, c.z + dz, false);
                if (ch == null) continue;
                for (BlockEntity be : ch.getBlockEntities().values()) consider(mc, be);
            }
        }
    }

    private static void consider(Minecraft mc, BlockEntity be) {
        if (be instanceof CraneEndBlockEntity crane) craneEdges(mc, crane);
        if (be instanceof PortalBlockEntity) {
            start(mc, be, ModSounds.get("portal_hum"), MachineSounds::portalOpen, false, 0, be.getBlockPos().above(1));
            start(mc, be, ModSounds.get("portal_rollers"), MachineSounds::portalDialing, false, 0, be.getBlockPos().above(2));
            return;
        }
        SoundEvent ev;
        ToDoubleFunction<BlockEntity> level;
        boolean glide = false;
        int hold = 0;
        if (be instanceof TurbineControllerBlockEntity) {
            ev = ModSounds.TURBINE.get();
            level = MachineSounds::turbine;
            glide = true;
            hold = TURBINE_HOLD;
        } else if (be instanceof BigMachineBlockEntity m && m.machine().isPump()) {
            ev = ModSounds.PUMP.get();
            level = MachineSounds::running;
            glide = true;
        } else if (be instanceof BigMachineBlockEntity m && m.machine() == BigMachine.CONTROL_ROD_DRIVE) {
            ev = ModSounds.get("reactor_core");
            level = b -> ((BigMachineBlockEntity) b).isFormed() && ((BigMachineBlockEntity) b).fission() ? 1 : 0;
        } else if (be instanceof BigMachineBlockEntity m && m.machine().isGreenhouse()) {
            ev = ModSounds.get("greenhouse_rain");
            level = b -> running(b) > 0 && GreenhouseCore.shower(b.getLevel()) ? 1 : 0;
        } else if (be instanceof BigMachineBlockEntity m && BIG.containsKey(m.machine())) {
            ev = ModSounds.get(BIG.get(m.machine()));
            level = MachineSounds::running;
        } else if (be instanceof CraneEndBlockEntity) {
            ev = ModSounds.get("crane_motor");
            level = b -> ((CraneEndBlockEntity) b).velAxis() >= 0 ? 1 : 0;
        } else if (be instanceof RtgBlockEntity) {
            ev = ModSounds.get("rtg");
            level = b -> b.getBlockState().hasProperty(RtgBlock.LOADED) && b.getBlockState().getValue(RtgBlock.LOADED) ? 1 : 0;
        } else if (be instanceof SolarCollectorBlockEntity) {
            ev = ModSounds.get("solar_collector");
            level = MachineSounds::solarCollector;
        } else if (be instanceof SolarPanelBlockEntity) {
            BlockPos p = be.getBlockPos();
            start(mc, be, ModSounds.get("solar_module"), MachineSounds::solarPanel, false, 0, new BlockPos(p.getX() & ~7, -4096 + (p.getY() >> 3), p.getZ() & ~7));
            return;
        } else if (be instanceof CameraBlockEntity) {
            ev = ModSounds.get("camera_pan");
            level = b -> ((CameraBlockEntity) b).sweep() ? 1 : 0;
        } else {
            return;
        }
        start(mc, be, ev, level, glide, hold, be.getBlockPos().immutable());
    }

    private static void start(Minecraft mc, BlockEntity be, SoundEvent ev, ToDoubleFunction<BlockEntity> level, boolean glide, int hold, BlockPos key) {
        if (PLAYING.containsKey(key) || PLAYING.size() >= MAX_LOOPS || level.applyAsDouble(be) <= 0) return;
        if (hold > 0) one(mc, be.getBlockPos(), ModSounds.get("turbine_start"));
        float vol = be instanceof BigMachineBlockEntity m && (m.machine() == BigMachine.SERVER_RACK_SMALL || m.machine() == BigMachine.SERVER_RACK
                || m.machine() == BigMachine.SERVER_RACK_LARGE) ? SERVER_VOLUME : 1f;
        Loop loop = new Loop(ev, be, level, vol, 1f, glide, hold);
        loop.started = ticks;
        PLAYING.put(key, loop);
        mc.getSoundManager().play(loop);
    }

    private static void craneEdges(Minecraft mc, CraneEndBlockEntity crane) {
        BlockPos p = crane.getBlockPos().immutable();
        int now = crane.velAxis();
        Integer was = CRANE_AXIS.put(p, now);
        if (was == null || (was >= 0) == (now >= 0)) return;
        one(mc, p, ModSounds.get(now >= 0 ? "crane_start" : "crane_stop"));
    }

    private static void one(Minecraft mc, BlockPos p, SoundEvent ev) {
        mc.getSoundManager().play(new SimpleSoundInstance(ev, SoundSource.BLOCKS, 1f, 1f, SoundInstance.createUnseededRandom(),
                p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5));
    }

    private static double running(BlockEntity b) {
        BigMachineBlockEntity m = (BigMachineBlockEntity) b;
        return m.isFormed() && m.isRunning() ? 1 : 0;
    }

    private static double portalOpen(BlockEntity b) {
        int s = ((PortalBlockEntity) b).state();
        return s == PortalBlockEntity.OPEN || s == PortalBlockEntity.INCOMING ? 1 : 0;
    }

    private static double portalDialing(BlockEntity b) {
        int s = ((PortalBlockEntity) b).state();
        return s == PortalBlockEntity.DIALING || s == PortalBlockEntity.RINGING ? 1 : 0;
    }

    private static double solarCollector(BlockEntity b) {
        if (b.getLevel() == null || !b.getBlockState().hasProperty(SolarCollectorBlock.PART) || b.getBlockState().getValue(SolarCollectorBlock.PART) != 0) return 0;
        return SolarMath.factor(b.getLevel(), b.getBlockPos().above()) > 0 ? 1 : 0;
    }

    private static double solarPanel(BlockEntity b) {
        return b.getLevel() != null && SolarMath.factor(b.getLevel(), b.getBlockPos().above()) > 0 ? 1 : 0;
    }

    private static double turbine(BlockEntity b) {
        TurbineControllerBlockEntity t = (TurbineControllerBlockEntity) b;
        return t.isFormed() ? t.spin() / (double) TurbineControllerBlockEntity.SPIN_STEPS : 0;
    }

    private static AABB box(BlockEntity be) {
        if (be instanceof BigMachineBlockEntity m && m.formedRot() >= 0) {
            BigMachine t = m.machine();
            int r = m.formedRot();
            return AABB.encapsulatingFullBlocks(t.structure.world(m.getBlockPos(), r, 0, 0, 0), t.structure.world(m.getBlockPos(), r, t.w - 1, t.h - 1, t.d - 1));
        }
        if (be instanceof TurbineControllerBlockEntity t && t.formedRot() >= 0) {
            MultiblockStructure s = MultiblockStructure.TURBINE;
            int r = t.formedRot();
            return AABB.encapsulatingFullBlocks(s.world(t.getBlockPos(), r, 0, 0, 0), s.world(t.getBlockPos(), r, s.width() - 1, s.height() - 1, s.depth() - 1));
        }
        return new AABB(be.getBlockPos());
    }

    private static double clamp(double v, double min, double max) {
        return min > max ? (min + max) / 2 : Math.max(min, Math.min(max, v));
    }

    public static int walls(Level lv, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        int steps = (int) Math.ceil(d.length() * 2);
        if (steps <= 0) return 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        long last = Long.MIN_VALUE;
        int n = 0;
        for (int i = 1; i < steps; i++) {
            double t = i / (double) steps;
            p.set(from.x + d.x * t, from.y + d.y * t, from.z + d.z * t);
            long key = p.asLong();
            if (key == last) continue;
            last = key;
            BlockState st = lv.getBlockState(p);
            if (!st.isSolidRender(lv, p) || NuclearSQ.MODID.equals(BuiltInRegistries.BLOCK.getKey(st.getBlock()).getNamespace())) continue;
            if (++n >= OCCLUDE_MAX) break;
        }
        return n;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private final BlockEntity be;
        private final ToDoubleFunction<BlockEntity> level;
        private final float maxVolume, basePitch;
        private final boolean glide;
        private final int hold;
        private float shown, damp = 1f, dampWant = 1f;
        private AABB area;
        private int started, age;

        Loop(SoundEvent ev, BlockEntity be, ToDoubleFunction<BlockEntity> level, float maxVolume, float basePitch, boolean glide, int hold) {
            super(ev, SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.be = be;
            this.level = level;
            this.maxVolume = maxVolume;
            this.basePitch = basePitch;
            this.glide = glide;
            this.hold = hold;
            this.looping = true;
            this.delay = 0;
            BlockPos p = be.getBlockPos();
            this.x = p.getX() + 0.5;
            this.y = p.getY() + 0.5;
            this.z = p.getZ() + 0.5;
            this.volume = 0.01f;
            this.pitch = basePitch;
            this.area = box(be);
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() {
            Level lv = be.getLevel();
            boolean gone = be.isRemoved() || lv == null || lv != Minecraft.getInstance().level;
            float want = gone ? 0f : (float) Math.max(0, Math.min(1, level.applyAsDouble(be)));
            shown += (want - shown) * 0.08f;
            age++;
            Vec3 ear = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            if (!gone) ear = SableCompat.toShip(lv, be.getBlockPos(), ear);
            if (!gone && age % OCCLUDE_EVERY == 0) area = box(be);
            x = clamp(ear.x, area.minX + 0.5, area.maxX - 0.5);
            y = clamp(ear.y, area.minY + 0.5, area.maxY - 0.5);
            z = clamp(ear.z, area.minZ + 0.5, area.maxZ - 0.5);
            if (!gone && age % OCCLUDE_EVERY == 1) {
                dampWant = Math.max(WALL_MIN, 1f / (1f + WALL_DAMP * walls(lv, ear, new Vec3(x, y, z))));
            }
            damp += (dampWant - damp) * 0.15f;
            float fade = hold > 0 ? Math.max(0f, Math.min(1f, (age - hold) / (float) TURBINE_FADE)) : 1f;
            double range = sound != null ? sound.getAttenuationDistance() : 16;
            float near = (float) Math.max(0, 1 - ear.distanceTo(new Vec3(x, y, z)) / range);
            volume = Math.max(0.001f, shown * maxVolume * fade * damp * near * near);
            pitch = glide ? basePitch * (0.5f + 0.5f * shown) : basePitch;
            if ((gone || want <= 0) && (shown < 0.02f || be instanceof BigMachineBlockEntity m && m.machine().isWind())) stop();
        }
    }
}
