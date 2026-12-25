package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.machine.CoolantTypes;
import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.machine.FlowUpgradeItem;
import com.sqc.nuclearsq.machine.MachineEnergy;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.reactor.FuelRodBlockEntity;
import com.sqc.nuclearsq.reactor.PartStages;
import com.sqc.nuclearsq.reactor.ReactorProps;
import com.sqc.nuclearsq.registry.BigMachineRegistry;
import com.sqc.nuclearsq.registry.ModFluids;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class BigMachineBlockEntity extends BlockEntity implements GeoBlockEntity, com.sqc.nuclearsq.machine.MonitorTerminal, FlowUpgradeItem.Target,
        com.sqc.nuclearsq.turbine.ShaftConsumer, com.sqc.nuclearsq.reactor.Cherenkov.Holder, com.sqc.nuclearsq.machine.MachineAccess.Holder {
    public static final int ROD_MAX = 15, ROD_STEP_TICKS = 10;
    public static final int CHANNELS = 16, LINK_RANGE = 64;
    private static final java.util.Set<BigMachineBlockEntity> MACHINES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<BigMachineBlockEntity> DRIVES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<BigMachineBlockEntity> BAYS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<BigMachineBlockEntity> CLIENT_DRIVES = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<BigMachineBlockEntity> RACKS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<BigMachineBlockEntity> CLIENT_RACKS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<BigMachineBlockEntity> HULLS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<BigMachineBlockEntity> CLIENT_HULLS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final java.util.Set<BigMachineBlockEntity> NO_MOBS = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final int HULL_RESERVE_TICKS = 200;
    public static final int CONTAINMENT_DRIVE_Y = BigMachine.CONTAINMENT.h - 1 - BigMachine.CONTROL_ROD_DRIVE.h;
    public static final double REACTOR_RANGE = 9;
    private static final int[][] ROD_SHAFTS = {{1, 1}, {2, 1}, {3, 1}, {1, 2}, {2, 2}, {3, 2}, {1, 3}, {2, 3}, {3, 3}};
    private static final int RUN_HOLD = 20;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation RUNNING = RawAnimation.begin().thenLoop("running");
    private static final RawAnimation BLOCKED = RawAnimation.begin().thenLoop("blocked");
    private static final RawAnimation DOOR_OPENING = RawAnimation.begin().thenPlay("door_open").thenLoop("door_opened");
    private static final RawAnimation DOOR_CLOSING = RawAnimation.begin().thenPlay("door_close").thenLoop("door_closed");
    private static final RawAnimation DOOR_OPENED = RawAnimation.begin().thenLoop("door_opened");
    private static final RawAnimation DOOR_CLOSED = RawAnimation.begin().thenLoop("door_closed");
    private static final RawAnimation BACK_OPENING = RawAnimation.begin().thenPlay("back_open").thenLoop("back_opened");
    private static final RawAnimation BACK_CLOSING = RawAnimation.begin().thenPlay("back_close").thenLoop("back_closed");
    private static final RawAnimation BACK_OPENED = RawAnimation.begin().thenLoop("back_opened");
    private static final RawAnimation BACK_CLOSED = RawAnimation.begin().thenLoop("back_closed");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    private final BigMachine machine;
    private final Map<String, FluidTank> tanks = new LinkedHashMap<>();
    private final Map<String, IFluidHandler> portFluids = new HashMap<>();
    @Nullable
    private final MachineEnergy energy;
    @Nullable
    private final ItemStackHandler items;
    @Nullable private final BreederCore breeder;
    @Nullable
    private final BigBattery battery;
    private int batteryFlow, charge, sentCharge;

    private boolean formed, running, blocked, fission;
    private boolean legacyBuffer;
    private boolean legacyPump;
    private boolean legacyWind;
    private boolean legacyPorts;
    private boolean legacyRods;
    private boolean legacyRodPlants;
    private boolean legacyPortMoves;
    private boolean shellClean;
    private boolean marksChecked;
    private boolean legacyAssembler;
    private boolean legacyFoundry;
    private ItemStack shown = ItemStack.EMPTY;
    private boolean reassert;
    private boolean doorOpen, doorPowered;
    @Nullable private Boolean doorShown;
    private int formedRot = -1, hiddenRot = -1, matched, total, ticks, idle = RUN_HOLD;
    public AABB renderBoxCache;
    public int renderBoxRot = -2;
    public long occTick = Long.MIN_VALUE;
    public boolean occVal;
    private int lastMb, signalIn, signalOut, rod;
    private boolean powered;
    private boolean rodFault;
    private boolean vesselDry;
    private int vesselDryTicks, vesselMb, vesselWant;
    private float vesselAcc, vesselTemp = 25f;
    private final float[] vesselBurn = new float[ROD_SHAFTS.length];
    private int target, channel;
    private boolean terminalMode;
    private boolean enabled = true, manual;
    public static final String[] STATES = {"running", "idle", "no_power", "standby", "no_reactor", "off", "no_shaft", "no_sun", "residue_full", "no_primary", "venting", "low_pressure", "tube_leak", "no_sodium", "no_driver", "sodium_leak", "no_fuel", "no_coolant", "ash_full", "wall_worn", "disrupted", "heating", "plasma", "no_wind", "no_area", "output_full", "done", "frame_blocked", "no_water", "no_material", "unconnected", "no_hulls", "no_docker", "rod_pickup", "rod_misplaced", "rod_hot", "rod_ready", "no_rod", "rod_moving", "no_part", "rbmk_pickup", "rbmk_no_insert", "rbmk_hot", "rbmk_cooling", "rbmk_cooled", "rbmk_misplaced", "no_battery", "starting", "no_animals", "no_feed"};
    public static final int FUSION_DATA = 16, FUSION_MAX_MK = FusionCore.MAX_MK;
    public static final int[] FUSION_PORTS = {5, 6, 7, 8, 9};
    public static int termRows(BigMachine m) {
        return m == BigMachine.FUSION_REACTOR ? FUSION_PORTS.length : Math.min(m.ports.size(), MAX_TERM_PORTS);
    }

    public static final int TERM_PORTS = 24, PORT_VALUES = 7, MAX_TERM_PORTS = 20;
    public static final int FUSION_EXTRA = TERM_PORTS + PORT_VALUES * FUSION_PORTS.length;
    private final RodShaft[] shafts;
    private final boolean[] released = new boolean[BigCrafter.MAX_SHAFTS];
    private int cherenkov = com.sqc.nuclearsq.reactor.Cherenkov.DEFAULT;
    @Nullable
    private final BigCrafter crafter;
    @Nullable
    private final com.sqc.nuclearsq.data.ControlDesk desk;
    @Nullable private final RbmkCore rbmk;
    @Nullable private BlockPos rbmkLink;
    private byte[] rbmkView = new byte[0];
    private int rbmkDeskSeen = -1;
    private long rbmkWatched = -100;
    private long[] rbmkSink = new long[0];
    private long rbmkJump = -1;
    private byte[] rbmkFuel = new byte[0];
    @Nullable
    private final com.sqc.nuclearsq.storage.ServerRack rack;
    private final com.sqc.nuclearsq.storage.ClusterMachine cluster;
    @Nullable
    private final com.sqc.nuclearsq.exo.ExoChamber exo;
    @Nullable private final com.sqc.nuclearsq.charging.ChargingBays bays;
    @Nullable private java.util.UUID owner;
    private final com.sqc.nuclearsq.machine.MachineAccess access = new com.sqc.nuclearsq.machine.MachineAccess();
    private int tierSync;
    @Nullable
    private final com.sqc.nuclearsq.storage.ComponentAssembler assembler;
    @Nullable
    private final Substation substation;
    @Nullable
    private final DeconDock dock;
    @Nullable private final QuarryCore quarry;
    @Nullable private final GreenhouseCore greenhouse;
    @Nullable private final AnimalPenCore pen;
    @Nullable private final RodPlant plant;
    @Nullable private final RbmkPlant rbmkPlant;
    private byte[] poolView = new byte[0];
    @Nullable private final RbmkDesk rbmkDesk;
    @Nullable private RbmkDesk.View rbmkDeskView;
    private float hatch, prevHatch;
    @Nullable private Boolean backShown;
    private boolean noReactor;
    private int shaftIn;
    private int solarRate;
    private int windRate, windHeightPct, windSurroundPct, windGustPct;
    private float windOpen = 1f;
    private int lastOut;
    private float preheatAcc;
    private long disposed;
    @Nullable
    private final DriveCore core;
    private int vesselMissing;
    @Nullable
    private final FusionCore fusion;
    private int sepAcc;
    private int elecAcc, o2Acc;
    private int airAcc, synthAcc, ostwaldAcc, hclAcc, pvcAcc;
    private int residueAcc, wasteAcc;
    private int evaporated;

    public BigMachineBlockEntity(BlockPos pos, BlockState state) {
        super(BigMachineRegistry.CONTROLLER_BE.get(), pos, state);
        machine = ((BigMachineControllerBlock) state.getBlock()).machine();
        int[][] cells = machine == BigMachine.CONTROL_ROD_DRIVE ? ROD_SHAFTS : machine.isSpentFuelRack() ? rackCells(machine.rackSide())
                : machine.isRodPlant() ? new int[][] {{machine.w / 2, machine.d / 2}} : new int[0][];
        shafts = java.util.Arrays.stream(cells).map(c -> new RodShaft(c[0], c[1])).toArray(RodShaft[]::new);
        int slots = 0;
        for (BigMachine.Port p : machine.ports) {
            if (p.kind() == BigPortKind.ITEM) slots = Math.max(slots, p.slots());
            if (!p.kind().isFluid() || p.tank() <= 0) continue;
            FluidTank t = new FluidTank(p.tank(), accepts(machine, p)) {
                @Override
                protected void onContentsChanged() { setChanged(); }
            };
            tanks.put(p.name(), t);
            portFluids.put(p.name(), p.in() && p.out() ? t : p.in() ? fillOnly(t, p.name()) : drainOnly(t, p.name()));
        }
        if (machine.isStorageTank()) portFluids.put("fluid_out", drainOnly(tanks.get("fluid_in"), "fluid_out"));
        BigMachine.Energy e = machine.energy;
        energy = e == null ? null : new MachineEnergy(e.capacity(), machine == BigMachine.CONTAINMENT ? Integer.MAX_VALUE : e.maxReceive(), e.maxExtract());
        battery = BigBattery.handles(machine) && energy != null ? new BigBattery(machine, energy, this::setChanged) : null;
        items = slots <= 0 ? null : new ItemStackHandler(slots) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                if (machine == BigMachine.STEAM_PURIFIER) return false;
                if (machine == BigMachine.FAST_BREEDER) return BreederCore.accepts(slot, stack);
                if (machine == BigMachine.FUSION_REACTOR) return FusionCore.valid(slot, stack);
                if (machine == BigMachine.COAL_GENERATOR && slot > 3) return BigCrafter.isFuel(stack);
                if (machine == BigMachine.COAL_GENERATOR && slot > 0) return stack.is(com.sqc.nuclearsq.registry.PowerRegistry.COAL_CARDS.get(slot - 1).get());
                if (machine == BigMachine.PARTICLE_ASSEMBLER && slot == com.sqc.nuclearsq.particle.ParticleClasses.CARD) {
                    return com.sqc.nuclearsq.particle.ParticleClassCardItem.tierOf(stack) > 0;
                }
                if (machine == BigMachine.PARTICLE_ASSEMBLER && slot >= com.sqc.nuclearsq.particle.ParticleClasses.OUTPUTS) {
                    var kind = com.sqc.nuclearsq.particle.ParticleUpgradeItem.kindOf(stack);
                    return kind != null && kind.slot() == slot;
                }
                return machine != BigMachine.WASTE_REPOSITORY || com.sqc.nuclearsq.spent.SpentFuel.isWaste(stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                if (machine == BigMachine.PARTICLE_ASSEMBLER && slot == com.sqc.nuclearsq.particle.ParticleClasses.CARD) return 1;
                if (machine == BigMachine.PARTICLE_ASSEMBLER && slot >= com.sqc.nuclearsq.particle.ParticleClasses.OUTPUTS) {
                    return com.sqc.nuclearsq.particle.ParticleClasses.get().max(
                            com.sqc.nuclearsq.particle.ParticleClasses.Upgrade.values()[slot - com.sqc.nuclearsq.particle.ParticleClasses.OUTPUTS]);
                }
                return super.getSlotLimit(slot);
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                if (crafter != null) crafter.dirty = true;
            }
        };
        breeder = machine == BigMachine.FAST_BREEDER && items != null ? new BreederCore(machine) : null;
        crafter = BigCrafter.handles(machine) && (machine.isSpentFuelRack() || items != null && energy != null)
                ? new BigCrafter(machine, items, energy, tanks) : null;
        if (crafter != null && machine.isSpentFuelRack()) crafter.setRack(rackView());
        if (crafter != null && machine == BigMachine.CLEAN_ROOM) crafter.setRoom(() -> CleanRoomCheck.state(level, worldPosition, structure(), formedRot()));
        desk = machine == BigMachine.CONTROL_DESK ? new com.sqc.nuclearsq.data.ControlDesk() : null;
        rbmk = machine.isRbmk() ? new RbmkCore(RbmkCore.layout(machine)) : null;
        rack = com.sqc.nuclearsq.storage.ServerRack.handles(machine) && energy != null
                ? new com.sqc.nuclearsq.storage.ServerRack(machine, energy, this::setChanged) : null;
        cluster = com.sqc.nuclearsq.storage.ClusterMachine.handles(machine) && energy != null ? new com.sqc.nuclearsq.storage.ClusterMachine(energy) : null;
        exo = com.sqc.nuclearsq.exo.ExoChamber.handles(machine) && energy != null ? new com.sqc.nuclearsq.exo.ExoChamber(energy, this::setChanged) : null;
        bays = com.sqc.nuclearsq.charging.ChargingBays.handles(machine) && energy != null ? new com.sqc.nuclearsq.charging.ChargingBays(energy, this::setChanged) : null;
        assembler = com.sqc.nuclearsq.storage.ComponentAssembler.handles(machine) && energy != null && items != null
                ? new com.sqc.nuclearsq.storage.ComponentAssembler(machine, energy, items, this::setChanged) : null;
        core = machine == BigMachine.CONTROL_ROD_DRIVE ? new DriveCore() : null;
        substation = Substation.handles(machine) ? new Substation(this) : null;
        quarry = QuarryCore.handles(machine) && energy != null && items != null ? new QuarryCore(this, energy, items) : null;
        greenhouse = GreenhouseCore.handles(machine) && energy != null ? new GreenhouseCore(this, energy) : null;
        pen = machine == BigMachine.ANIMAL_PEN && energy != null ? new AnimalPenCore(this, energy) : null;
        plant = RodPlant.handles(machine) ? new RodPlant(machine, this::setChanged) : null;
        rbmkPlant = RbmkPlant.handles(machine) ? new RbmkPlant(machine, this::setChanged) : null;
        rbmkDesk = machine.isRbmk() ? new RbmkDesk(RbmkCore.layout(machine).N) : null;
        dock = DeconDock.handles(machine) && energy != null ? new DeconDock(this, energy, tanks.get("lye_in"), tanks.get("diesel_in"), tanks.get("wastewater_out")) : null;
        fusion = FusionCore.handles(machine) && energy != null ? new FusionCore(machine, this::setChanged) : null;
    }

    public static Predicate<FluidStack> accepts(BigMachine machine, BigMachine.Port p) {
        return switch (p.kind()) {
            case WET_STEAM -> machine == BigMachine.VENT_STACK ? fs -> false : machine == BigMachine.STEAM_DRYER && p.in()
                    ? fs -> fs.is(ModFluids.WET_STEAM.source.get()) || fs.is(ModFluids.CONTAMINATED_STEAM.source.get()) || fs.is(ModFluids.STEAM.source.get())
                    : machine == BigMachine.STEAM_GENERATOR || machine == BigMachine.STEAM_SEPARATOR || machine == BigMachine.STEAM_DRYER || machine == BigMachine.CONTAINMENT
                    ? fs -> fs.is(ModFluids.WET_STEAM.source.get()) || fs.is(ModFluids.CONTAMINATED_STEAM.source.get())
                    : fs -> fs.is(ModFluids.WET_STEAM.source.get());
            case FEEDWATER -> machine == BigMachine.STEAM_GENERATOR || machine == BigMachine.FEEDWATER_PUMP || machine == BigMachine.CONTAINMENT || machine == BigMachine.FAST_BREEDER || machine.isRbmk()
                    || machine == BigMachine.FEEDWATER_HEATER && p.out()
                    ? fs -> fs.is(ModFluids.FEEDWATER.source.get()) || fs.is(ModFluids.PREHEATED_FEEDWATER.source.get())
                    : fs -> fs.is(ModFluids.FEEDWATER.source.get());
            case WATER -> p.name().contains("heavy") ? fs -> fs.is(ModFluids.HEAVY_WATER.source.get())
                    : p.name().contains("chilled") ? fs -> fs.is(ModFluids.CHILLED_WATER.source.get())
                    : machine.isSpentFuelRack() ? fs -> fs.is(FluidTags.WATER) || fs.is(ModFluids.CHILLED_WATER.source.get())
                    : machine == BigMachine.DEUTERIUM_SEPARATOR ? fs -> fs.is(FluidTags.WATER) || fs.is(ModFluids.HEAVY_WATER.source.get())
                    : p.name().equals("hydraulic_in") ? fs -> fs.is(FluidTags.WATER) || fs.is(ModFluids.FEEDWATER.source.get()) || fs.is(ModFluids.PREHEATED_FEEDWATER.source.get())
                    : machine == BigMachine.EMERGENCY_COOLING ? fs -> fs.is(FluidTags.WATER) || fs.is(ModFluids.FEEDWATER.source.get())
                    : fs -> fs.is(FluidTags.WATER);
            case COOLANT -> machine == BigMachine.FAST_BREEDER ? fs -> fs.is(ModFluids.SODIUM_COOLANT.source.get())
                    : p.out() == (machine == BigMachine.CONDENSER || machine == BigMachine.RELIEF_TANK || machine == BigMachine.FUSION_REACTOR) ? fs -> fs.is(ModFluids.HOT_COOLANT.source.get())
                    : machine == BigMachine.CONDENSER || machine == BigMachine.RELIEF_TANK || machine == BigMachine.FUSION_REACTOR ? fs -> CoolantTypes.heatFactor(fs) > 0
                    : fs -> fs.is(ModFluids.COOLANT.source.get());
            case STEAM -> switch (machine) {
                case REHEATER -> p.out() ? fs -> fs.is(ModFluids.SUPERHEATED_STEAM.source.get()) : fs -> fs.is(ModFluids.STEAM.source.get());
                case FEEDWATER_HEATER, CONDENSER -> fs -> fs.is(ModFluids.EXHAUST_STEAM.source.get());
                case STEAM_PURIFIER -> p.in() ? fs -> fs.is(ModFluids.CONTAMINATED_STEAM.source.get()) || fs.is(ModFluids.STEAM.source.get())
                        : fs -> fs.is(ModFluids.STEAM.source.get());
                case STEAM_SEPARATOR, STEAM_DRYER -> fs -> fs.is(ModFluids.STEAM.source.get()) || fs.is(ModFluids.CONTAMINATED_STEAM.source.get());
                default -> fs -> fs.is(ModFluids.STEAM.source.get());
            };
            case PRIMARY -> p.name().contains("hot") || p.name().contains("relief") ? fs -> fs.is(ModFluids.HOT_PRIMARY_WATER.source.get())
                    : fs -> fs.is(ModFluids.PRIMARY_WATER.source.get());
            case BIG_WATER -> fs -> fs.is(FluidTags.WATER);
            case ACID -> machine.isStorageTank() ? fs -> true
                    : p.name().contains("crude") ? fs -> fs.is(ModFluids.CRUDE_OIL.source.get())
                    : p.name().contains("naphtha") ? fs -> fs.is(ModFluids.NAPHTHA.source.get())
                    : p.name().contains("refined_diesel") ? fs -> fs.is(ModFluids.REFINED_DIESEL.source.get())
                    : p.name().contains("diesel") && machine == BigMachine.EMERGENCY_DIESEL ? fs -> fs.is(ModFluids.DIESEL.source.get()) || fs.is(ModFluids.REFINED_DIESEL.source.get())
                    : p.name().contains("diesel") ? fs -> fs.is(ModFluids.DIESEL.source.get())
                    : p.name().startsWith("tar") ? fs -> fs.is(ModFluids.TAR.source.get())
                    : p.name().contains("lye") ? fs -> fs.is(ModFluids.LYE.source.get())
                    : p.name().contains("nitric") ? fs -> fs.is(ModFluids.NITRIC_ACID.source.get())
                    : p.name().contains("hlw") ? fs -> fs.is(ModFluids.HLW.source.get())
                    : p.name().contains("boric") ? fs -> fs.is(ModFluids.BORIC_ACID.source.get())
                    : p.name().contains("wastewater") ? fs -> fs.is(ModFluids.WASTEWATER.source.get())
                    : p.name().contains("hf") ? fs -> fs.is(ModFluids.HYDROFLUORIC_ACID.source.get())
                    : p.name().contains("hcl") ? fs -> fs.is(ModFluids.HYDROCHLORIC_ACID.source.get())
                    : fs -> fs.is(ModFluids.SULFURIC_ACID.source.get());
            case GAS -> p.name().contains("ethylene") ? fs -> fs.is(ModFluids.ETHYLENE.source.get()) || machine == BigMachine.GAS_GENERATOR && fs.is(ModFluids.NATURAL_GAS.source.get())
                    : p.name().contains("hydrogen") ? fs -> fs.is(ModFluids.HYDROGEN.source.get())
                    : p.name().contains("oxygen") ? fs -> fs.is(ModFluids.OXYGEN.source.get())
                    : p.name().contains("deuterium") ? fs -> fs.is(ModFluids.DEUTERIUM.source.get())
                    : p.name().contains("tritium") ? fs -> fs.is(ModFluids.TRITIUM.source.get())
                    : p.name().contains("uf6") ? fs -> fs.is(ModFluids.UF6.source.get())
                    : p.name().contains("nitrogen") ? fs -> fs.is(ModFluids.NITROGEN.source.get())
                    : p.name().contains("argon") ? fs -> fs.is(ModFluids.ARGON.source.get())
                    : p.name().contains("ammonia") ? fs -> fs.is(ModFluids.AMMONIA.source.get())
                    : p.name().startsWith("gas_") ? fs -> fs.is(ModFluids.NATURAL_GAS.source.get())
                    : p.name().contains("chlorine") ? fs -> fs.is(ModFluids.CHLORINE.source.get())
                    : fs -> fs.is(ModFluids.HELIUM.source.get());
            default -> fs -> false;
        };
    }

    private IFluidHandler fillOnly(FluidTank t, String port) {
        return new IFluidHandler() {
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int i) { return t.getFluid(); }
            @Override public int getTankCapacity(int i) { return t.getCapacity(); }
            @Override public boolean isFluidValid(int i, FluidStack s) { return t.isFluidValid(s); }
            @Override public int fill(FluidStack s, FluidAction a) {
                int n = t.fill(s, a);
                if (a.execute()) moved(port, n);
                return n;
            }
            @Override public FluidStack drain(FluidStack s, FluidAction a) { return FluidStack.EMPTY; }
            @Override public FluidStack drain(int n, FluidAction a) { return FluidStack.EMPTY; }
        };
    }

    private IFluidHandler drainOnly(FluidTank t, String port) {
        return new IFluidHandler() {
            @Override public int getTanks() { return 1; }
            @Override public FluidStack getFluidInTank(int i) { return t.getFluid(); }
            @Override public int getTankCapacity(int i) { return t.getCapacity(); }
            @Override public boolean isFluidValid(int i, FluidStack s) { return false; }
            @Override public int fill(FluidStack s, FluidAction a) { return 0; }
            @Override public FluidStack drain(FluidStack s, FluidAction a) { return took(port, t.drain(s, a), a); }
            @Override public FluidStack drain(int n, FluidAction a) { return took(port, t.drain(n, a), a); }
        };
    }

    public BigMachine machine() { return machine; }
    public boolean isFormed() { return formed; }
    public boolean isRunning() { return running; }
    public boolean blocked() { return blocked; }
    public boolean fission() { return fission; }
    public int formedRot() { return formed ? formedRot : -1; }
    public int hiddenRot() { return hiddenRot; }
    public boolean legacyWind() { return legacyWind; }

    public void keepWind() {
        legacyWind = false;
        setChanged();
    }

    public int rod() { return rod; }
    public int rodTarget() { return target; }
    public boolean terminalMode() { return terminalMode; }
    public int channel() { return channel; }
    public RodShaft[] shafts() { return shafts; }
    @Nullable public BigCrafter crafter() { return crafter; }
    @Nullable public com.sqc.nuclearsq.data.ControlDesk desk() { return desk; }
    @Nullable public com.sqc.nuclearsq.storage.ServerRack rack() { return rack; }
    @Nullable public com.sqc.nuclearsq.storage.ClusterMachine cluster() { return cluster; }
    @Nullable public java.util.UUID owner() { return owner; }

    public static java.util.Collection<BigMachineBlockEntity> machines() { return MACHINES; }
    public com.sqc.nuclearsq.machine.MachineAccess access() { return access; }

    public void setOwner(@Nullable java.util.UUID id) {
        owner = id;
        setChanged();
    }
    @Nullable public com.sqc.nuclearsq.storage.ComponentAssembler assembler() { return assembler; }

    public java.util.List<BlockPos> dataStarts() {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        out.add(worldPosition);
        if (formed) for (BigMachine.Port p : machine.ports) {
            BlockPos pos = portPos(p);
            if (pos != null) out.add(pos);
        }
        return out;
    }

    public void syncDesk() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private boolean rbmkViewDirty;

    @Nullable public RbmkCore rbmk() { return rbmk; }

    @Nullable public RbmkPlant rbmkPlant() { return rbmkPlant; }

    public byte[] poolView() { return poolView; }
    public long[] rbmkSink() { return rbmkSink; }
    public long rbmkJump() { return rbmkJump; }
    public byte[] rbmkFuel() { return rbmkFuel; }

    @Nullable public RbmkDesk rbmkDesk() { return rbmkDesk; }

    @Nullable
    public RbmkDesk rbmkPanelDesk() {
        if (!machine.isRbmkModule()) return null;
        BigMachineBlockEntity hull = rbmkHull();
        return hull == null ? null : hull.rbmkDesk;
    }

    @Nullable public RbmkDesk.View rbmkDeskView() { return rbmkDeskView; }

    public byte[] rbmkView() { return rbmkView; }

    @Nullable public BlockPos rbmkLink() { return rbmkLink; }

    public BlockPos rbmkCell(int i) {
        RbmkCore.Layout L = RbmkCore.layout(machine);
        return structure().world(worldPosition, Math.max(formedRot, 0), L.CENTER_X + L.DX[i], L.TOP_Y, L.CENTER_Z + L.DZ[i]);
    }

    @Nullable
    public BigMachineBlockEntity rbmkHull() {
        if (rbmk != null) return this;
        if (rbmkLink == null || level == null || !level.isLoaded(rbmkLink)) return null;
        return level.getBlockEntity(rbmkLink) instanceof BigMachineBlockEntity b && b.rbmk != null && b.formed ? b : null;
    }

    private void rbmkConsoleScan() {
        BlockPos found = null;
        for (com.sqc.nuclearsq.data.DataSource src : com.sqc.nuclearsq.data.DataNet.scan(level, cellPositions())) {
            if (level.getBlockEntity(src.pos()) instanceof BigMachineBlockEntity b && b.rbmk != null && b.formed) {
                found = b.getBlockPos();
                break;
            }
        }
        rbmkLink = found;
        BigMachineBlockEntity hull = rbmkHull();
        if (hull != null && machine.isRbmkModule()) hull.rbmkWatched = level.getGameTime();
        byte[] now = hull == null ? new byte[0] : hull.rbmk.view();
        if (!java.util.Arrays.equals(now, rbmkView)) {
            rbmkView = now;
            rbmkViewDirty = true;
        }
    }

    public java.util.List<BlockPos> cellPositions() {
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        out.add(worldPosition);
        int rot = formedRot();
        if (rot < 0) return out;
        MultiblockStructure s = structure();
        for (int[] c : machine.cells) {
            BlockPos p = s.world(worldPosition, rot, c[0], c[1], c[2]);
            if (!p.equals(worldPosition)) out.add(p);
        }
        return out;
    }
    @Nullable public ItemStackHandler items() { return items; }
    public int matched() { return matched; }
    public int total() { return total; }

    public int statusLamp() {
        if (!formed || rodFault || vesselDry) return 2;
        boolean any = false, busy = false;
        for (RodShaft s : shafts) {
            if (s.headY() < 0) continue;
            any = true;
            busy |= !s.locked() || s.busy(rod);
        }
        return !any ? 2 : busy ? 1 : 0;
    }
    public boolean isClient() { return level != null && level.isClientSide; }

    public BlockPos rodBase(RodShaft s) {
        return structure().world(worldPosition, Math.max(formedRot, 0), s.cellX, machine.ay, s.cellZ);
    }
    public int signalOut() { return signalOut; }
    public int lastMb() { return lastMb; }
    @Nullable public FluidTank tank(String port) { return tanks.get(port); }
    @Nullable public MachineEnergy energy() { return energy; }

    @Nullable public com.sqc.nuclearsq.exo.ExoChamber exo() { return exo; }
    @Nullable public com.sqc.nuclearsq.charging.ChargingBays bays() { return bays; }

    public boolean isGenerator() {
        return machine == BigMachine.SOLAR_FIELD || machine.isWind() || machine == BigMachine.COAL_GENERATOR || machine == BigMachine.FUEL_CELL || machine == BigMachine.GAS_GENERATOR || machine == BigMachine.EMERGENCY_DIESEL;
    }

    public int generatorPeak() {
        return machine == BigMachine.SOLAR_FIELD || machine.isWind() ? machine.extra("fe_per_tick_peak") : machine.extra("fe_per_tick");
    }

    public int windHeightPct() { return windHeightPct; }
    public int windSurroundPct() { return windSurroundPct; }
    public int windGustPct() { return windGustPct; }

    public int lastOut() { return lastOut; }
    @Nullable public BigBattery battery() { return battery; }
    @Nullable public Substation substation() { return substation; }

    public int chargeLevel() {
        if (isClient()) return charge;
        if (machine.isStorageTank()) {
            FluidTank t = tanks.get("fluid_in");
            long v = t == null ? 0 : t.getFluidAmount(), cap = t == null ? 1 : Math.max(1, t.getCapacity());
            return v <= 0 ? 0 : (int) Math.min(8, (v * 8 + cap - 1) / cap);
        }
        return battery == null ? 0 : battery.level();
    }

    @Nullable
    public IFluidHandler fluidsAt(String port) { return portFluids.get(port); }

    @Nullable
    public IEnergyStorage energyAt(String port) {
        if (battery != null) return battery.at(port);
        if (substation != null) return substation.at(port);
        BigMachine.Port p = machine.port(port);
        if (p == null || p.kind() != BigPortKind.ENERGY) return null;
        if (fusion != null) return p.in() ? FusionCore.receiveOnly(energy) : fusion.out();
        if (machine == BigMachine.CONTAINMENT) return p.in() ? receiveOnly(energy) : null;
        return energy;
    }

    private static IEnergyStorage receiveOnly(IEnergyStorage s) {
        return new IEnergyStorage() {
            @Override public int receiveEnergy(int max, boolean simulate) { return s.receiveEnergy(max, simulate); }
            @Override public int extractEnergy(int max, boolean simulate) { return 0; }
            @Override public int getEnergyStored() { return s.getEnergyStored(); }
            @Override public int getMaxEnergyStored() { return s.getMaxEnergyStored(); }
            @Override public boolean canExtract() { return false; }
            @Override public boolean canReceive() { return true; }
        };
    }

    @Nullable
    public IItemHandler itemsAt(String port) {
        BigMachine.Port p = machine.port(port);
        if (p == null || p.kind() != BigPortKind.ITEM) return null;
        if (plant != null) return plant.at(p);
        if (rbmkPlant != null) return rbmkPlant.at(p);
        if (greenhouse != null) return p.out() ? extractOnly(greenhouse.output()) : insertOnly(p.name().startsWith("seed") ? greenhouse.seeds() : greenhouse.fertilizer());
        if (pen != null) return p.out() ? extractOnly(pen.output()) : insertOnly(pen.feed());
        if (bays != null) return p.in() ? insertOnly(bays.items()) : bays.full();
        if (items == null) return null;
        if (quarry != null) return p.in() ? insertOnly(quarry.stock()) : extractOnly(items);
        if (assembler != null && p.in()) return assembler.input(this);
        if (fusion != null) return FusionCore.view(items, p.in());
        IItemHandler h = machine == BigMachine.WASTE_REPOSITORY ? insertOnly(items)
                : breeder != null ? breederView()
                : crafter != null && level != null ? crafter.automation(level) : items;
        return p.in() && p.out() ? h : p.in() ? insertOnly(h) : extractOnly(h);
    }

    private IItemHandler breederView() {
        return new IItemHandler() {
            @Override public int getSlots() { return items.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) { return items.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return BreederCore.accepts(slot, stack) ? items.insertItem(slot, stack, simulate) : stack;
            }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return slot < BreederCore.OUT_FIRST ? ItemStack.EMPTY : items.extractItem(slot, amount, simulate);
            }
            @Override public int getSlotLimit(int slot) { return items.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return BreederCore.accepts(slot, stack); }
        };
    }

    private static IItemHandler insertOnly(IItemHandler h) {
        return new IItemHandler() {
            @Override public int getSlots() { return h.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) { return h.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return h.insertItem(slot, stack, simulate); }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return ItemStack.EMPTY; }
            @Override public int getSlotLimit(int slot) { return h.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return h.isItemValid(slot, stack); }
        };
    }

    private static IItemHandler extractOnly(IItemHandler h) {
        return new IItemHandler() {
            @Override public int getSlots() { return h.getSlots(); }
            @Override public ItemStack getStackInSlot(int slot) { return h.getStackInSlot(slot); }
            @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
            @Override public ItemStack extractItem(int slot, int amount, boolean simulate) { return h.extractItem(slot, amount, simulate); }
            @Override public int getSlotLimit(int slot) { return h.getSlotLimit(slot); }
            @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
        };
    }

    public static boolean holdsWater(ItemStack stack) {
        return FluidUtil.getFluidContained(stack).filter(f -> f.is(net.minecraft.world.level.material.Fluids.WATER)).isPresent();
    }

    public boolean acceptHeld(Player player, net.minecraft.world.InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (machine.isSpentFuelRack() && com.sqc.nuclearsq.spent.SpentFuel.isSpentRod(held)) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.rack.assembled_only"), true);
            return true;
        }
        if (machine.isGreenhouse()) {
            boolean denied = player instanceof net.minecraft.server.level.ServerPlayer rp && !access.can(rp, owner, com.sqc.nuclearsq.machine.MachineAccess.USE);
            if (denied || !formed || !FluidUtil.interactWithFluidHandler(player, hand, portFluids.get("water_in"))) use(player);
            return true;
        }
        if (machine.isStorageTank()) return formed && net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, tanks.get("fluid_in"));
        if (breeder != null && formed) {
            FluidTank sodium = tanks.get("sodium_in");
            if (sodium != null && net.neoforged.neoforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, portFluids.get("sodium_in"))) return true;
            ItemStack rest = BreederCore.insert(items, held.copy());
            if (rest.getCount() == held.getCount()) return false;
            player.setItemInHand(hand, rest);
            return true;
        }
        if (machine != BigMachine.WASTE_REPOSITORY || items == null || !formed || !com.sqc.nuclearsq.spent.SpentFuel.isWaste(held)) return false;
        ItemStack rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(items, held.copy(), false);
        if (rest.getCount() == held.getCount()) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.repository.full"), true);
            return true;
        }
        player.setItemInHand(hand, rest);
        player.displayClientMessage(Component.translatable("message.nuclearsq.repository.added", held.getCount() - rest.getCount()), true);
        return true;
    }

    public long disposed() { return disposed; }

    private int waterColumn() {
        if (level == null || formedRot < 0 || crafter == null) return 0;
        int need = crafter.columnNeeded(), min = need;
        for (int x = 0; x < structure().width(); x++) {
            for (int z = 0; z < structure().depth(); z++) {
                int n = 0;
                while (n < need && wet(structure().world(worldPosition, formedRot, x, structure().height() + n, z))) n++;
                min = Math.min(min, n);
            }
        }
        return min;
    }

    private boolean wet(BlockPos p) {
        if (level.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER)) return true;
        BlockState st = level.getBlockState(p);
        if (!(st.getBlock() instanceof com.sqc.nuclearsq.reactor.FuelRodBlock || st.getBlock() instanceof com.sqc.nuclearsq.reactor.FuelRodHeadBlock)) return false;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(p.relative(d)).is(net.minecraft.tags.FluidTags.WATER)) return true;
        }
        return false;
    }

    public Component rackLine() {
        String k = "message.nuclearsq.rack.";
        int rods = 0;
        for (RodShaft s : shafts) if (s.headY() >= 0) rods++;
        Component feed = Component.translatable(k + (crafter != null && crafter.feedOk() ? "feed_ok" : "feed_missing"),
                crafter == null ? 0 : crafter.waterAmount());
        return Component.translatable(k + "line", feed, crafter == null ? 0 : crafter.column(),
                crafter == null ? 0 : crafter.columnNeeded(), rods, shafts.length);
    }

    @Nullable
    private FuelRodBlockEntity[] rodBlocks(RodShaft s) {
        if (s.headY() < 0 || level == null) return null;
        FuelRodBlockEntity[] out = new FuelRodBlockEntity[com.sqc.nuclearsq.reactor.FuelRodHeadBlock.ROD_BLOCKS];
        BlockPos base = rodBase(s);
        for (int i = 1; i <= out.length; i++) {
            if (!(level.getBlockEntity(base.above(s.headY() - i)) instanceof FuelRodBlockEntity f)) return null;
            out[i - 1] = f;
        }
        return out;
    }

    public int rackState(int shaft) {
        if (shaft < 0 || shaft >= shafts.length) return BigCrafter.RackView.EMPTY;
        FuelRodBlockEntity[] b = rodBlocks(shafts[shaft]);
        if (b == null) return BigCrafter.RackView.EMPTY;
        boolean cooled = true;
        for (FuelRodBlockEntity f : b) {
            if (f.getRemaining() > 0 || f.isUnloaded()) return BigCrafter.RackView.FRESH;
            cooled &= f.isCooled();
        }
        return cooled ? BigCrafter.RackView.COOLED : BigCrafter.RackView.HOT;
    }

    public static boolean rodClamped(net.minecraft.world.level.Level level, BlockPos head) {
        for (BigMachineBlockEntity m : BAYS) {
            if (m.isRemoved() || m.level != level || !m.formed) continue;
            for (RodShaft s : m.shafts) {
                BlockPos base = m.rodBase(s);
                int dy = head.getY() - base.getY();
                if (s.locked() && head.getX() == base.getX() && head.getZ() == base.getZ() && dy >= RodShaft.FULL_HEAD_Y && dy <= m.maxHeadY()) return true;
            }
        }
        return false;
    }

    @Nullable
    public static int[] rodSeat(net.minecraft.world.level.Level level, int x, int z, int belowY) {
        for (BigMachineBlockEntity m : BAYS) {
            if (m.isRemoved() || m.level != level || !m.formed || m.machine == BigMachine.FUEL_ASSEMBLY_PLANT) continue;
            for (RodShaft s : m.shafts) {
                BlockPos base = m.rodBase(s);
                if (base.getX() == x && base.getZ() == z && base.getY() < belowY)
                    return new int[] {base.getY() + m.inletY() + com.sqc.nuclearsq.reactor.FuelRodHeadBlock.ROD_BLOCKS};
            }
        }
        return null;
    }

    public boolean rackInPlace(int shaft) {
        RodShaft s = shafts[shaft];
        return s.headY() >= 0 && s.locked() && s.shown() >= s.headY() - RodShaft.FULL_HEAD_Y - 0.001f;
    }

    private BigCrafter.RackView rackView() {
        return new BigCrafter.RackView() {
            @Override public int state(int shaft) { return rackState(shaft); }
            @Override public boolean inPlace(int shaft) { return rackInPlace(shaft); }

            @Override
            public void cooled(int shaft) {
                FuelRodBlockEntity[] b = rodBlocks(shafts[shaft]);
                if (b != null) for (FuelRodBlockEntity f : b) f.setCooled(true);
                setRackReleased(shaft, true);
            }
        };
    }

    public void setRackReleased(int shaft, boolean value) {
        if (shaft < 0 || shaft >= shafts.length || shaft >= released.length || level == null) return;
        RodShaft s = shafts[shaft];
        released[shaft] = value && s.headY() >= 0;
        if (s.setLocked(!released[shaft] && s.headY() >= 0)) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public boolean rackReleased(int shaft) { return shaft >= 0 && shaft < released.length && released[shaft]; }

    private void rackScan() {
        for (int i = 0; i < shafts.length; i++) {
            RodShaft s = shafts[i];
            if (s.headY() < 0) released[i] = false;
            else if (!released[i] && !s.locked()) s.setLocked(true);
        }
    }

    @Override
    public int cherenkov() { return cherenkov; }

    @Override
    public void setCherenkov(int value) {
        if (value == cherenkov || level == null) return;
        cherenkov = value;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    public boolean cherenkovCovers(BlockPos p) {
        if (shafts.length == 0 || !formed || formedRot < 0) return false;
        MultiblockStructure s = structure();
        BlockPos a = s.world(worldPosition, formedRot, 0, 0, 0), b = s.world(worldPosition, formedRot, machine.w - 1, machine.h - 1, machine.d - 1);
        return p.getX() >= Math.min(a.getX(), b.getX()) && p.getX() <= Math.max(a.getX(), b.getX())
                && p.getY() >= Math.min(a.getY(), b.getY()) && p.getY() <= Math.max(a.getY(), b.getY())
                && p.getZ() >= Math.min(a.getZ(), b.getZ()) && p.getZ() <= Math.max(a.getZ(), b.getZ());
    }

    private static final int SHAFT_SCAN_TICKS = 4;

    private static int[][] rackCells(int side) {
        int[][] c = new int[side * side][];
        for (int i = 0; i < c.length; i++) c[i] = new int[]{i % side, i / side};
        return c;
    }

    public int inletY() {
        if (machine.isRodPlant()) return machine.h - 1;
        if (machine.isSpentFuelRack() || containmentOnTop() == null) return machine.h - machine.ay;
        return RodShaft.FULL_HEAD_Y + BigMachine.CONTAINMENT.h - CONTAINMENT_DRIVE_Y - BigMachine.CONTROL_ROD_DRIVE.h + 1;
    }

    public void refillShell() {
        if (formed && formedRot >= 0) setPartsHidden(formedRot, true);
    }

    public int maxHeadY() {
        if (machine.isSpentFuelRack()) return RodShaft.MAX_HEAD_Y;
        return inletY() + RodShaft.MAX_HEAD_Y - RodShaft.FULL_HEAD_Y;
    }

    @Nullable
    public BigMachineBlockEntity containmentOnTop() {
        if (machine != BigMachine.CONTROL_ROD_DRIVE || level == null || !formed || formedRot < 0) return null;
        BlockPos at = containmentAnchor(worldPosition, formedRot);
        return level.isLoaded(at) && level.getBlockEntity(at) instanceof BigMachineBlockEntity c && c.machine == BigMachine.CONTAINMENT
                && c.formed && c.formedRot == formedRot ? c : null;
    }

    public static BlockPos containmentAnchor(BlockPos drive, int rot) {
        BigMachine d = BigMachine.CONTROL_ROD_DRIVE, c = BigMachine.CONTAINMENT;
        int dx = (c.w - d.w) / 2, dz = (c.d - d.d) / 2;
        return d.structure.world(drive, rot, c.ax - dx, c.ay - CONTAINMENT_DRIVE_Y, c.az - dz);
    }

    public static BlockPos driveAnchorIn(BlockPos hull, int rot) {
        BigMachine d = BigMachine.CONTROL_ROD_DRIVE, c = BigMachine.CONTAINMENT;
        int dx = (c.w - d.w) / 2, dz = (c.d - d.d) / 2;
        return c.structure.world(hull, rot, d.ax + dx, d.ay + CONTAINMENT_DRIVE_Y, d.az + dz);
    }

    @Nullable
    public static BigMachineBlockEntity containmentAround(net.minecraft.world.level.Level level, BlockPos target) {
        BigMachine d = BigMachine.CONTROL_ROD_DRIVE, c = BigMachine.CONTAINMENT;
        int dx = (c.w - d.w) / 2, dz = (c.d - d.d) / 2;
        for (BigMachineBlockEntity h : level.isClientSide ? CLIENT_HULLS : HULLS) {
            if (h.isRemoved() || h.level != level || !h.formed || h.formedRot < 0) continue;
            BlockPos a = c.structure.world(h.worldPosition, h.formedRot, dx, CONTAINMENT_DRIVE_Y - 1, dz);
            BlockPos b = c.structure.world(h.worldPosition, h.formedRot, dx + d.w - 1, CONTAINMENT_DRIVE_Y - 1, dz + d.d - 1);
            if (target.getX() >= Math.min(a.getX(), b.getX()) && target.getX() <= Math.max(a.getX(), b.getX())
                    && target.getZ() >= Math.min(a.getZ(), b.getZ()) && target.getZ() <= Math.max(a.getZ(), b.getZ())
                    && target.getY() >= a.getY() && target.getY() <= a.getY() + 1) return h;
        }
        return null;
    }

    @Nullable
    public static BigMachineBlockEntity driveUnder(net.minecraft.world.level.Level level, BlockPos target) {
        for (BigMachineBlockEntity d : level.isClientSide ? CLIENT_DRIVES : DRIVES) {
            if (d.isRemoved() || d.level != level || !d.formed || d.formedRot < 0) continue;
            MultiblockStructure s = d.structure();
            BlockPos a = s.world(d.worldPosition, d.formedRot, 0, 0, 0), b = s.world(d.worldPosition, d.formedRot, d.machine.w - 1, d.machine.h - 1, d.machine.d - 1);
            int top = Math.max(a.getY(), b.getY());
            if (target.getX() >= Math.min(a.getX(), b.getX()) && target.getX() <= Math.max(a.getX(), b.getX())
                    && target.getZ() >= Math.min(a.getZ(), b.getZ()) && target.getZ() <= Math.max(a.getZ(), b.getZ())
                    && target.getY() >= top - 1 && target.getY() <= top + 1) return d;
        }
        return null;
    }

    private int stroke() {
        if (plant != null) return plant.stroke();
        return machine.isSpentFuelRack() ? ROD_MAX : rod;
    }

    private MultiblockStructure structure() { return machine.structure; }

    public static final int QUIET_CELLS = 2000;
    public static final int QUIET = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;

    @Nullable
    public BlockPos portPos(BigMachine.Port p) {
        if (formedRot < 0 || level == null) return null;
        BlockPos pos = structure().world(worldPosition, formedRot, p.x(), p.y(), p.z());
        return level.getBlockState(pos).is(BigMachineRegistry.PORTS.get(p.kind()).get()) ? pos : null;
    }

    @Nullable
    public BlockPos dataBridge(String from) {
        if (machine != BigMachine.CONTAINMENT || formedRot < 0 || level == null) return null;
        BigMachine.Port p = machine.port(from.equals("data") ? "data_inner" : from.equals("data_inner") ? "data" : "");
        if (p == null) return null;
        BlockPos pos = structure().world(worldPosition, formedRot, p.x(), p.y(), p.z());
        if (!com.sqc.nuclearsq.data.ChunkGuard.loaded(level, pos)) return null;
        return level.getBlockState(pos).is(BigMachineRegistry.PORTS.get(p.kind()).get()) ? pos : null;
    }

    private void notifyPorts() {
        for (BigMachine.Port p : machine.ports) {
            BlockPos pos = portPos(p);
            if (pos == null) continue;
            level.invalidateCapabilities(pos);
            level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
        }
    }

    private void linkPorts(boolean link) {
        for (BigMachine.Port p : machine.ports) {
            BlockPos pos = portPos(p);
            if (pos != null && level.getBlockEntity(pos) instanceof BigPortBlockEntity be) {
                be.link(link ? worldPosition : null, p.name());
            }
        }
    }

    private void setPartsHidden(int rot, boolean hidden) {
        if (rot < 0 || level == null) return;
        MultiblockStructure s = structure();
        int flags = s.size >= QUIET_CELLS ? QUIET : net.minecraft.world.level.block.Block.UPDATE_ALL;
        boolean sky = hidden && (machine == BigMachine.SOLAR_FIELD || machine == BigMachine.CONTROL_ROD_DRIVE);
        for (MultiblockStructure.Cell c : s.cells(worldPosition, rot)) {
            BlockState st = level.getBlockState(c.pos());
            if (!c.ok(st) || !st.hasProperty(ReactorProps.FORMED)) continue;
            BlockState want = st.setValue(ReactorProps.FORMED, hidden);
            if (want.hasProperty(com.sqc.nuclearsq.reactor.ReactorCasingBlock.SKY)) want = want.setValue(com.sqc.nuclearsq.reactor.ReactorCasingBlock.SKY, sky);
            if (want != st) level.setBlock(c.pos(), want, flags);
        }
        BigShellBlock shell = machine.shellBlock();
        for (int[] cell : machine.cells) {
            if (s.charAt(cell[0], cell[1], cell[2]) != ' ') continue;
            BlockPos p = s.world(worldPosition, rot, cell[0], cell[1], cell[2]);
            BlockState st = level.getBlockState(p);
            if (hidden && (st.isAir() || st.is(Blocks.WATER))) {
                level.setBlock(p, com.sqc.nuclearsq.multiblock.Waterlog.at(
                        shell.state(doorShape(cell), rot), level, p), flags);
            } else if (hidden && st.is(shell)) {
                BlockState want = com.sqc.nuclearsq.multiblock.Waterlog.at(shell.state(doorShape(cell), rot), level, p);
                if (want != st) level.setBlock(p, want, flags);
            } else if (!hidden && st.is(shell)) {
                level.setBlock(p, com.sqc.nuclearsq.multiblock.Waterlog.leftover(st), flags);
            }
        }
        if (hidden && shellClean) {
            shellClean = false;
            java.util.Set<Long> used = new java.util.HashSet<>();
            for (int[] cell : machine.cells) used.add(BlockPos.asLong(cell[0], cell[1], cell[2]));
            for (int y = 0; y < s.height(); y++) for (int z = 0; z < s.depth(); z++) for (int x = 0; x < s.width(); x++) {
                if (s.charAt(x, y, z) != ' ' || used.contains(BlockPos.asLong(x, y, z))) continue;
                BlockPos p = s.world(worldPosition, rot, x, y, z);
                BlockState st = level.getBlockState(p);
                if (st.is(shell)) level.setBlock(p, com.sqc.nuclearsq.multiblock.Waterlog.leftover(st), flags);
            }
        }
    }

    private int doorShape(int[] cell) {
        if (pen != null) return AnimalPen.shape(cell, doorOpen, pen.kind());
        return doorOpen && machine == BigMachine.CONTAINMENT && ContainmentDoor.isDoor(cell[0], cell[1], cell[2])
                ? ContainmentDoor.open(cell[3]) : cell[3];
    }

    public boolean doorOpen() { return doorOpen; }

    @Nullable
    public AnimalPenCore pen() { return pen; }

    @Nullable
    public int[] cellAt(BlockPos p) {
        if (!formed || formedRot < 0) return null;
        for (int[] c : machine.cells) if (structure().world(worldPosition, formedRot, c[0], c[1], c[2]).equals(p)) return c;
        return null;
    }

    void refreshPen() {
        if (pen == null || !formed || formedRot < 0 || level == null || level.isClientSide) return;
        BigShellBlock shell = machine.shellBlock();
        for (int[] cell : machine.cells) {
            if (!AnimalPen.changes(cell)) continue;
            BlockPos p = structure().world(worldPosition, formedRot, cell[0], cell[1], cell[2]);
            BlockState st = level.getBlockState(p), want = com.sqc.nuclearsq.multiblock.Waterlog.at(shell.state(doorShape(cell), formedRot), level, p);
            if (st.is(shell) && st != want) level.setBlock(p, want, net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
    }

    public void setGate(net.minecraft.world.entity.player.Player player, boolean open) {
        if (pen == null || !formed || formedRot < 0 || level == null || level.isClientSide || open == doorOpen) return;
        if (player instanceof net.minecraft.server.level.ServerPlayer rp && !access.can(rp, owner, com.sqc.nuclearsq.machine.MachineAccess.USE)) {
            rp.displayClientMessage(Component.translatable("message.nuclearsq.access.denied"), true);
            return;
        }
        AABB gate = AABB.encapsulatingFullBlocks(structure().world(worldPosition, formedRot, AnimalPen.GATE_X - 1, 0, 0), structure().world(worldPosition, formedRot, AnimalPen.GATE_X + 1, 1, 0));
        if (!open && !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, gate.deflate(0.1)).isEmpty()) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.animal_pen.gate_blocked"), true);
            return;
        }
        doorOpen = open;
        refreshPen();
        level.playSound(null, structure().world(worldPosition, formedRot, AnimalPen.GATE_X, 0, 0), open ? net.minecraft.sounds.SoundEvents.FENCE_GATE_OPEN : net.minecraft.sounds.SoundEvents.FENCE_GATE_CLOSE,
                net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    public boolean isDoorPos(BlockPos p) {
        if (machine != BigMachine.CONTAINMENT || !formed || formedRot < 0) return false;
        for (int x = ContainmentDoor.X0; x <= ContainmentDoor.X1; x++) {
            for (int y = 0; y < ContainmentDoor.HEIGHT; y++) {
                for (int z = 0; z < ContainmentDoor.DEPTH; z++) {
                    if (structure().world(worldPosition, formedRot, x, y, z).equals(p)) return true;
                }
            }
        }
        return false;
    }

    public boolean setDoor(boolean open) {
        if (machine != BigMachine.CONTAINMENT || !formed || formedRot < 0 || level == null || level.isClientSide) return false;
        if (open == doorOpen) return true;
        MultiblockStructure s = structure();
        if (!open) {
            net.minecraft.world.phys.AABB box = net.minecraft.world.phys.AABB.encapsulatingFullBlocks(
                    s.world(worldPosition, formedRot, ContainmentDoor.X0, 0, 0),
                    s.world(worldPosition, formedRot, ContainmentDoor.X1, ContainmentDoor.HEIGHT - 1, ContainmentDoor.DEPTH - 1));
            if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, box).isEmpty()) return false;
        }
        doorOpen = open;
        BigShellBlock shell = machine.shellBlock();
        for (int[] cell : machine.cells) {
            if (!ContainmentDoor.isDoor(cell[0], cell[1], cell[2])) continue;
            BlockPos p = s.world(worldPosition, formedRot, cell[0], cell[1], cell[2]);
            if (!level.getBlockState(p).is(shell)) continue;
            level.setBlock(p, com.sqc.nuclearsq.multiblock.Waterlog.at(shell.state(doorShape(cell), formedRot), level, p), net.minecraft.world.level.block.Block.UPDATE_ALL);
        }
        BlockPos mid = s.world(worldPosition, formedRot, ContainmentDoor.X0, 1, 0);
        level.playSound(null, mid, com.sqc.nuclearsq.registry.ModSounds.get("containment_door"), net.minecraft.sounds.SoundSource.BLOCKS, 2f, 1.0f);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        return true;
    }

    public void toggleDoor(net.minecraft.world.entity.player.Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer rp && !access.can(rp, owner, com.sqc.nuclearsq.machine.MachineAccess.USE)) {
            rp.displayClientMessage(Component.translatable("message.nuclearsq.access.denied"), true);
        } else if (!formed) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.containment.door_unformed"), true);
        } else if (!setDoor(!doorOpen)) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.containment.door_blocked"), true);
        }
    }

    public void doorRedstone() {
        if (level == null) return;
        boolean on = level.hasNeighborSignal(worldPosition);
        if (machine == BigMachine.CONTAINMENT && formed && formedRot >= 0) {
            for (int x = ContainmentDoor.X0; x <= ContainmentDoor.X1; x++) {
                for (int y = 0; y < ContainmentDoor.HEIGHT; y++) {
                    for (int z = 0; z < ContainmentDoor.DEPTH; z++) on |= level.hasNeighborSignal(structure().world(worldPosition, formedRot, x, y, z));
                }
            }
        }
        doorRedstone(on);
    }

    public void doorRedstone(boolean powered) {
        if (machine != BigMachine.CONTAINMENT || powered == doorPowered) return;
        doorPowered = powered;
        setChanged();
        if (formed) setDoor(powered);
    }

    public void onBroken() {
        if (level == null) return;
        if (assembler != null) assembler.returnBuffer(level, this);
        if (quarry != null) {
            quarry.removeFrame(level);
            for (ItemStack st : quarry.takeChips()) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), st);
            for (ItemStack st : quarry.takePending()) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), st);
        }
        if (greenhouse != null) greenhouse.unlight(level);
        if (plant != null) plant.dropAll(level, worldPosition);
        if (rbmkPlant != null) rbmkPlant.dropAll(level, worldPosition);
        if (greenhouse != null) for (ItemStack st : greenhouse.contents()) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), st);
        if (pen != null) for (ItemStack st : pen.contents()) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), st);
        if (exo != null) for (ItemStack st : exo.contents()) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), st);
        if (bays != null) for (int i = 0; i < com.sqc.nuclearsq.charging.ChargingBays.BAYS; i++) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), bays.items().getStackInSlot(i));
        FlowUpgradeItem.drop(level, worldPosition, this);
        for (ItemStack part : new ItemStack[] {PartStages.stack(PartStages.MODERATORS, moderator), PartStages.stack(PartStages.COOLERS, cooler)}) {
            if (!part.isEmpty()) net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), part);
        }
        moderator = 0;
        cooler = 0;
        for (RodShaft s : shafts) s.syncDriven(level, rodBase(s), false);
        setPartsHidden(hiddenRot, false);
        hiddenRot = -1;
        if (formedRot >= 0) linkPorts(false);
        if (substation != null) {
            int wires = com.sqc.nuclearsq.transport.GridNode.unlinkAll(level, substation);
            while (wires > 0) {
                int n = Math.min(64, wires);
                wires -= n;
                net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(),
                        new ItemStack(com.sqc.nuclearsq.transport.GridRegistry.WIRE.get(), n));
            }
        }
        if (items != null) {
            for (int i = 0; i < items.getSlots(); i++) {
                net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(),
                        worldPosition.getZ(), items.getStackInSlot(i));
                items.setStackInSlot(i, ItemStack.EMPTY);
            }
        }
        if (crafter != null) {
            net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(),
                    worldPosition.getZ(), crafter.takePending());
        }
        if (assembler != null) {
            for (ItemStack st : assembler.drops()) {
                net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), st);
            }
        }
        if (rack != null) {
            for (int i = 0; i < rack.slots(); i++) {
                net.minecraft.world.Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(),
                        worldPosition.getZ(), rack.drives().getStackInSlot(i).copy());
                rack.drives().setStackInSlot(i, ItemStack.EMPTY);
            }
            if (level instanceof net.minecraft.server.level.ServerLevel sl) rack.releaseAll(sl, worldPosition);
        }
    }

    private boolean loaded(MultiblockStructure s, int rot) {
        if (Math.max(machine.w, machine.d) <= 16) return true;
        BlockPos a = s.world(worldPosition, rot, 0, 0, 0), b = s.world(worldPosition, rot, machine.w - 1, 0, machine.d - 1);
        int y = level.getMinBuildHeight();
        for (int cx = Math.min(a.getX(), b.getX()) >> 4; cx <= Math.max(a.getX(), b.getX()) >> 4; cx++)
            for (int cz = Math.min(a.getZ(), b.getZ()) >> 4; cz <= Math.max(a.getZ(), b.getZ()) >> 4; cz++)
                if (!level.isLoaded(new BlockPos(cx << 4, y, cz << 4))) return false;
        return true;
    }

    private int bestLoadedRot(MultiblockStructure s) {
        int best = -1, bestN = -1;
        for (int r = 0; r < 4; r++) {
            if (!loaded(s, r)) continue;
            int n = s.matched(level, worldPosition, r);
            if (n > bestN) { bestN = n; best = r; }
        }
        return best;
    }

    private static final int UNFORMED_MAX_DELAY = 40, UNFORMED_MAX_DELAY_HUGE = 100;
    private int unformedDelay = 20, unformedWait, unformedChecks;

    private void checkStructure() {
        MultiblockStructure s = structure();
        if (!formed && (unformedWait -= 20) > 0) return;
        int before = matched;
        if (formed && formedRot >= 0 && !loaded(s, formedRot)) return;
        int rot;
        if (formed && formedRot >= 0) rot = formedRot;
        else if (formedRot >= 0 && unformedChecks++ % 4 != 0 && loaded(s, formedRot)) rot = formedRot;
        else rot = bestLoadedRot(s);
        if (rot < 0) return;
        matched = s.matched(level, worldPosition, rot);
        if (formed && matched != s.size) {
            rot = bestLoadedRot(s);
            if (rot < 0) return;
            matched = s.matched(level, worldPosition, rot);
        }
        if (formedRot >= 0 && rot != formedRot) linkPorts(false);
        formedRot = rot;
        total = s.size;
        boolean wasFormed = formed;
        formed = matched == total;
        if (formed || matched != before) {
            unformedDelay = 20;
            unformedChecks = 0;
        } else {
            unformedDelay = Math.min(unformedDelay * 2, s.size >= QUIET_CELLS ? UNFORMED_MAX_DELAY_HUGE : UNFORMED_MAX_DELAY);
        }
        unformedWait = unformedDelay;
        linkPorts(formed);
        if (formed && !wasFormed) notifyPorts();
        int want = formed ? formedRot : -1;
        if (reassert && want >= 0 && want == hiddenRot) setPartsHidden(want, true);
        reassert = hiddenRot >= 0;
        if (want != hiddenRot) {
            setPartsHidden(hiddenRot, false);
            setPartsHidden(want, true);
            hiddenRot = want;
            setChanged();
        }
    }

    public void serverTick() {
        if (level == null) return;
        if (!marksChecked) {
            marksChecked = true;
            com.sqc.nuclearsq.kit.KitMarks.repair(level, worldPosition, machine.id);
        }
        boolean wasFormed = formed, wasRunning = running, wasFault = rodFault, wasDry = vesselDry, wasBlocked = blocked;
        boolean wasHot = core != null && core.hot(), wasFission = fission;
        int wasRot = formedRot, wasRod = rod, wasHeads = rodHeads(), wasCharge = sentCharge;
        boolean full = ticks++ % 20 == 0;
        if (full && machine.showsFlow()) flowTick();
        if (full) checkStructure();
        if (full && formed && noMobs()) clearMobs();
        if (full && formed && formedRot >= 0) clearBats();
        if (full && crafter != null && BigCrafter.usesModules(machine)) scanModules();
        if (shafts.length > 0 && (full || ticks % SHAFT_SCAN_TICKS == 0)) {
            int maxHead = maxHeadY();
            for (RodShaft s : shafts) s.scan(level, rodBase(s), formed, maxHead);
            if (machine.isSpentFuelRack() && crafter != null) rackScan();
        }
        if (full && machine.isSpentFuelRack() && crafter != null) {
            crafter.setColumn(formed ? waterColumn() : 0);
        }
        if (rack != null && level instanceof net.minecraft.server.level.ServerLevel sl) rack.tick(sl, worldPosition, formed, enabled);
        lastMb = formed && (enabled || machine == BigMachine.CONTROL_ROD_DRIVE || machine == BigMachine.CONTAINMENT || machine.isRbmk()) ? work() : 0;
        if (core != null && !formed) core.idle();
        if (bays != null && !(formed && enabled)) bays.stop();
        if (!enabled && machine != BigMachine.CONTROL_ROD_DRIVE) powered = false;
        idle = lastMb > 0 ? 0 : Math.min(idle + 1, RUN_HOLD);
        running = formed && idle < RUN_HOLD;
        fission = machine == BigMachine.CONTROL_ROD_DRIVE && running && enabled && reactorPower() > 0;
        blocked = machine == BigMachine.BLAST_FURNACE && formed && !running && crafter != null && crafter.status() == BigCrafter.OUTPUT_FULL;
        if (machine == BigMachine.SAWMILL && running && ticks % 10 == 0) sawHurt();
        if (formed) pushOutputs();
        if (formed && owner != null) {
            String mark = rankMark();
            if (mark != null) com.sqc.nuclearsq.progression.Titles.mark(level, owner, mark);
            if (lastOut > 0 && (isGenerator() || machine == BigMachine.SHAFT_GENERATOR || machine == BigMachine.FUSION_REACTOR))
                com.sqc.nuclearsq.progression.Titles.power(level, owner, lastOut);
        }
        if (battery != null) batteryFlow = battery.tick(level.hasNeighborSignal(worldPosition));
        if (machine.isSpentFuelRack() && crafter != null && ticks % 20 == 0 && level instanceof net.minecraft.server.level.ServerLevel sl) {
            com.sqc.nuclearsq.radiation.RadiationManager.emit(sl, worldPosition, crafter.poolRadiation(formed));
        }
        if (machine == BigMachine.CONTROL_ROD_DRIVE) {
            FluidTank hyd = tanks.get("hydraulic_in");
            rodFault = formed && (!powered || hyd == null || hyd.getFluidAmount() < rate("hydraulic_in") * ROD_STEP_TICKS);
        }
        boolean rodSync = rbmk != null && rbmk.takeDirty() || rbmkViewDirty | (rbmkDesk != null && rbmk == null && rbmkDesk.takeDirty());
        rbmkViewDirty = false;
        for (RodShaft s : shafts) rodSync |= s.update(level, rodBase(s), formed, stroke());
        ItemStack product = crafter != null && machine.showsProduct() ? crafter.product() : ItemStack.EMPTY;
        if ((machine == BigMachine.ORE_WASHER || machine == BigMachine.SAWMILL) && product.isEmpty()) product = shown;
        boolean productSync = !ItemStack.isSameItemSameComponents(product, shown);
        if (productSync) shown = product.copyWithCount(1);
        boolean solderSync = machine == BigMachine.SOLDER_MACHINE && crafter != null
                && solder.update(level.getGameTime(), crafter.progress(), crafter.maxProgress(), crafter.workSpeed(), crafter.status() == BigCrafter.OK);
        if (formed != wasFormed || formedRot != wasRot || running != wasRunning || blocked != wasBlocked || rodFault != wasFault || vesselDry != wasDry || rod != wasRod || rodHeads() != wasHeads || rodSync
                || (core != null && core.hot() != wasHot) || fission != wasFission || chargeLevel() != wasCharge
                || (machine == BigMachine.PARTICLE_ASSEMBLER && crafter != null && crafter.particleSyncDue())
                || solderSync
                || (rack != null && ticks % 5 == 0 && rack.syncDue() != null) || (exo != null && exo.takeDirty()) || (bays != null && bays.takeDirty()) || (quarry != null && quarry.takeDirty()) || (greenhouse != null && greenhouse.takeDirty()) || (pen != null && pen.takeDirty()) || productSync) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
        sentCharge = chargeLevel();
        if (ticks % 20 == 0) setChanged();
        if (ticks % 10 == 0 && comparator() != lastComparator) {
            lastComparator = comparator();
            BlockPos dp = machine.port("data") == null ? null : portPos(machine.port("data"));
            if (dp != null) level.updateNeighbourForOutputSignal(dp, level.getBlockState(dp).getBlock());
        }
    }

    private int lastComparator;

    public int comparator() {
        FluidTank t = machine.isStorageTank() ? tanks.get("fluid_in") : null;
        long v = battery != null ? energy.getEnergyStored() : t != null ? t.getFluidAmount() : -1;
        long cap = battery != null ? energy.getMaxEnergyStored() : t != null ? t.getCapacity() : 1;
        if (v < 0) return running ? 15 : 0;
        return v == 0 ? 0 : (int) Math.min(15, 1 + v * 14 / Math.max(1, cap));
    }

    private final com.sqc.nuclearsq.module.MachineModules modules = new com.sqc.nuclearsq.module.MachineModules();

    private void scanModules() {
        if (!formed || formedRot < 0) {
            crafter.setModules(com.sqc.nuclearsq.module.ModuleBonus.NONE);
            return;
        }
        crafter.setModules(modules.scan(level, structure().world(worldPosition, formedRot, 0, 0, 0),
                structure().world(worldPosition, formedRot, machine.w - 1, machine.h - 1, machine.d - 1), getBlockState().getBlock().getName()));
    }

    private int work() {
        return switch (machine) {
            case COOLING_TOWER_LARGE, COOLING_TOWER_XL -> {
                BigMachine.Port in = machine.port("coolant_in");
                int n = convert("coolant_in", in.rate(), "coolant_out", ModFluids.COOLANT.source.get(), 1, 1, null, null);
                evaporated += n * machine.extra("evaporation_mb_t");
                int lost = evaporated / Math.max(1, in.rate());
                evaporated -= lost * in.rate();
                if (lost > 0) tanks.get("coolant_out").drain(lost, IFluidHandler.FluidAction.EXECUTE);
                if (n > 0 && ticks % 8 == 0 && level instanceof net.minecraft.server.level.ServerLevel sl) plume(sl, Math.min(1.0, n / (double) Math.max(1, in.rate())));
                yield n;
            }
            case VENT_STACK -> {
                int n = vented;
                vented = 0;
                if (n > 0 && ticks % 4 == 0 && level instanceof net.minecraft.server.level.ServerLevel sl) plume(sl, Math.min(1.0, n / (double) VENT_FULL_PLUME));
                yield n;
            }
            case RELIEF_TANK -> reliefTank();
            case HIGH_PRESSURE_INJECTION -> {
                checkLowPressure();
                powered = emergencyActive() && usePower();
                yield powered ? convert("primary_in", rate("primary_in"), "primary_out", ModFluids.PRIMARY_WATER.source.get(),
                        1, 1, null, null) : 0;
            }
            case PRESSURIZER -> pressurizer();
            case STEAM_SEPARATOR, STEAM_DRYER -> {
                if (tanks.get("wet_steam_in") != null && tanks.get("wet_steam_in").getFluid().is(ModFluids.STEAM.source.get())) {
                    yield convert("wet_steam_in", rate("wet_steam_in"), "steam_out", ModFluids.STEAM.source.get(), 1, 1, null, null);
                }
                boolean dirty = tanks.get("wet_steam_in") != null && tanks.get("wet_steam_in").getFluid().is(ModFluids.CONTAMINATED_STEAM.source.get());
                yield convert("wet_steam_in", rate("wet_steam_in"), "steam_out", (dirty ? ModFluids.CONTAMINATED_STEAM : ModFluids.STEAM).source.get(),
                        rate("steam_out"), rate("wet_steam_in"), "water_out", Fluids.WATER);
            }
            case STEAM_GENERATOR -> leakSteam(steamGenerator());
            case FAST_BREEDER -> {
                powered = usePower();
                if (!powered) yield 0;
                yield breeder.tick(level, worldPosition, items, tanks.get("sodium_in"), tanks.get("feedwater_in"), tanks.get("wet_steam_out"),
                        rate("wet_steam_out"), ticks % 20 == 0);
            }
            case CONTROL_ROD_DRIVE -> controlRods();
            case EMERGENCY_COOLING -> {
                checkLowPressure();
                powered = emergencyActive() && usePower();
                FluidTank boric = tanks.get("boric_in");
                if (powered && (manual || triggered()) && (boronStock > 0 || boric != null && boric.getFluidAmount() >= BORON_DOSE_MB) && ticks % 40 == 0) {
                    BigMachineBlockEntity r = reactor(q -> true);
                    if (r != null && r.core != null && r.core.chem().dose()) {
                        if (boronStock > 0) boronStock--;
                        else boric.drain(BORON_DOSE_MB, IFluidHandler.FluidAction.EXECUTE);
                        setChanged();
                    }
                }
                yield powered && !loopFull() ? convert("water_in", rate("water_in"), "primary_out", ModFluids.PRIMARY_WATER.source.get(),
                        rate("primary_out"), rate("water_in"), null, null) : 0;
            }
            case CONTAINMENT -> containment();
            case HEAVY_ASSEMBLER, REACTOR_ASSEMBLER, COMPUTE_ASSEMBLER, REPROCESSING_PLANT, ORE_MILL, ENRICHMENT_CENTRIFUGE, ISOTOPE_CENTRIFUGE, COAL_GENERATOR, SPENT_FUEL_RACK, SPENT_FUEL_RACK_LARGE,
                 PARTICLE_ASSEMBLER, SMALL_PARTS_ASSEMBLER, MICRO_ASSEMBLER, CLEAN_ROOM, EQUIPMENT_ASSEMBLER, WEAPONS_PROCESSING, LEACHING_PLANT, UF6_CONVERTER, PELLET_FACTORY, FOUNDRY, SLAG_CRUSHER, ACID_PLANT, BORIC_ACID_PLANT, ION_EXCHANGER, HEAVY_WATER_PLANT, POLYMER_PLANT, VITRIFICATION_PLANT, CHEMICAL_LAB, PLATE_MILL, HAMMER_MILL, KILN, BLAST_FURNACE, CNC_MILL, SOLDER_MACHINE, COMPOSTER, AMMONIA_PLANT, CHLOR_ALKALI, CHLORINATOR, ORE_SYNTHESIZER, CONCRETE_MIXER, ORE_WASHER, SAWMILL -> {
                int gas = !formed || !enabled ? 0 : machine == BigMachine.AMMONIA_PLANT ? ammoniaGases() : machine == BigMachine.CHLORINATOR ? chlorinatorGases() : 0;
                if (crafter != null && formed && ProductionTier.handles(machine) && --tierSync <= 0) {
                    tierSync = 40;
                    crafter.setTier(ProductionTier.stageOf(level, this));
                }
                int n = crafter == null ? 0 : crafter.tick(level, worldPosition, formed, enabled);
                if (machine == BigMachine.ION_EXCHANGER && crafter != null) {
                    int runs = crafter.takeRuns();
                    BigMachineBlockEntity r = runs > 0 ? reactor(q -> true) : null;
                    if (r != null && r.core != null) for (int i = 0; i < runs; i++) r.core.chem().exchange();
                }
                powered = crafter != null && crafter.status() != BigCrafter.NO_POWER || gas > 0;
                yield n + gas;
            }
            case EXO_STATION -> {
                powered = true;
                yield exo.tick() ? 1 : 0;
            }
            case CHARGING_STATION -> {
                powered = bays.tick();
                yield bays.rate();
            }
            case MAIN_COOLANT_PUMP, HIGH_PRESSURE_PUMP -> pump();
            case SOLAR_FIELD -> {
                if (ticks % 20 == 0) {
                    BlockPos sky = structure().world(worldPosition, Math.max(formedRot, 0), 2, 2, 2);
                    solarRate = Math.round(machine.extra("fe_per_tick_peak") * com.sqc.nuclearsq.power.SolarMath.factor(level, sky, true));
                }
                powered = true;
                if (energy != null && solarRate > 0) energy.add(solarRate);
                yield solarRate;
            }
            case WIND_TURBINE_SMALL, WIND_TURBINE_MEDIUM, WIND_TURBINE_LARGE -> {
                if (ticks % 20 == 0) windTick();
                powered = true;
                if (energy != null) {
                    energy.setStored(0);
                    if (windRate > 0) energy.add(windRate);
                }
                yield windRate;
            }
            case CONTROL_DESK -> {
                powered = usePower();
                if (desk != null && (powered ? desk.tick(level, this, level.registryAccess()) : desk.clear(level.registryAccess()))) syncDesk();
                yield powered ? 1 : 0;
            }
            case REHEATER -> convert("steam_in", rate("steam_in"), "steam_out", ModFluids.SUPERHEATED_STEAM.source.get(),
                    rate("steam_out"), rate("steam_in"), "water_out", Fluids.WATER);
            case FEEDWATER_HEATER -> feedwaterHeater();
            case STEAM_PURIFIER -> purifier();
            case CONDENSER -> condenser();
            case INTAKE_PUMP -> intake();
            case GROUNDWATER_PUMP -> groundwaterPump();
            case WATER_TREATMENT -> {
                mergeBigInlets();
                spreadFeedwater();
                if (!powered("water_in", "feedwater_out")) yield 0;
                int max = 4 * rate("water_in"), done = 0;
                for (String src : new String[] {"water_in_9", "water_in_10", "water_in"}) {
                    if (done < max) done += convert(src, max - done, "feedwater_out", ModFluids.FEEDWATER.source.get(), 1, 1, null, null);
                }
                yield done;
            }
            case FEEDWATER_PUMP -> feedwaterPump();
            case WASTE_REPOSITORY -> repository();
            case BATTERY_SMALL, BATTERY_MEDIUM, BATTERY_LARGE, BATTERY_HUGE -> {
                powered = true;
                yield batteryFlow;
            }
            case COMPONENT_ASSEMBLER, QUANTUM_COMPUTER -> {
                int n = assembler == null ? 0 : assembler.tick(level, this, formed, enabled);
                powered = assembler != null && assembler.status() != com.sqc.nuclearsq.storage.ComponentAssembler.NO_POWER;
                yield n;
            }
            case COMPUTE_CLUSTER -> {
                int n = cluster == null ? 0 : cluster.tick(this, formed, enabled);
                powered = n > 0;
                yield n;
            }
            case SERVER_RACK_SMALL, SERVER_RACK, SERVER_RACK_LARGE, PATTERN_RACK -> {
                powered = rack != null && rack.online();
                yield powered ? 1 : 0;
            }
            case SUBSTATION -> {
                powered = true;
                yield substation == null ? 0 : substation.tick(level, formed, enabled);
            }
            case FUSION_REACTOR -> fusionTick();
            case DEUTERIUM_SEPARATOR -> separator();
            case ELECTROLYZER, LARGE_ELECTROLYZER -> electrolysis();
            case AIR_SEPARATION -> airSeparation();
            case CHILLER -> powered("water_in", "chilled_out") ? convert("water_in", rate("chilled_out"), "chilled_out", ModFluids.CHILLED_WATER.source.get(), 1, 1, null, null) : 0;
            case OIL_DERRICK -> derrick();
            case QUARRY -> {
                int q = quarry == null ? 0 : quarry.tick(level, formed, enabled);
                powered = quarry == null || !"no_power".equals(quarry.state());
                yield q;
            }
            case FUEL_ASSEMBLY_PLANT, FUEL_DISASSEMBLY_PLANT -> {
                int n = plant == null || shafts.length == 0 ? 0 : plant.tick(level, rodBase(shafts[0]), shafts[0], this, energy, enabled);
                powered = plant != null && plant.status() != RodPlant.NO_POWER;
                yield n;
            }
            case GREENHOUSE_SMALL, GREENHOUSE_LARGE, GREENHOUSE_MINI -> {
                int n = greenhouse == null ? 0 : greenhouse.tick(level, formed, enabled);
                powered = greenhouse != null && !"no_power".equals(greenhouse.state());
                yield n;
            }
            case ANIMAL_PEN -> {
                int n = pen == null ? 0 : pen.tick(level, formed, enabled);
                powered = pen != null && !"no_power".equals(pen.state());
                yield n;
            }
            case DISTILLATION_COLUMN -> distill();
            case STEAM_REFORMER -> steamReformer();
            case RBMK, RBMK_MEDIUM, RBMK_LARGE -> {
                powered = true;
                if (rbmkDesk != null && formed && rbmk != null && level.getGameTime() - rbmkWatched <= 40) rbmkDesk.tick(this, this);
                yield rbmk == null || !(level instanceof net.minecraft.server.level.ServerLevel sl) ? 0
                        : rbmk.tick(sl, this::rbmkCell, tanks, Math.max(1, machine.extra("fe_per_channel")), ventStack());
            }
            case RBMK_ASSEMBLY_PLANT, RBMK_DISASSEMBLY_PLANT, RBMK_POOL, RBMK_POOL_MEDIUM, RBMK_POOL_LARGE -> {
                int n = rbmkPlant == null ? 0 : rbmkPlant.tick(level, this, energy, enabled, tanks);
                powered = rbmkPlant != null && rbmkPlant.status() != RbmkPlant.NO_POWER;
                if (machine.isRbmkPool() && ticks % 20 == 0 && level != null) {
                    byte[] v = rbmkPlant.poolView();
                    if (!java.util.Arrays.equals(v, poolView)) {
                        poolView = v;
                        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
                    }
                }
                yield n;
            }
            case RBMK_CORE_MAP_PANEL, RBMK_ROD_DESK, RBMK_MAIN_DESK, RBMK_GAUGE_PANEL, RBMK_RECORDER_PANEL, RBMK_ALARM_PANEL, RBMK_PUMP_DESK, RBMK_AUX_DESK, RBMK_SCREEN_DESK, RBMK_MONITOR_1, RBMK_MONITOR_2 -> {
                powered = true;
                if (ticks % 20 == 0) rbmkConsoleScan();
                RbmkDesk hd = rbmkPanelDesk();
                int v = hd == null ? -1 : hd.version();
                if (v != rbmkDeskSeen) {
                    rbmkDeskSeen = v;
                    rbmkViewDirty = true;
                }
                yield rbmkLink != null ? 1 : 0;
            }
            case CRACKER -> cracker();
            case FUEL_CELL -> fuelCell();
            case GAS_GENERATOR -> gasGenerator();
            case EMERGENCY_DIESEL -> emergencyDiesel();
            case HYDROTREATER -> hydrotreater();
            case STORAGE_TANK_SMALL, STORAGE_TANK_LARGE, STORAGE_TANK_HUGE -> {
                powered = true;
                yield 0;
            }
            case DECON_DOCK -> {
                powered = true;
                yield dock == null ? 0 : dock.tick(level, formedRot, enabled);
            }
            case SHAFT_GENERATOR -> {
                int n = shaftIn;
                shaftIn = 0;
                powered = true;
                yield n;
            }
        };
    }

    private int fusionTick() {
        if (fusion == null || !(level instanceof net.minecraft.server.level.ServerLevel sl)) return 0;
        BigMachine.Port sig = machine.port("control_signal");
        BlockPos sp = sig == null ? null : portPos(sig);
        signalIn = sp == null ? 0 : level.getBestNeighborSignal(sp);
        int n = fusion.tick(sl, worldPosition, tanks, energy, items, enabled, signalIn);
        powered = !"no_power".equals(fusion.reason());
        signalOut = fusion.signalOut();
        setSignal("plasma_signal", signalOut);
        return n;
    }

    private com.sqc.nuclearsq.oil.OilWellBlockEntity well;
    private int sulfurAcc;

    private int derrick() {
        FluidTank out = tanks.get("crude_out");
        if (out == null) return 0;
        if (ticks % 20 == 1 || level.getGameTime() < 40) {
            well = null;
            for (int x = 0; formedRot >= 0 && well == null && x < machine.w; x++) {
                for (int z = 0; well == null && z < machine.d; z++) {
                    if (level.getBlockEntity(structure().world(worldPosition, formedRot, x, -1, z)) instanceof com.sqc.nuclearsq.oil.OilWellBlockEntity be) well = be;
                }
            }
        }
        int want = Math.min(machine.extra("pump_mb_t"), out.getSpace());
        if (well == null || well.isRemoved() || want <= 0) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        int n = well.drain(level, want, false);
        if (n > 0) out.fill(new FluidStack(ModFluids.CRUDE_OIL.source.get(), n), IFluidHandler.FluidAction.EXECUTE);
        return n;
    }

    private int distill() {
        FluidTank in = tanks.get("crude_in"), na = tanks.get("naphtha_out"), di = tanks.get("diesel_out"), ta = tanks.get("tar_out"), ga = tanks.get("gas_out");
        int n = machine.extra("crude_mb_t"), a = n * machine.extra("naphtha_pm") / 1000, b = n * machine.extra("diesel_pm") / 1000, c = n * machine.extra("tar_pm") / 1000;
        int g = ga == null ? 0 : n * machine.extra("gas_pm") / 1000;
        boolean sulfur = sulfurAcc + n >= machine.extra("crude_per_sulfur");
        ItemStack s = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.sqc.nuclearsq.NuclearSQ.MODID, "sulfur_dust_sqc")));
        if (in == null || na == null || di == null || ta == null || items == null || in.getFluidAmount() < n || na.getSpace() < a || di.getSpace() < b
                || ta.getSpace() < c || ga != null && ga.getSpace() < g || sulfur && !net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(items, s, true).isEmpty()) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        in.drain(n, IFluidHandler.FluidAction.EXECUTE);
        na.fill(new FluidStack(ModFluids.NAPHTHA.source.get(), a), IFluidHandler.FluidAction.EXECUTE);
        di.fill(new FluidStack(ModFluids.DIESEL.source.get(), b), IFluidHandler.FluidAction.EXECUTE);
        ta.fill(new FluidStack(ModFluids.TAR.source.get(), c), IFluidHandler.FluidAction.EXECUTE);
        if (g > 0) ga.fill(new FluidStack(ModFluids.NATURAL_GAS.source.get(), g), IFluidHandler.FluidAction.EXECUTE);
        sulfurAcc += n;
        if (sulfur) {
            net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(items, s, false);
            sulfurAcc -= machine.extra("crude_per_sulfur");
        }
        return n;
    }

    private int cracker() {
        int n = machine.extra("naphtha_mb_t"), h2n = machine.extra("h2_mb_t");
        FluidTank in = tanks.get("naphtha_in"), out = tanks.get("ethylene_out"), h2 = tanks.get("hydrogen_in");
        boolean boost = h2 != null && h2n > 0 && h2.getFluidAmount() >= h2n;
        int pm = machine.extra(boost ? "ethylene_h2_pm" : "ethylene_pm");
        if (in == null || out == null || in.getFluidAmount() < n || out.getSpace() < n * pm / 1000) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        int done = powered ? convert("naphtha_in", n, "ethylene_out", ModFluids.ETHYLENE.source.get(), pm, 1000, null, null) : 0;
        if (done > 0 && boost) h2.drain(h2n, IFluidHandler.FluidAction.EXECUTE);
        return done;
    }

    private int separator() {
        FluidTank water = tanks.get("water_in"), deut = tanks.get("deuterium_out");
        if (water == null || deut == null) return 0;
        int ratio = Math.max(1, machine.extra("water_ratio")), outCmb = machine.extra("out_cmb_t");
        if (water.getFluid().is(ModFluids.HEAVY_WATER.source.get())) ratio = Math.max(1, ratio / Math.max(1, machine.extra("heavy_factor")));
        int need = ratio * outCmb / 100;
        if (water.getFluidAmount() < need || deut.getSpace() < 3) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        water.drain(need, IFluidHandler.FluidAction.EXECUTE);
        sepAcc += outCmb;
        int mb = sepAcc / 100;
        if (mb > 0) {
            deut.fill(new FluidStack(ModFluids.DEUTERIUM.source.get(), mb), IFluidHandler.FluidAction.EXECUTE);
            sepAcc -= mb * 100;
        }
        return need;
    }

    private int fuelCell() {
        FluidTank h2 = tanks.get("hydrogen_in"), o2 = tanks.get("oxygen_in");
        int mb = machine.extra("h2_mb_t");
        boolean run = energy != null && h2 != null && o2 != null && h2.getFluidAmount() >= mb && o2.getFluidAmount() >= mb / 2;
        powered = true;
        if (energy == null) return 0;
        energy.setStored(0);
        if (!run) return 0;
        h2.drain(mb, IFluidHandler.FluidAction.EXECUTE);
        o2.drain(mb / 2, IFluidHandler.FluidAction.EXECUTE);
        energy.add(machine.extra("fe_per_tick"));
        return mb;
    }

    private int gasGenerator() {
        FluidTank gas = tanks.get("ethylene_in");
        int mb = machine.extra("ethylene_mb_t");
        powered = true;
        if (energy == null) return 0;
        energy.setStored(0);
        if (gas == null || gas.getFluidAmount() < mb) return 0;
        gas.drain(mb, IFluidHandler.FluidAction.EXECUTE);
        energy.add(machine.extra("fe_per_tick"));
        return mb;
    }

    private int dieselMode = 1, dieselOn = -1, dieselOff = -1, dieselRamp, dieselBat = -1;
    private boolean dieselRun;

    public int dieselMode() { return dieselMode; }
    public int dieselOn() { return dieselOn < 0 ? machine.extra("auto_on_pct") : dieselOn; }
    public int dieselOff() { return dieselOff < 0 ? machine.extra("auto_off_pct") : dieselOff; }

    public int dieselRampPct() {
        return 100 * dieselRamp / Math.max(1, machine.extra("ramp_t"));
    }

    public void setDiesel(int which, int v) {
        if (machine != BigMachine.EMERGENCY_DIESEL) return;
        int on = dieselOn(), off = dieselOff();
        switch (which) {
            case 0 -> dieselMode = Mth.clamp(v, 0, 2);
            case 1 -> {
                on = Mth.clamp(v, 0, 95);
                if (off <= on) off = on + 5;
            }
            case 2 -> {
                off = Mth.clamp(v, 5, 100);
                if (on >= off) on = off - 5;
            }
            default -> { return; }
        }
        dieselOn = on;
        dieselOff = off;
        setChanged();
    }

    private int batteryPct() {
        BigMachine.Port p = machine.port("energy_out");
        BlockPos pos = p == null ? null : portPos(p);
        if (pos == null) return -1;
        long e = 0, max = 0;
        for (Direction dir : Direction.values()) {
            BlockPos n = pos.relative(dir);
            BlockEntity nb = level.getBlockEntity(n);
            IEnergyStorage s = null;
            if (nb instanceof BigPortBlockEntity pb) {
                BigMachineBlockEntity c = pb.findController();
                if (c != null && c != this && c.battery() != null) s = c.battery().store();
            } else if (nb instanceof com.sqc.nuclearsq.transport.ConduitBlockEntity c && c.toBattery()) {
                s = c.target();
            }
            if (s == null || s.getMaxEnergyStored() <= 0) continue;
            e += s.getEnergyStored();
            max += s.getMaxEnergyStored();
        }
        return max <= 0 ? -1 : (int) (e * 100 / max);
    }

    private int emergencyDiesel() {
        FluidTank fuel = tanks.get("diesel_in");
        powered = true;
        if (energy == null) return 0;
        energy.setStored(0);
        if (ticks % 20 == 0) dieselBat = batteryPct();
        if (dieselMode == 0) dieselRun = false;
        else if (dieselMode == 2) dieselRun = true;
        else if (dieselBat < 0) dieselRun = false;
        else if (dieselBat < dieselOn()) dieselRun = true;
        else if (dieselBat >= dieselOff()) dieselRun = false;
        boolean refined = fuel != null && fuel.getFluid().is(ModFluids.REFINED_DIESEL.source.get());
        int mb = machine.extra(refined ? "refined_mb_t" : "raw_mb_t"), ramp = Math.max(1, machine.extra("ramp_t"));
        if (!dieselRun || fuel == null || fuel.getFluidAmount() < mb) {
            dieselRamp = Math.max(0, dieselRamp - 2);
            return 0;
        }
        fuel.drain(mb, IFluidHandler.FluidAction.EXECUTE);
        if (dieselRamp < ramp) dieselRamp++;
        energy.add((int) ((long) machine.extra("fe_per_tick") * dieselRamp / ramp));
        return mb;
    }

    private String dieselState() {
        FluidTank fuel = tanks.get("diesel_in");
        boolean refined = fuel != null && fuel.getFluid().is(ModFluids.REFINED_DIESEL.source.get());
        if (dieselMode == 0) return "off";
        if (dieselMode == 1 && dieselBat < 0) return "no_battery";
        if (!dieselRun) return "standby";
        if (fuel == null || fuel.getFluidAmount() < machine.extra(refined ? "refined_mb_t" : "raw_mb_t")) return "no_fuel";
        return dieselRamp < machine.extra("ramp_t") ? "starting" : "running";
    }

    private int hydrotreater() {
        FluidTank in = tanks.get("diesel_in"), h2 = tanks.get("hydrogen_in"), out = tanks.get("refined_diesel_out");
        int n = machine.extra("diesel_mb_t"), h = machine.extra("h2_mb_t"), o = machine.extra("refined_mb_t");
        boolean sulfur = sulfurAcc + n >= machine.extra("diesel_per_sulfur");
        ItemStack s = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.sqc.nuclearsq.NuclearSQ.MODID, "sulfur_dust_sqc")));
        if (in == null || h2 == null || out == null || items == null || in.getFluidAmount() < n || h2.getFluidAmount() < h || out.getSpace() < o
                || sulfur && !net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(items, s, true).isEmpty()) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        in.drain(n, IFluidHandler.FluidAction.EXECUTE);
        h2.drain(h, IFluidHandler.FluidAction.EXECUTE);
        out.fill(new FluidStack(ModFluids.REFINED_DIESEL.source.get(), o), IFluidHandler.FluidAction.EXECUTE);
        sulfurAcc += n;
        if (sulfur) {
            net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(items, s, false);
            sulfurAcc -= machine.extra("diesel_per_sulfur");
        }
        return o;
    }

    private int electrolysis() {
        FluidTank water = tanks.get("water_in"), h2 = tanks.get("hydrogen_out"), o2 = tanks.get("oxygen_out");
        if (water == null || h2 == null || o2 == null) return 0;
        int h2Cmb = Math.max(1, machine.extra("h2_cmb_t"));
        int need = Math.max(1, (h2Cmb + 99) / 100);
        if (water.getFluidAmount() < need || h2.getSpace() < Math.max(4, need + 1) || o2.getSpace() < Math.max(2, need / 2 + 1)) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        elecAcc += h2Cmb;
        int mb = elecAcc / 100;
        if (mb > 0) {
            water.drain(mb, IFluidHandler.FluidAction.EXECUTE);
            h2.fill(new FluidStack(ModFluids.HYDROGEN.source.get(), mb), IFluidHandler.FluidAction.EXECUTE);
            o2Acc += mb;
            if (o2Acc >= 2) o2.fill(new FluidStack(ModFluids.OXYGEN.source.get(), o2Acc / 2), IFluidHandler.FluidAction.EXECUTE);
            o2Acc %= 2;
            elecAcc -= mb * 100;
        }
        return need;
    }

    private int steamReformer() {
        FluidTank gas = tanks.get("gas_in"), steam = tanks.get("steam_in"), h2 = tanks.get("hydrogen_out");
        if (gas == null || steam == null || h2 == null) return 0;
        int g = machine.extra("gas_mb_t"), s = machine.extra("steam_mb_t"), h = machine.extra("h2_mb_t");
        if (gas.getFluidAmount() < g || steam.getFluidAmount() < s || h2.getSpace() < h) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        gas.drain(g, IFluidHandler.FluidAction.EXECUTE);
        steam.drain(s, IFluidHandler.FluidAction.EXECUTE);
        h2.fill(new FluidStack(ModFluids.HYDROGEN.source.get(), h), IFluidHandler.FluidAction.EXECUTE);
        return h;
    }

    private int airSeparation() {
        FluidTank n2 = tanks.get("nitrogen_out"), o2 = tanks.get("oxygen_out"), ar = tanks.get("argon_out");
        if (n2 == null || o2 == null || ar == null) return 0;
        int n = machine.extra("n2_mb"), o = machine.extra("o2_mb"), a = machine.extra("ar_mb");
        if (n2.getSpace() < n && o2.getSpace() < o && ar.getSpace() < a) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        if (++airAcc >= Math.max(1, machine.extra("cycle_t"))) {
            airAcc = 0;
            if (n > 0) n2.fill(new FluidStack(ModFluids.NITROGEN.source.get(), n), IFluidHandler.FluidAction.EXECUTE);
            if (o > 0) o2.fill(new FluidStack(ModFluids.OXYGEN.source.get(), o), IFluidHandler.FluidAction.EXECUTE);
            if (a > 0) ar.fill(new FluidStack(ModFluids.ARGON.source.get(), a), IFluidHandler.FluidAction.EXECUTE);
        }
        return 1;
    }

    private int chlorinatorGases() {
        FluidTank cl = tanks.get("chlorine_in"), h2 = tanks.get("hydrogen_in"), hcl = tanks.get("hcl_out"), eth = tanks.get("ethylene_in");
        if (cl == null || h2 == null || hcl == null || eth == null || energy == null || crafter == null) return 0;
        int hc = machine.extra("hcl_cl2"), hh = machine.extra("hcl_h2"), ho = machine.extra("hcl_out");
        int pe = machine.extra("pvc_ethylene"), pc = machine.extra("pvc_cl2"), pn = machine.extra("pvc_items");
        ItemStack pvc = new ItemStack(com.sqc.nuclearsq.registry.ResourceRegistry.ITEM_MAP.get("pvc_sqc").get(), pn);
        boolean acid = h2.getFluidAmount() >= hh && cl.getFluidAmount() >= hc && hcl.getSpace() >= ho;
        boolean poly = eth.getFluidAmount() >= pe && cl.getFluidAmount() >= pc && pn > 0 && crafter.outputFits(pvc);
        if (!acid && !poly || !usePower()) return 0;
        int cycle = Math.max(1, machine.extra("cycle_t"));
        if (acid && ++hclAcc >= cycle) {
            hclAcc = 0;
            h2.drain(hh, IFluidHandler.FluidAction.EXECUTE);
            cl.drain(hc, IFluidHandler.FluidAction.EXECUTE);
            hcl.fill(new FluidStack(ModFluids.HYDROCHLORIC_ACID.source.get(), ho), IFluidHandler.FluidAction.EXECUTE);
        }
        if (poly && cl.getFluidAmount() >= pc && ++pvcAcc >= cycle) {
            pvcAcc = 0;
            eth.drain(pe, IFluidHandler.FluidAction.EXECUTE);
            cl.drain(pc, IFluidHandler.FluidAction.EXECUTE);
            crafter.addOutput(pvc);
        }
        return 1;
    }

    private int ammoniaGases() {
        FluidTank h2 = tanks.get("hydrogen_in"), n2 = tanks.get("nitrogen_in"), nh3 = tanks.get("ammonia_out"),
                o2 = tanks.get("oxygen_in"), hno3 = tanks.get("nitric_out");
        if (h2 == null || n2 == null || nh3 == null || o2 == null || hno3 == null || energy == null) return 0;
        int sh = machine.extra("synth_h2"), sn = machine.extra("synth_n2"), sa = machine.extra("synth_nh3");
        int oa = machine.extra("ostwald_nh3"), oo = machine.extra("ostwald_o2"), on = machine.extra("ostwald_hno3");
        boolean synth = h2.getFluidAmount() >= sh && n2.getFluidAmount() >= sn && nh3.getSpace() >= sa;
        boolean ostwald = nh3.getFluidAmount() >= oa && o2.getFluidAmount() >= oo && hno3.getSpace() >= on;
        if (!synth && !ostwald || !usePower()) return 0;
        int cycle = Math.max(1, machine.extra("cycle_t"));
        if (synth && ++synthAcc >= cycle) {
            synthAcc = 0;
            h2.drain(sh, IFluidHandler.FluidAction.EXECUTE);
            n2.drain(sn, IFluidHandler.FluidAction.EXECUTE);
            nh3.fill(new FluidStack(ModFluids.AMMONIA.source.get(), sa), IFluidHandler.FluidAction.EXECUTE);
        }
        if (ostwald && ++ostwaldAcc >= cycle) {
            ostwaldAcc = 0;
            nh3.drain(oa, IFluidHandler.FluidAction.EXECUTE);
            o2.drain(oo, IFluidHandler.FluidAction.EXECUTE);
            hno3.fill(new FluidStack(ModFluids.NITRIC_ACID.source.get(), on), IFluidHandler.FluidAction.EXECUTE);
        }
        return 1;
    }

    @Nullable
    private String rankMark() {
        return switch (machine) {
            case OIL_DERRICK -> lastMb > 0 ? "rank:oil" : null;
            case FUSION_REACTOR -> fusion != null && fusion.phase() == FusionCore.PLASMA ? "rank:fusion" : null;
            case WASTE_REPOSITORY -> disposed > 0 ? "rank:waste" : null;
            case FAST_BREEDER -> items != null && ticks % 20 == 0 && BreederCore.bredCount(items) > 0 ? "rank:breeder" : null;
            case CLEAN_ROOM -> crafter != null && crafter.takeRuns() > 0 ? "rank:chip" : null;
            case SERVER_RACK_SMALL, SERVER_RACK, SERVER_RACK_LARGE -> rack != null && ticks % 20 == 0
                    && rack.space().used() >= com.sqc.nuclearsq.progression.Titles.DATA_HOARDER_ITEMS ? "rank:storage" : null;
            default -> null;
        };
    }

    private int repository() {
        if (items == null) return 0;
        int slot = -1;
        for (int i = 0; i < items.getSlots() && slot < 0; i++) if (!items.getStackInSlot(i).isEmpty()) slot = i;
        if (slot < 0) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        if (ticks % 20 == 0) {
            int n = items.extractItem(slot, REPOSITORY_BATCH, false).getCount();
            disposed += n;
            setChanged();
        }
        return 1;
    }

    public static final int REPOSITORY_BATCH = 4;

    private boolean emergencyActive() {
        return manual || machine == BigMachine.EMERGENCY_COOLING || triggered();
    }

    private boolean triggered() {
        return lowPressure || level.hasNeighborSignal(worldPosition);
    }

    private boolean lowPressure;

    private void checkLowPressure() {
        if (ticks % 20 != 0) return;
        BigMachineBlockEntity r = reactor(q -> true);
        float p = r == null ? -1 : r.primaryPressure();
        lowPressure = p >= 0 && p < PRESSURE_LOW;
    }

    public boolean lowPressureStart() { return lowPressure; }

    private boolean loopFull() {
        BigMachineBlockEntity r = reactor(q -> true);
        if (r == null) return false;
        for (String n : new String[] {"primary_cold_in", "primary_hot_out"}) {
            FluidTank t = r.tanks.get(n);
            if (t != null && t.getFluidAmount() * 4 >= t.getCapacity() * 3) return true;
        }
        return false;
    }

    private int rate(String port) {
        BigMachine.Port p = machine.port(port);
        return p == null ? 0 : rate(p);
    }

    private int rate(BigMachine.Port p) { return p.rate() << flow; }

    private int use() { return machine.energy.use() << flow; }

    private int flow;

    @Override
    public int flow() { return flow; }

    @Override
    public boolean takesFlow() { return machine.takesFlow(); }

    @Override
    public boolean mayUpgrade(net.minecraft.server.level.ServerPlayer player) {
        return access.can(player, owner, com.sqc.nuclearsq.machine.MachineAccess.USE);
    }

    @Override
    public void setFlow(int n) {
        if (!takesFlow()) return;
        flow = Mth.clamp(n, 0, FlowUpgradeItem.MAX);
        for (BigMachine.Port p : machine.ports) {
            FluidTank t = tanks.get(p.name());
            if (t == null) continue;
            t.setCapacity(p.tank() << flow);
            if (t.getFluidAmount() > t.getCapacity()) t.setFluid(t.getFluid().copyWithAmount(t.getCapacity()));
        }
        if (energy != null) energy.resize(machine.energy.capacity() << flow, machine.energy.maxReceive() << flow);
        setChanged();
    }

    private boolean usePower() {
        if (energy == null) return true;
        int use = use();
        if (energy.getEnergyStored() < use) return false;
        energy.drain(use);
        return true;
    }

    private int convert(String in, int max, String out1, Fluid f1, int a, int b, @Nullable String out2, @Nullable Fluid f2) {
        FluidTank tin = tanks.get(in), t1 = tanks.get(out1), t2 = out2 == null ? null : tanks.get(out2);
        if (tin == null || t1 == null || b <= 0) return 0;
        int n = Math.min(max, tin.getFluidAmount());
        if (a > 0) n = (int) Math.min(n, (long) t1.getSpace() * b / a);
        while (n > 0 && t2 != null && n - n * a / b > t2.getSpace()) n--;
        if (n <= 0) return 0;
        int o1 = n * a / b, o2 = n - o1;
        if (o1 > 0 && t1.fill(new FluidStack(f1, o1), IFluidHandler.FluidAction.SIMULATE) < o1) return 0;
        if (t2 != null && o2 > 0 && t2.fill(new FluidStack(f2, o2), IFluidHandler.FluidAction.SIMULATE) < o2) return 0;
        tin.drain(n, IFluidHandler.FluidAction.EXECUTE);
        if (o1 > 0) t1.fill(new FluidStack(f1, o1), IFluidHandler.FluidAction.EXECUTE);
        if (t2 != null && o2 > 0) t2.fill(new FluidStack(f2, o2), IFluidHandler.FluidAction.EXECUTE);
        return n;
    }

    private BlockPos center() {
        return structure().world(worldPosition, Math.max(formedRot, 0), machine.w / 2, machine.h / 2, machine.d / 2);
    }

    @Nullable
    private BigMachineBlockEntity reactor(Predicate<BlockPos> where) {
        java.util.List<BigMachineBlockEntity> l = reactors(where);
        return l.isEmpty() ? null : l.get(0);
    }

    private java.util.List<BigMachineBlockEntity> loopDrives = java.util.List.of();
    private long loopScan = -LOOP_SCAN_TICKS;

    private java.util.List<BigMachineBlockEntity> reactors(Predicate<BlockPos> where) {
        if (level == null || level.isClientSide) return java.util.List.of();
        long now = level.getGameTime();
        if (now - loopScan >= (loopDrives.isEmpty() ? LOOP_RETRY_TICKS : LOOP_SCAN_TICKS) || now < loopScan) {
            loopScan = now;
            loopDrives = PrimaryPipes.drives(level, this);
        }
        java.util.List<BigMachineBlockEntity> l = new java.util.ArrayList<>();
        for (BigMachineBlockEntity d : loopDrives) if (!d.isRemoved() && d.level == level && d.formed && where.test(BlockPos.containing(d.coreCenter()))) l.add(d);
        return l;
    }

    public static final int LOOP_SCAN_TICKS = 20, LOOP_RETRY_TICKS = 5;
    public static final int LINK_NONE = 0, LINK_OK = 1, LINK_MISSING = 2;
    private final Map<String, int[]> portFlows = new HashMap<>();

    private FluidStack took(String port, FluidStack s, IFluidHandler.FluidAction a) {
        if (a.execute()) moved(port, s.getAmount());
        return s;
    }

    private void moved(String port, int n) {
        if (n > 0 && machine.showsFlow()) portFlows.computeIfAbsent(port, k -> new int[3])[0] += n;
    }

    private void flowTick() {
        for (BigMachine.Port p : machine.ports) {
            int[] f = portFlows.computeIfAbsent(p.name(), k -> new int[3]);
            f[1] = f[0] / 20;
            f[0] = 0;
            f[2] = link(p);
        }
    }

    public int portFlow(String port) {
        int[] f = portFlows.get(port);
        return f == null ? 0 : f[1];
    }

    public int portLink(String port) {
        int[] f = portFlows.get(port);
        return f == null ? LINK_NONE : f[2];
    }

    private int link(BigMachine.Port p) {
        if (!formed || !p.kind().isFluid() && p.kind() != BigPortKind.ENERGY) return LINK_NONE;
        BlockPos pos = portPos(p);
        if (pos == null) return LINK_MISSING;
        for (Direction d : Direction.values()) {
            BlockPos n = pos.relative(d);
            if (!level.isLoaded(n)) continue;
            BlockEntity be = level.getBlockEntity(n);
            if (p.kind() == BigPortKind.BIG_WATER) {
                if (be instanceof com.sqc.nuclearsq.transport.BigPipeBlockEntity b && b.getBlockState().getValue(com.sqc.nuclearsq.transport.BigPipeBlock.AXIS) == d.getAxis()
                        || be instanceof BigPortBlockEntity o && o.kind() == BigPortKind.BIG_WATER && o.findController() != null && o.findController() != this) return LINK_OK;
                continue;
            }
            if (be instanceof BigPortBlockEntity || be instanceof BigMachineBlockEntity) continue;
            if (be instanceof com.sqc.nuclearsq.transport.ConduitBlockEntity c && c.side(d.getOpposite()) == com.sqc.nuclearsq.transport.ConduitSide.NONE) continue;
            if (p.kind() == BigPortKind.ENERGY ? level.getCapability(Capabilities.EnergyStorage.BLOCK, n, d.getOpposite()) != null
                    : level.getCapability(Capabilities.FluidHandler.BLOCK, n, d.getOpposite()) != null) return LINK_OK;
        }
        return LINK_MISSING;
    }

    private boolean missingLink() {
        if (!machine.isReactorLoop() || machine == BigMachine.CONTAINMENT) return false;
        for (BigMachine.Port p : machine.ports) if (portLink(p.name()) == LINK_MISSING) return true;
        return false;
    }

    private int missingMask() {
        int m = 0;
        for (int i = 0; i < Math.min(16, machine.ports.size()); i++) if (portLink(machine.ports.get(i).name()) == LINK_MISSING) m |= 1 << i;
        return m;
    }

    @Nullable
    public static BigMachineBlockEntity nearestDrive(net.minecraft.world.level.Level level, BlockPos origin, double range,
                                                     Predicate<BigMachineBlockEntity> filter) {
        BigMachineBlockEntity best = null;
        double bestD = range * range;
        net.minecraft.world.phys.Vec3 o = net.minecraft.world.phys.Vec3.atCenterOf(origin);
        for (BigMachineBlockEntity d : level.isClientSide ? CLIENT_DRIVES : DRIVES) {
            if (d.isRemoved() || d.level != level) continue;
            double dist = d.coreCenter().distanceToSqr(o);
            if (dist <= bestD && filter.test(d)) {
                bestD = dist;
                best = d;
            }
        }
        return best;
    }

    public int[] footprint() {
        int rot = Math.max(0, formedRot);
        BlockPos a = machine.structure.world(worldPosition, rot, 0, 0, 0);
        BlockPos b = machine.structure.world(worldPosition, rot, machine.w - 1, machine.h - 1, machine.d - 1);
        return new int[] {Math.min(a.getX(), b.getX()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()), Math.max(a.getZ(), b.getZ())};
    }

    public static java.util.List<BigMachineBlockEntity> racksIn(net.minecraft.world.level.Level level, int x0, int z0, int x1, int z1) {
        double mx = (x0 + x1 + 1) / 2.0, mz = (z0 + z1 + 1) / 2.0;
        java.util.List<BigMachineBlockEntity> out = new java.util.ArrayList<>();
        for (BigMachineBlockEntity r : level.isClientSide ? CLIENT_RACKS : RACKS) {
            if (r.isRemoved() || r.level != level || r.formedRot < 0) continue;
            int[] f = r.footprint();
            if (f[2] < x0 || f[0] > x1 || f[3] < z0 || f[1] > z1) continue;
            out.add(r);
        }
        out.sort(java.util.Comparator.comparingDouble(r -> {
            net.minecraft.world.phys.Vec3 c = r.coreCenter();
            return (c.x - mx) * (c.x - mx) + (c.z - mz) * (c.z - mz);
        }));
        return out;
    }

    public static void clearDrives(boolean client) {
        (client ? CLIENT_DRIVES : DRIVES).clear();
        (client ? CLIENT_RACKS : RACKS).clear();
        BAYS.clear();
        (client ? CLIENT_HULLS : HULLS).clear();
        if (!client) NO_MOBS.clear();
    }

    private boolean noMobs() {
        return machine == BigMachine.FUSION_REACTOR || machine == BigMachine.CONTAINMENT || machine.isGreenhouse();
    }

    private AABB machineBox() {
        return AABB.encapsulatingFullBlocks(structure().world(worldPosition, formedRot, 0, 0, 0),
                structure().world(worldPosition, formedRot, machine.w - 1, machine.h - 1, machine.d - 1));
    }

    private boolean holds(net.minecraft.world.phys.Vec3 pos) {
        AABB b = machineBox();
        return b.contains(pos) && (machine != BigMachine.CONTAINMENT || Math.hypot(pos.x - b.getCenter().x, pos.z - b.getCenter().z) < machine.w / 2.0);
    }

    public static boolean noMobsAt(net.minecraft.world.level.LevelAccessor level, net.minecraft.world.phys.Vec3 pos) {
        for (BigMachineBlockEntity f : NO_MOBS) if (f.level == level && f.formed && f.formedRot >= 0 && f.holds(pos)) return true;
        return false;
    }

    private AABB modelBox(double x0, double y0, double z0, double x1, double y1, double z1) {
        BlockPos o = structure().world(worldPosition, formedRot, machine.ax, machine.ay, machine.az);
        double cx = o.getX() + 0.5, cz = o.getZ() + 0.5;
        return switch (formedRot & 3) {
            case 1 -> new AABB(cx - z0 / 16, o.getY() + y0 / 16, cz + x0 / 16, cx - z1 / 16, o.getY() + y1 / 16, cz + x1 / 16);
            case 2 -> new AABB(cx - x0 / 16, o.getY() + y0 / 16, cz - z0 / 16, cx - x1 / 16, o.getY() + y1 / 16, cz - z1 / 16);
            case 3 -> new AABB(cx + z0 / 16, o.getY() + y0 / 16, cz - x0 / 16, cx + z1 / 16, o.getY() + y1 / 16, cz - x1 / 16);
            default -> new AABB(cx + x0 / 16, o.getY() + y0 / 16, cz + z0 / 16, cx + x1 / 16, o.getY() + y1 / 16, cz + z1 / 16);
        };
    }

    public AABB sawBox() {
        return modelBox(-14.75, 2, 6, 10.5, 44, 36);
    }

    private void sawHurt() {
        for (net.minecraft.world.entity.LivingEntity e : level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, sawBox()))
            e.hurt(com.sqc.nuclearsq.registry.ModDamageTypes.sawmill(level), 4f);
    }

    private void clearMobs() {
        for (net.minecraft.world.entity.Mob m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, machineBox(),
                e -> holds(e.position()) && !e.isPersistenceRequired() && !e.requiresCustomPersistence() && e.removeWhenFarAway(1024))) m.discard();
    }

    private void clearBats() {
        for (net.minecraft.world.entity.ambient.Bat b : level.getEntitiesOfClass(net.minecraft.world.entity.ambient.Bat.class, machineBox().inflate(8),
                e -> !e.isPersistenceRequired() && !e.requiresCustomPersistence())) b.discard();
    }

    public net.minecraft.world.phys.Vec3 coreCenter() {
        if (machine != BigMachine.CONTROL_ROD_DRIVE) return net.minecraft.world.phys.Vec3.atCenterOf(center());
        return net.minecraft.world.phys.Vec3.atBottomCenterOf(structure().world(worldPosition, Math.max(formedRot, 0), 2, machine.ay, 2))
                .add(0, 1 + com.sqc.nuclearsq.reactor.FuelRodHeadBlock.ROD_BLOCKS / 2.0, 0);
    }

    @Nullable
    public DriveCore core() { return core; }

    public int reactorPower() {
        return core == null || !formed || vesselDry ? 0 : core.power();
    }

    public void scram() {
        if (powered) setRodTarget(0);
    }

    private int pump() {
        java.util.List<BigMachineBlockEntity> rs = reactors(q -> true);
        noReactor = rs.isEmpty();
        FluidTank in = tanks.get("primary_in"), out = tanks.get("primary_out");
        if (in == null || out == null) return 0;
        powered = usePower();
        if (!powered) return 0;
        boolean dry = in.isEmpty();
        int n = Math.min(Math.min(rate("primary_in"), in.getFluidAmount()), out.getSpace());
        if (n > 0) {
            in.drain(n, IFluidHandler.FluidAction.EXECUTE);
            out.fill(new FluidStack(ModFluids.PRIMARY_WATER.source.get(), n), IFluidHandler.FluidAction.EXECUTE);
        }
        if (!dry) pumpDryTicks = 0;
        else if (rs.stream().anyMatch(r -> r.vesselWant > 0)) pumpDryTicks = Math.min(PUMP_DRY_TICKS, pumpDryTicks + 1);
        if (pumpDryTicks < PUMP_DRY_TICKS) for (BigMachineBlockEntity r : rs) r.addPrimaryFlow(rate("primary_in") / rs.size());
        if (n > 0 || rs.isEmpty()) return Math.max(0, n);
        return dry && out.isEmpty() ? 0 : rate("primary_in");
    }

    public static final int PUMP_DRY_TICKS = 200;
    private int pumpDryTicks;
    private long pumpTick = -1;
    private int pumpNow, pumpLast;

    public void addPrimaryFlow(int mb) {
        long t = level.getGameTime();
        if (t != pumpTick) {
            pumpLast = pumpTick == t - 1 ? pumpNow : 0;
            pumpTick = t;
            pumpNow = 0;
        }
        pumpNow += mb;
    }

    public int pumpFlow() {
        if (level == null) return 0;
        long t = level.getGameTime();
        if (pumpTick == t) return Math.max(pumpNow, pumpLast);
        return pumpTick == t - 1 ? pumpNow : 0;
    }

    private int steamGenerator() {
        FluidTank hot = tanks.get("primary_hot_in"), cold = tanks.get("primary_cold_out");
        FluidTank feed = tanks.get("feedwater_in"), steam = tanks.get("wet_steam_out");
        if (hot == null || cold == null || feed == null || steam == null) return 0;
        boolean pre = feed.getFluid().is(ModFluids.PREHEATED_FEEDWATER.source.get());
        int num = Math.round(STEAM_PER_PRIMARY * 200 * (pre ? 1f + PREHEAT_BONUS : 1f)), acc = (int) preheatAcc;
        int prim = Math.min(Math.min(rate("primary_hot_in"), hot.getFluidAmount()), cold.getSpace());
        BigMachineBlockEntity stack = steam.getSpace() < rate("wet_steam_out") ? ventStack() : null;
        int s = Math.min((prim * num + acc) / 200, Math.min(feed.getFluidAmount(), Math.min(steam.getSpace() + (stack == null ? 0 : stack.ventSpace()), rate("wet_steam_out"))));
        if (s <= 0) return 0;
        int used = Math.min(prim, Math.max(0, (s * 200 - acc + num - 1) / num));
        preheatAcc = Math.max(0, Math.min(199, acc + used * num - s * 200));
        FluidStack out = new FluidStack((tubeLeak ? ModFluids.CONTAMINATED_STEAM : ModFluids.WET_STEAM).source.get(), s);
        if (steam.fill(out, IFluidHandler.FluidAction.SIMULATE) < Math.min(s, steam.getSpace())) return 0;
        hot.drain(used, IFluidHandler.FluidAction.EXECUTE);
        cold.fill(new FluidStack(ModFluids.PRIMARY_WATER.source.get(), used), IFluidHandler.FluidAction.EXECUTE);
        feed.drain(s, IFluidHandler.FluidAction.EXECUTE);
        int rest = s - steam.fill(out, IFluidHandler.FluidAction.EXECUTE);
        if (rest > 0) stack.vent(rest);
        if (ticks % 20 == 0) wearTick();
        return s;
    }

    public static final int VENT_SCAN_TICKS = 40;
    private static final int VENT_FULL_PLUME = 16_000;
    private int vented;
    private long ventScan = -VENT_SCAN_TICKS;
    @Nullable
    private BigMachineBlockEntity ventStack;

    public int ventSpace() {
        if (machine != BigMachine.VENT_STACK || !formed || !enabled) return 0;
        int cap = 0;
        for (BigMachine.Port p : machine.ports) if (p.kind() == BigPortKind.WET_STEAM) cap += p.rate();
        return Math.max(0, cap - vented);
    }

    public int vent(int mb) {
        int n = Math.min(mb, ventSpace());
        vented += n;
        return n;
    }

    @Nullable
    public BigMachineBlockEntity ventStack() {
        if (level == null) return null;
        long now = level.getGameTime();
        if (now < ventScan || now - ventScan >= VENT_SCAN_TICKS || ventStack != null && ventStack.isRemoved()) {
            ventScan = now;
            ventStack = PrimaryPipes.ventStack(level, this);
        }
        return ventStack;
    }

    private int bands = -1;

    public int bands() { return bands; }

    public void previewBands(@Nullable net.minecraft.world.item.DyeColor color) { bands = color == null ? -1 : color.getId(); }

    public void setBands(@Nullable net.minecraft.world.item.DyeColor color) {
        previewBands(color);
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private boolean tubeLeak;
    private int wearSec;
    private static final double LEAK_CHANCE = 1.0 / 200_000;
    private static final int WEAR_STEP_SEC = 7200;
    public static final int WEAR_FULL_SEC = 72_000;

    private void wearTick() {
        if (wearSec < Integer.MAX_VALUE) wearSec++;
        if (tubeLeak) return;
        BigMachineBlockEntity r = reactor(q -> true);
        boolean stress = r != null && (r.primaryPressure() >= 100 || (r.core() != null && r.core().overheated()));
        if (stress || level.random.nextDouble() < LEAK_CHANCE * (1 + wearSec / (double) WEAR_STEP_SEC)) startTubeLeak();
    }

    public void startTubeLeak() {
        if (machine != BigMachine.STEAM_GENERATOR || tubeLeak) return;
        tubeLeak = true;
        setChanged();
    }

    public boolean tubeLeak() { return breeder != null ? breeder.leak() : tubeLeak; }

    private static final double LEAK_RANGE = 64.0;

    private int leakSteam(int s) {
        if (!tubeLeak || ticks % 3 != 0 || !(level instanceof net.minecraft.server.level.ServerLevel sl)) return s;
        net.minecraft.world.phys.Vec3 o = leakOrigin();
        double a = leakAngle(), load = Math.min(1.0, s / (double) Math.max(1, rate("wet_steam_out")));
        for (int i = (int) Math.round(1 + 2 * load); i > 0; i--) {
            double b = a + (sl.random.nextDouble() - 0.5) * 0.5, v = 0.1 + 0.12 * load + sl.random.nextDouble() * 0.05, up = 0.02 + sl.random.nextDouble() * 0.03;
            for (net.minecraft.server.level.ServerPlayer pl : sl.players()) {
                if (pl.distanceToSqr(o) <= LEAK_RANGE * LEAK_RANGE) sl.sendParticles(pl, com.sqc.nuclearsq.registry.ModParticles.REACTOR_STEAM.get(), true, o.x, o.y, o.z, 0, Math.cos(b) * v, up, Math.sin(b) * v, 1.0);
            }
        }
        if (ticks % 30 == 0) sl.playSound(null, BlockPos.containing(o), net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 0.4f, 1.6f);
        return s;
    }

    private double leakAngle() { return Math.floorMod(worldPosition.hashCode(), 16) * Math.PI / 8; }

    public net.minecraft.world.phys.Vec3 leakOrigin() {
        double a = leakAngle();
        BlockPos c = structure().world(worldPosition, Math.max(formedRot, 0), machine.w / 2, 3 + Math.floorMod(worldPosition.hashCode() >> 4, 6), machine.d / 2);
        return new net.minecraft.world.phys.Vec3(c.getX() + 0.5 + Math.cos(a) * 2.55, c.getY() + 0.5, c.getZ() + 0.5 + Math.sin(a) * 2.55);
    }

    public boolean hasWear() { return machine == BigMachine.STEAM_GENERATOR || breeder != null; }

    @Nullable public BreederCore breeder() { return breeder; }

    public int wearPercent() { return breeder != null ? breeder.wearPercent() : Math.min(100, (int) (100L * wearSec / WEAR_FULL_SEC)); }

    public boolean repair() {
        if (breeder != null && !enabled) {
            breeder.repair();
            setChanged();
            return true;
        }
        if (machine != BigMachine.STEAM_GENERATOR || enabled) return false;
        tubeLeak = false;
        wearSec = 0;
        setChanged();
        return true;
    }

    public static final float STEAM_PER_PRIMARY = 0.5f;

    public static final float PREHEAT_BONUS = DriveCore.PREHEAT_BONUS;

    private int feedwaterHeater() {
        FluidTank fin = tanks.get("feedwater_in"), ex = tanks.get("exhaust_in"), fout = tanks.get("feedwater_out"), wout = tanks.get("water_out");
        if (fin == null || ex == null || fout == null || wout == null) return 0;
        int perFeed = rate("feedwater_in"), perEx = rate("exhaust_in");
        int n = Math.min(Math.min(perFeed, fin.getFluidAmount()), fout.getSpace());
        if (perEx > 0) n = Math.min(n, ex.getFluidAmount() * perFeed / perEx);
        int steamUse = perFeed <= 0 ? 0 : (int) Math.ceil(n * (double) perEx / perFeed);
        if (steamUse > wout.getSpace()) {
            n = wout.getSpace() * perFeed / Math.max(1, perEx);
            steamUse = (int) Math.ceil(n * (double) perEx / perFeed);
        }
        if (fout.getFluid().is(ModFluids.FEEDWATER.source.get())) n = 0;
        if (n <= 0) {
            if (!(ex.isEmpty() || wout.getSpace() <= 0) || fout.getFluid().is(ModFluids.PREHEATED_FEEDWATER.source.get())) return 0;
            n = Math.min(Math.min(perFeed, fin.getFluidAmount()), fout.getSpace());
            if (n <= 0) return 0;
            fin.drain(n, IFluidHandler.FluidAction.EXECUTE);
            fout.fill(new FluidStack(ModFluids.FEEDWATER.source.get(), n), IFluidHandler.FluidAction.EXECUTE);
            return n;
        }
        fin.drain(n, IFluidHandler.FluidAction.EXECUTE);
        ex.drain(steamUse, IFluidHandler.FluidAction.EXECUTE);
        fout.fill(new FluidStack(ModFluids.PREHEATED_FEEDWATER.source.get(), n), IFluidHandler.FluidAction.EXECUTE);
        if (steamUse > 0) wout.fill(new FluidStack(Fluids.WATER, steamUse), IFluidHandler.FluidAction.EXECUTE);
        return n;
    }

    private boolean powered(String in, String out) {
        FluidTank tin = tanks.get(in), tout = tanks.get(out);
        if (tin == null || tout == null || tin.isEmpty() || tout.getSpace() <= 0) {
            powered = energy == null || energy.getEnergyStored() >= use();
            return false;
        }
        powered = usePower();
        return powered;
    }

    public static final double PURIFIER_SV_H = com.sqc.nuclearsq.radiation.RadiationValues.PURIFIER_SV_H, RESIDUE_SV_H = com.sqc.nuclearsq.radiation.RadiationValues.RESIDUE_SV_H;

    public int residue() {
        return items == null ? 0 : items.getStackInSlot(0).getCount();
    }

    public boolean residueFull() {
        if (machine != BigMachine.STEAM_PURIFIER) return false;
        FluidTank w = tanks.get("wastewater_out");
        return residue() >= machine.extra("residue_max") || w != null && w.getSpace() <= rate("steam_in") * machine.extra("waste_per_1000") / 1000;
    }

    private int purifier() {
        int n = 0;
        FluidTank sin = tanks.get("steam_in");
        if (sin != null && sin.getFluid().is(ModFluids.STEAM.source.get())) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
            return convert("steam_in", rate("steam_in"), "steam_out", ModFluids.STEAM.source.get(), 1, 1, null, null);
        }
        if (!residueFull() && powered("steam_in", "steam_out")) {
            n = convert("steam_in", rate("steam_in"), "steam_out", ModFluids.STEAM.source.get(), 1, 1, null, null);
            FluidTank w = tanks.get("wastewater_out");
            wasteAcc += n * machine.extra("waste_per_1000");
            if (w != null && wasteAcc >= 1000) {
                w.fill(new FluidStack(ModFluids.WASTEWATER.source.get(), wasteAcc / 1000), IFluidHandler.FluidAction.EXECUTE);
                wasteAcc %= 1000;
            }
            int every = Math.max(1, machine.extra("residue_every_mb"));
            residueAcc += n;
            while (residueAcc >= every && items != null && !residueFull()) {
                residueAcc -= every;
                ItemStack st = items.getStackInSlot(0);
                items.setStackInSlot(0, st.isEmpty() ? new ItemStack(com.sqc.nuclearsq.registry.CatalogRegistry.ITEM_MAP.get("filter_residue_sqc").get())
                        : st.copyWithCount(st.getCount() + 1));
            }
        } else if (residueFull()) {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
        }
        if (ticks % 20 == 0 && level instanceof net.minecraft.server.level.ServerLevel sl) {
            double sv = (n > 0 ? PURIFIER_SV_H : 0) + residue() * RESIDUE_SV_H;
            if (sv > 0) com.sqc.nuclearsq.radiation.RadiationManager.emit(sl, worldPosition, sv);
        }
        return n;
    }

    private int condenser() {
        FluidTank ex = tanks.get("exhaust_in"), wout = tanks.get("water_out"), cin = tanks.get("coolant_in"), cout = tanks.get("coolant_out");
        if (ex == null || wout == null || cin == null || cout == null) return 0;
        if (!powered("exhaust_in", "water_out")) return 0;
        int n = Math.min(rate("exhaust_in"), Math.min(ex.getFluidAmount(), wout.getSpace()));
        int cooled = Math.min(n, coolCapacity(cin, cout));
        n = cooled + Math.min(n - cooled, machine.extra("air_rate_mb_t"));
        if (n <= 0) return 0;
        ex.drain(n, IFluidHandler.FluidAction.EXECUTE);
        wout.fill(new FluidStack(Fluids.WATER, n), IFluidHandler.FluidAction.EXECUTE);
        useCoolant(cin, cout, cooled);
        return n;
    }

    private int reliefTank() {
        FluidTank in = tanks.get("relief_in"), out = tanks.get("primary_out"), cin = tanks.get("coolant_in"), cout = tanks.get("coolant_out");
        if (in == null || out == null || cin == null || cout == null) return 0;
        int n = Math.min(Math.min(rate("relief_in"), in.getFluidAmount()), Math.min(out.getSpace(), coolCapacity(cin, cout)));
        if (n <= 0) return 0;
        in.drain(n, IFluidHandler.FluidAction.EXECUTE);
        out.fill(new FluidStack(ModFluids.PRIMARY_WATER.source.get(), n), IFluidHandler.FluidAction.EXECUTE);
        useCoolant(cin, cout, n);
        return n;
    }

    private static int coolCapacity(FluidTank cin, FluidTank cout) {
        int f = CoolantTypes.heatFactor(cin.getFluid());
        return f <= 0 ? 0 : f * Math.min(cin.getFluidAmount(), cout.getSpace());
    }

    private static void useCoolant(FluidTank cin, FluidTank cout, int heat) {
        int f = CoolantTypes.heatFactor(cin.getFluid());
        if (heat <= 0 || f <= 0) return;
        int used = (heat + f - 1) / f;
        cin.drain(used, IFluidHandler.FluidAction.EXECUTE);
        cout.fill(new FluidStack(ModFluids.HOT_COOLANT.source.get(), used), IFluidHandler.FluidAction.EXECUTE);
    }

    public static final float PRESSURE_SET = 50, PRESSURE_RELIEF = 90, PRESSURE_LOW = 20;
    private static final float HEATER_STEP = 0.25f, RELIEF_STEP = 1f, EMPTY_STEP = 0.5f, COOL_STEP = 0.05f;
    private static final int HOT_HEAT = 60;
    public static final float BAR_PER_PERCENT = 3.1f;
    private float pressure;
    private boolean venting;

    private int pressurizer() {
        BigMachineBlockEntity r = reactor(q -> true);
        noReactor = r == null;
        FluidTank in = tanks.get("primary_in"), relief = tanks.get("relief_out");
        if (in == null || relief == null) return 0;
        boolean filled = in.getFluidAmount() >= in.getCapacity() / 20;
        int coreHeat = r != null && r.core() != null ? r.core().heatPercent() : 0;
        float dp = coreHeat >= HOT_HEAT ? (coreHeat - HOT_HEAT) / 100f : -COOL_STEP;
        boolean heat = filled && pressure < PRESSURE_SET;
        if (heat) {
            powered = usePower();
            if (powered) dp += HEATER_STEP;
        } else {
            powered = energy == null || energy.getEnergyStored() >= machine.energy.use();
        }
        if (!filled) dp -= EMPTY_STEP;
        boolean wasVenting = venting;
        venting = pressure > PRESSURE_RELIEF || (venting && pressure > PRESSURE_RELIEF - 5);
        if (venting && !wasVenting) level.playSound(null, worldPosition, com.sqc.nuclearsq.registry.ModSounds.get("pressurizer_blowoff"), net.minecraft.sounds.SoundSource.BLOCKS, 3f, 1f);
        int vented = 0;
        if (venting) {
            vented = Math.min(Math.min(rate("relief_out"), in.getFluidAmount()), relief.getSpace());
            if (vented > 0) {
                in.drain(vented, IFluidHandler.FluidAction.EXECUTE);
                relief.fill(new FluidStack(ModFluids.HOT_PRIMARY_WATER.source.get(), vented), IFluidHandler.FluidAction.EXECUTE);
                dp -= RELIEF_STEP;
            }
        }
        pressure = Math.max(0, Math.min(100, pressure + dp));
        signalOut = Math.round(15f * pressure / 100f);
        setSignal("pressure_signal", signalOut);
        if (r != null) r.reportPressure(pressure);
        coreBoron = r != null && r.core != null ? r.core.chem().boron() : -1;
        FluidTank boric = tanks.get("boric_in");
        if (ticks % 40 == 0 && r != null && r.core != null && boric != null && boric.getFluidAmount() >= BORON_DOSE_MB
                && r.core.chem().boron() < boronTarget && r.core.chem().dose()) {
            boric.drain(BORON_DOSE_MB, IFluidHandler.FluidAction.EXECUTE);
            coreBoron = r.core.chem().boron();
            r.setChanged();
            setChanged();
        }
        return Math.max(vented, filled ? 1 : 0);
    }

    public float pressure() { return pressure; }

    public int boronTarget() { return boronTarget; }

    public int coreBoron() { return coreBoron; }

    public void setBoronTarget(int v) {
        boronTarget = Mth.clamp(v, 0, CoreChemistry.BORON_MAX);
        setChanged();
    }

    public void setPressure(float p) { pressure = Math.max(0, Math.min(100, p)); }
    public boolean venting() { return venting; }

    private long pressureTick = -100;
    private float reportedPressure;

    public void reportPressure(float p) {
        pressureTick = level.getGameTime();
        reportedPressure = p;
    }

    public float primaryPressure() {
        return level != null && level.getGameTime() - pressureTick <= 1 ? reportedPressure : -1;
    }

    private static final int[][] INTAKE_FEET = {{2, 0, 1}, {3, 0, 1}, {2, 0, 2}, {3, 0, 2}, {5, 0, 1}, {6, 0, 1}, {5, 0, 2}, {6, 0, 2}};
    private boolean intakeWet;

    private int intake() {
        if (ticks % 20 == 1 || level.getGameTime() < 40) {
            boolean wet = formedRot >= 0;
            for (int i = 0; wet && i < INTAKE_FEET.length; i++) {
                int[] f = INTAKE_FEET[i];
                var fs = level.getFluidState(structure().world(worldPosition, formedRot, f[0], f[1], f[2]));
                wet = fs.is(FluidTags.WATER) && fs.isSource();
            }
            intakeWet = wet;
        }
        boolean space = false;
        for (BigMachine.Port p : machine.ports) {
            FluidTank t = tanks.get(p.name());
            if (t != null && p.out() && t.getSpace() > 0) space = true;
        }
        if (!intakeWet || !space) {
            powered = energy == null || energy.getEnergyStored() >= use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        int n = 0;
        for (BigMachine.Port p : machine.ports) {
            FluidTank t = tanks.get(p.name());
            if (t != null && p.out()) n += t.fill(new FluidStack(Fluids.WATER, Math.min(rate(p), t.getSpace())), IFluidHandler.FluidAction.EXECUTE);
        }
        pushToNeighbours();
        return n;
    }

    private int groundwaterPump() {
        FluidTank[] out = tanks.values().stream().filter(t -> t.getSpace() > 0).sorted(java.util.Comparator.comparingInt(FluidTank::getSpace)).toArray(FluidTank[]::new);
        if (out.length == 0) {
            powered = energy.getEnergyStored() >= use();
            return 0;
        }
        powered = usePower();
        if (!powered) return 0;
        int rate = rate("water_out_s"), left = rate;
        for (int i = 0; i < out.length; i++) left -= out[i].fill(new FluidStack(Fluids.WATER, left / (out.length - i)), IFluidHandler.FluidAction.EXECUTE);
        return rate - left;
    }

    private void pushToNeighbours() {
        for (BigMachine.Port p : machine.ports) {
            FluidTank t = tanks.get(p.name());
            if (t == null || !p.out() || t.isEmpty()) continue;
            BlockPos pos = portPos(p);
            for (Direction d : Direction.values()) {
                if (!(level.getBlockEntity(pos.relative(d)) instanceof BigPortBlockEntity pe) || pe.kind() != BigPortKind.BIG_WATER) continue;
                BigMachineBlockEntity c = pe.findController();
                IFluidHandler h = c == null || c == this ? null : c.fluidsAt(pe.portName());
                if (h == null) continue;
                FluidStack offer = t.drain(Math.min(rate(p), t.getFluidAmount()), IFluidHandler.FluidAction.SIMULATE);
                int n = h.fill(offer, IFluidHandler.FluidAction.EXECUTE);
                t.drain(n, IFluidHandler.FluidAction.EXECUTE);
                moved(p.name(), n);
            }
        }
    }

    private int mergeBigInlets() {
        FluidTank main = tanks.get("water_in");
        if (main == null) return 0;
        int n = 0;
        for (int k = 0; k < 9; k++) {
            FluidTank t = tanks.get("water_in_" + (k < 2 ? 9 + k : k));
            if (t == null || t.isEmpty()) continue;
            int moved = main.fill(t.getFluid(), IFluidHandler.FluidAction.EXECUTE);
            if (moved > 0) {
                t.drain(moved, IFluidHandler.FluidAction.EXECUTE);
                n += moved;
            }
        }
        return n;
    }

    private void spreadFeedwater() {
        FluidTank main = tanks.get("feedwater_out");
        if (main == null) return;
        for (int i = 2; i <= 4; i++) {
            FluidTank t = tanks.get("feedwater_out_" + i);
            if (t == null) continue;
            int diff = (main.getFluidAmount() - t.getFluidAmount()) / 2;
            if (diff <= 0) continue;
            FluidStack part = main.drain(Math.min(diff, t.getSpace()), IFluidHandler.FluidAction.SIMULATE);
            if (!part.isEmpty()) main.drain(t.fill(part, IFluidHandler.FluidAction.EXECUTE), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private int feedwaterPump() {
        FluidTank in = tanks.get("feedwater_in"), out = tanks.get("feedwater_out");
        if (in == null || out == null) return 0;
        pullInput(machine.port("feedwater_in"), in);
        if (!powered("feedwater_in", "feedwater_out")) return 0;
        FluidStack offer = in.drain(rate("feedwater_out"), IFluidHandler.FluidAction.SIMULATE);
        int n = out.fill(offer, IFluidHandler.FluidAction.EXECUTE);
        if (n > 0) in.drain(n, IFluidHandler.FluidAction.EXECUTE);
        return n;
    }

    private void pullInput(@Nullable BigMachine.Port p, FluidTank t) {
        BlockPos pos = p == null ? null : portPos(p);
        if (pos == null) return;
        int left = Math.min(p.rate(), t.getSpace());
        for (Direction dir : Direction.values()) {
            if (left <= 0) break;
            BlockPos n = pos.relative(dir);
            if (level.getBlockEntity(n) instanceof BigPortBlockEntity || level.getBlockEntity(n) instanceof BigMachineBlockEntity) continue;
            IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, n, dir.getOpposite());
            if (h == null) continue;
            FluidStack got = h.drain(left, IFluidHandler.FluidAction.SIMULATE);
            if (got.isEmpty() || !t.isFluidValid(got)) continue;
            left -= FluidUtil.tryFluidTransfer(t, h, got.copyWithAmount(left), true).getAmount();
        }
    }

    private int controlRods() {
        vessel();
        if (core != null && level instanceof net.minecraft.server.level.ServerLevel sl) {
            float max = Math.max(1, machine.extra("vessel_flow_mb_t"));
            core.configure(machine.extra("meltdown_ticks"), machine.extra("heat_rise_pct"));
            int missing = Math.round(vesselMissing / PartStages.moderatorPower(moderator));
            float insertion = vesselWant / (max * PartStages.moderatorPower(moderator));
            core.chem().tick(sl, coreCenter(), ticks, insertion, fuelXenon);
            float norm = Math.min(1f, max * PartStages.moderatorPower(moderator) / Math.max(1f, vesselWant));
            if (core.tick(sl, coreCenter(), ticks, insertion, Math.round(vesselMb * norm), Math.round(missing * norm),
                    PartStages.moderatorHeat(moderator) * fuelHeat, PartStages.coolerCooling(cooler))) {
                com.sqc.nuclearsq.explosion.NuclearExplosion.detonate(sl, coreCenter());
                return 0;
            }
        }
        signalOut = Math.round(15f * reactorPower() / DriveCore.MAX_POWER);
        setSignal("flux_signal", signalOut);
        BigMachine.Port sig = machine.port("control_signal");
        BlockPos sp = sig == null ? null : portPos(sig);
        signalIn = sp == null ? 0 : level.getBestNeighborSignal(sp);
        powered = usePower();
        if (!powered) return 0;
        int want = wantedRod();
        if (rod != want && ticks % ROD_STEP_TICKS == 0) {
            FluidTank hyd = tanks.get("hydraulic_in");
            int cost = rate("hydraulic_in") * ROD_STEP_TICKS;
            if (hyd != null && hyd.getFluidAmount() >= cost) {
                hyd.drain(cost, IFluidHandler.FluidAction.EXECUTE);
                rod += Integer.signum(want - rod);
            }
        }
        return 1;
    }

    private void vessel() {
        FluidTank in = tanks.get("primary_cold_in"), out = tanks.get("primary_hot_out");
        if (in == null || out == null) return;
        float perRod = machine.extra("vessel_flow_mb_t") / (float) shafts.length;
        float want = 0f, heatAcc = 0f, xeAcc = 0f, weight = 0f;
        float[] depth = new float[shafts.length];
        for (int i = 0; i < shafts.length; i++) {
            RodShaft s = shafts[i];
            int travel = s.headY() - RodShaft.FULL_HEAD_Y;
            if (s.headY() < 0 || travel <= 0 || s.shown() <= 0f) continue;
            float fuel = rodOutput(s);
            if (fuel <= 0) continue;
            float[] mix = rodMix(s);
            float d = Math.min(1f, s.shown() / travel);
            depth[i] = d + com.sqc.nuclearsq.reactor.FuelSort.WEAK_CONTROL * mix[2] * (1f - d);
            want += perRod * depth[i] * fuel / (4f * FuelRodBlockEntity.UNIT);
            heatAcc += mix[0] * depth[i];
            xeAcc += mix[1] * depth[i];
            weight += depth[i];
        }
        fuelHeat = weight > 0f ? heatAcc / weight : 1f;
        fuelXenon = weight > 0f ? xeAcc / weight : 1f;
        float power = PartStages.moderatorPower(moderator);
        want *= power;
        float geometry = 1f;
        float chem = core != null ? core.chem().powerFactor() : 1f;
        want *= chem;
        vesselWant = Math.round(want);
        vesselMb = 0;
        vesselMissing = 0;
        if (want > 0f) {
            vesselAcc += want;
            int whole = (int) vesselAcc;
            if (whole > 0) {
                int n = Math.min(Math.min(Math.min(whole, in.getFluidAmount()), out.getSpace()), pumpFlow());
                if (n < whole) {
                    if (ticks > 5) vesselDryTicks = 40;
                    vesselMissing = whole - n;
                }
                if (n > 0) {
                    vesselAcc -= n;
                    in.drain(n, IFluidHandler.FluidAction.EXECUTE);
                    out.fill(new FluidStack(ModFluids.HOT_PRIMARY_WATER.source.get(), n), IFluidHandler.FluidAction.EXECUTE);
                    vesselMb = n;
                    float done = n / (float) whole;
                    for (int i = 0; i < shafts.length; i++) {
                        vesselBurn[i] += depth[i] * done * power * chem * geometry;
                        while (vesselBurn[i] >= 1f) {
                            vesselBurn[i] -= 1f;
                            burnRod(shafts[i]);
                        }
                    }
                }
                vesselAcc -= (int) vesselAcc;
            }
        } else {
            vesselAcc = 0f;
        }
        if (vesselDryTicks > 0) vesselDryTicks--;
        vesselDry = vesselDryTicks > 0 && want > 0f;
        float max = Math.max(1, machine.extra("vessel_flow_mb_t"));
        float goal = vesselDry ? 380f : want > 0f ? 290f + 35f * Math.min(1f, vesselMb / max) : 25f;
        vesselTemp += (goal - vesselTemp) * 0.02f;
    }

    private int rodFuel(RodShaft s) {
        int sum = 0;
        BlockPos base = rodBase(s);
        for (int i = 1; i <= com.sqc.nuclearsq.reactor.FuelRodHeadBlock.ROD_BLOCKS; i++) {
            if (level.getBlockEntity(base.above(s.headY() - i)) instanceof FuelRodBlockEntity f) sum += f.getRemaining();
        }
        return sum;
    }

    private float rodOutput(RodShaft s) {
        float sum = 0f;
        BlockPos base = rodBase(s);
        for (int i = 1; i <= com.sqc.nuclearsq.reactor.FuelRodHeadBlock.ROD_BLOCKS; i++) {
            BlockPos p = base.above(s.headY() - i);
            if (level.getBlockEntity(p) instanceof FuelRodBlockEntity f) {
                com.sqc.nuclearsq.reactor.FuelSort sort = f.sort();
                if (sort.needsHeavyWater() && moderator != PartStages.MODERATORS.size()) continue;
                sum += f.getRemaining() * com.sqc.nuclearsq.reactor.FuelRodBlock.output(level.getBlockState(p)) * sort.power;
            }
        }
        return sum;
    }

    private float[] rodMix(RodShaft s) {
        float total = 0f, heat = 0f, xe = 0f, weak = 0f;
        BlockPos base = rodBase(s);
        for (int i = 1; i <= com.sqc.nuclearsq.reactor.FuelRodHeadBlock.ROD_BLOCKS; i++) {
            if (level.getBlockEntity(base.above(s.headY() - i)) instanceof FuelRodBlockEntity f && f.getRemaining() > 0) {
                com.sqc.nuclearsq.reactor.FuelSort sort = f.sort();
                float r = f.getRemaining();
                total += r;
                heat += sort.heat * r;
                xe += sort.xenon * r;
                if (sort.weakControl()) weak += r;
            }
        }
        return total <= 0f ? new float[] {1f, 1f, 0f} : new float[] {heat / total, xe / total, weak / total};
    }

    private void burnRod(RodShaft s) {
        BlockPos base = rodBase(s);
        for (int i = 1; i <= com.sqc.nuclearsq.reactor.FuelRodHeadBlock.ROD_BLOCKS; i++) {
            if (level.getBlockEntity(base.above(s.headY() - i)) instanceof FuelRodBlockEntity f
                    && !(f.sort().needsHeavyWater() && moderator != PartStages.MODERATORS.size()) && f.burnOne()) return;
        }
    }

    private float fuelHeat = 1f, fuelXenon = 1f;

    public float fuelHeat() { return fuelHeat; }

    private int moderator, cooler;

    private int boronStock, boronTarget, coreBoron = -1;
    public static final int BORON_STOCK_MAX = 8, BORON_DOSE_MB = 100;

    public void stockBoron(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (boronStock >= BORON_STOCK_MAX) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.boron_stock_full", boronStock), true);
            return;
        }
        int n = player.getAbilities().instabuild ? 1 : Math.min(held.getCount(), BORON_STOCK_MAX - boronStock);
        boronStock += n;
        if (!player.getAbilities().instabuild) held.shrink(n);
        setChanged();
        player.displayClientMessage(Component.translatable("message.nuclearsq.boron_stocked", boronStock, BORON_STOCK_MAX), true);
    }

    public int moderator() { return moderator; }
    public int cooler() { return cooler; }

    public void setParts(int moderatorStage, int coolerStage) {
        moderator = Mth.clamp(moderatorStage, 0, PartStages.MODERATORS.size());
        cooler = Mth.clamp(coolerStage, 0, PartStages.COOLERS.size());
        setChanged();
    }

    public boolean installPart(Player player, InteractionHand hand) {
        if (machine != BigMachine.CONTROL_ROD_DRIVE) return false;
        ItemStack held = player.getItemInHand(hand);
        if (core != null && held.is(com.sqc.nuclearsq.registry.CatalogRegistry.ITEM_MAP.get("boric_acid_sqc").get())) {
            if (!core.chem().dose()) {
                player.displayClientMessage(Component.translatable("message.nuclearsq.boron_full", core.chem().boron()), true);
                return true;
            }
            if (!player.getAbilities().instabuild) held.shrink(1);
            setChanged();
            player.displayClientMessage(Component.translatable("message.nuclearsq.boron_dosed", core.chem().boron()), true);
            return true;
        }
        int m = PartStages.moderatorStage(held), c = PartStages.coolerStage(held);
        if (m == 0 && c == 0) return false;
        ItemStack back;
        if (m > 0) {
            back = PartStages.stack(PartStages.MODERATORS, moderator);
            moderator = m;
        } else {
            back = PartStages.stack(PartStages.COOLERS, cooler);
            cooler = c;
        }
        if (!player.getAbilities().instabuild) held.shrink(1);
        if (!back.isEmpty() && !player.getAbilities().instabuild) player.getInventory().placeItemBackInInventory(back);
        setChanged();
        player.displayClientMessage(Component.translatable(m > 0 ? "message.nuclearsq.part_moderator" : "message.nuclearsq.part_cooler",
                Component.translatable(held.getDescriptionId()), m > 0 ? (Object) Math.round(PartStages.moderatorPower(m) * 100) : (Object) PartStages.coolerCooling(c)), true);
        return true;
    }

    public boolean removePart(Player player) {
        if (flow > 0) return FlowUpgradeItem.remove(player, this);
        if (machine != BigMachine.CONTROL_ROD_DRIVE || moderator == 0 && cooler == 0) return false;
        ItemStack back;
        if (moderator > 0) {
            back = PartStages.stack(PartStages.MODERATORS, moderator);
            moderator = 0;
        } else {
            back = PartStages.stack(PartStages.COOLERS, cooler);
            cooler = 0;
        }
        player.getInventory().placeItemBackInInventory(back);
        setChanged();
        player.displayClientMessage(Component.translatable("message.nuclearsq.part_removed", Component.translatable(back.getDescriptionId())), true);
        return true;
    }

    public boolean vesselDry() { return vesselDry; }
    public boolean rodFault() { return rodFault; }
    public int vesselMb() { return vesselMb; }
    public int vesselTemp() { return Math.round(vesselTemp); }

    public int rodCount() {
        int n = 0;
        for (RodShaft s : shafts) if (s.headY() >= 0) n++;
        return n;
    }

    public int fuelPercent() {
        if (level == null) return 0;
        int n = 0, sum = 0;
        for (RodShaft s : shafts) {
            if (s.headY() < 0) continue;
            n++;
            sum += rodFuel(s);
        }
        return n == 0 ? 0 : Math.round(sum * 100f / (n * com.sqc.nuclearsq.reactor.FuelRodHeadBlock.ROD_BLOCKS * FuelRodBlockEntity.UNIT));
    }

    public int wantedRod() {
        return terminalMode ? target : groupSignal();
    }

    public int groupSignal() {
        int s = 0;
        for (BigMachineBlockEntity m : linked()) s = Math.max(s, m.signalIn);
        return s;
    }

    public java.util.List<BigMachineBlockEntity> linked() {
        java.util.List<BigMachineBlockEntity> out = new java.util.ArrayList<>();
        out.add(this);
        if (channel <= 0 || level == null) return out;
        for (BigMachineBlockEntity m : DRIVES) {
            if (m != this && !m.isRemoved() && m.level == level && m.channel == channel && m.formed
                    && com.sqc.nuclearsq.compat.sable.SableCompat.distSqr(level, m.worldPosition, worldPosition) < (double) LINK_RANGE * LINK_RANGE) out.add(m);
        }
        return out;
    }

    public void setRodTarget(int value) {
        int v = Math.max(0, Math.min(ROD_MAX, value));
        for (BigMachineBlockEntity m : linked()) {
            m.target = v;
            m.terminalMode = true;
            m.setChanged();
        }
    }

    public void setTerminalMode(boolean terminal) {
        for (BigMachineBlockEntity m : linked()) {
            m.terminalMode = terminal;
            m.setChanged();
        }
    }

    public void setChannel(int value) {
        channel = Math.max(0, Math.min(CHANNELS, value));
        for (BigMachineBlockEntity m : linked()) {
            if (m == this) continue;
            target = m.target;
            terminalMode = m.terminalMode;
            break;
        }
        setChanged();
    }

    public void setShaftLocked(int shaft, boolean value) {
        if (shaft < 0 || shaft >= shafts.length || shaft >= released.length || level == null) return;
        if (shafts[shaft].setLocked(value)) {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public void use(net.minecraft.world.entity.player.Player player) {
        if (player instanceof net.minecraft.server.level.ServerPlayer rp && !access.can(rp, owner, com.sqc.nuclearsq.machine.MachineAccess.USE)) {
            rp.displayClientMessage(Component.translatable("message.nuclearsq.access.denied"), true);
            return;
        }
        if (!(player instanceof net.minecraft.server.level.ServerPlayer sp) || machine.isTower()) {
            sendStatus(player);
            return;
        }
        if (!formed) sendStatus(player);
        if (machine == BigMachine.CONTROL_DESK) {
            if (formed) com.sqc.nuclearsq.data.DataConsoleMenu.open(sp, worldPosition);
        } else if (machine.isRbmkModule()) {
        } else if (machine.isRbmk()) {
            if (formed) RbmkMenu.open(sp, this);
        } else if (machine == BigMachine.CONTROL_ROD_DRIVE) openTerminal(sp);
        else if (machine == BigMachine.WASTE_REPOSITORY) {
            openMachineTerminal(sp);
            if (sp.connection != null) sp.sendSystemMessage(Component.translatable("message.nuclearsq.repository.stored", disposed));
        }
        else if (exo != null) {
            if (formed) {
                if (exo.insert(sp.getMainHandItem())) sp.level().playSound(null, worldPosition, com.sqc.nuclearsq.registry.ModSounds.get("exo_dock"), net.minecraft.sounds.SoundSource.BLOCKS, 1.5f, 1f);
                else sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new com.sqc.nuclearsq.exo.ExoStationMenu(id, inv, worldPosition, exo),
                        getBlockState().getBlock().getName()), buf -> buf.writeBlockPos(worldPosition));
            }
        }
        else if (bays != null) {
            if (!formed) return;
            if (bays.insert(sp.getMainHandItem())) level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.ITEM_FRAME_ADD_ITEM, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 1f);
            else com.sqc.nuclearsq.charging.ChargingStationMenu.open(sp, this);
        }
        else if (quarry != null) sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new com.sqc.nuclearsq.quarry.QuarryMenu(id, inv, worldPosition, quarry.chips(), items, quarry.stock(), quarryData()),
                getBlockState().getBlock().getName()), buf -> buf.writeBlockPos(worldPosition));
        else if (greenhouse != null) sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new com.sqc.nuclearsq.greenhouse.GreenhouseMenu(id, inv, worldPosition,
                greenhouse.seeds(), greenhouse.fertilizer(), greenhouse.output(), greenhouse.moduleSlot(), greenhouseData()), getBlockState().getBlock().getName()), buf -> buf.writeBlockPos(worldPosition));
        else if (pen != null) sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new com.sqc.nuclearsq.animalpen.AnimalPenMenu(id, inv, worldPosition, pen.feed(), pen.output(), penData()),
                getBlockState().getBlock().getName()), buf -> buf.writeBlockPos(worldPosition));
        else if (rbmkPlant != null && !machine.isRbmkPool()) openRbmkPlant(sp);
        else if (rack != null) openRack(sp);
        else if (assembler != null) openAssembler(sp);
        else if (BigCrafter.handles(machine)) {
            openCrafter(sp);
            if (formed && machine.isSpentFuelRack() && sp.connection != null) sp.displayClientMessage(rackLine(), true);
        }
        else openMachineTerminal(sp);
    }

    @Override
    @Nullable
    public double[] monitorBox() { return machine.monitor; }

    @Override
    public int monitorRot() { return formedRot(); }

    @Override
    public void openMonitor(net.minecraft.server.level.ServerPlayer player) { use(player); }

    public void openTerminal(net.minecraft.server.level.ServerPlayer sp) {
        DeviceMenu.open(sp, worldPosition, DeviceMenu.ROD_DRIVE, terminalData(), Component.translatable("gui.nuclearsq.device.rod.title"));
    }

    private ContainerData terminalData() {
        final int V = DeviceMenu.ROD_VESSEL;
        return new ContainerData() {
            @Override
            public int get(int i) {
                FluidTank hyd = tanks.get("hydraulic_in");
                return switch (i) {
                    case 0 -> formed ? 1 : 0;
                    case 1 -> rod;
                    case 2 -> target;
                    case 3 -> groupSignal();
                    case 4 -> terminalMode ? 1 : 0;
                    case 5 -> channel;
                    case 6 -> linked().size();
                    case 7 -> hyd == null ? 0 : hyd.getFluidAmount();
                    case 8 -> hyd == null ? 0 : hyd.getCapacity();
                    case 9 -> energy == null ? 100 : Math.round(100f * energy.getEnergyStored() / Math.max(1, energy.getMaxEnergyStored()));
                    case 10 -> powered ? 1 : 0;
                    case 11 -> {
                        int n = 0;
                        for (RodShaft s : shafts) if (s.headY() >= 0) n++;
                        yield n;
                    }
                    case V + 8 -> core == null ? 0 : core.heatPercent();
                    case V + 9 -> core == null ? 0 : Math.round(core.cooling() * 100f);
                    case V + 10 -> reactorPower();
                    case V + 11 -> core != null && core.overheated() ? 1 : 0;
                    case V + 12 -> core == null ? 0 : core.meltdownLeft();
                    case V + 13 -> core == null ? 0 : core.chem().xenonPercent();
                    case V + 14 -> core == null ? 0 : core.chem().filters();
                    case V + 15 -> core == null ? 0 : core.chem().gasPercent();
                    case V + 16 -> missingMask();
                    case V + 17 -> Math.min(0xFFFF, portFlow("primary_cold_in"));
                    case V + 18 -> Math.min(0xFFFF, portFlow("primary_hot_out"));
                    case V + 19 -> Math.min(0xFFFF, pumpFlow());
                    case V, V + 1, V + 2, V + 3, V + 4, V + 5, V + 6, V + 7 -> {
                        FluidTank w = tanks.get("primary_cold_in"), st = tanks.get("primary_hot_out");
                        yield switch (i) {
                            case V + 0 -> w == null ? 0 : w.getFluidAmount();
                            case V + 1 -> w == null ? 0 : w.getCapacity();
                            case V + 2 -> st == null ? 0 : st.getFluidAmount();
                            case V + 3 -> st == null ? 0 : st.getCapacity();
                            case V + 4 -> vesselMb;
                            case V + 5 -> Math.round(vesselTemp);
                            case V + 6 -> vesselDry ? 1 : 0;
                            default -> vesselWant;
                        };
                    }
                    default -> {
                        int k = i - 12, si = k / 4;
                        if (k < 0 || si >= shafts.length) yield 0;
                        RodShaft s = shafts[si];
                        int travel = Math.max(0, s.headY() - RodShaft.FULL_HEAD_Y);
                        yield switch (k % 4) {
                            case 0 -> s.headY() >= 0 ? 1 : 0;
                            case 1 -> s.locked() ? 1 : 0;
                            case 2 -> travel == 0 ? 0 : Math.round(100f * s.shown() / travel);
                            default -> Math.round(100f * s.open());
                        };
                    }
                };
            }

            @Override
            public void set(int i, int v) { }

            @Override
            public int getCount() { return DeviceMenu.count(DeviceMenu.ROD_DRIVE); }
        };
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) MACHINES.add(this);
        if (machine == BigMachine.CONTROL_ROD_DRIVE && level != null) (level.isClientSide ? CLIENT_DRIVES : DRIVES).add(this);
        if (machine.isSpentFuelRack() && level != null) (level.isClientSide ? CLIENT_RACKS : RACKS).add(this);
        if (shafts.length > 0 && level != null && !level.isClientSide) BAYS.add(this);
        if (machine == BigMachine.CONTAINMENT && level != null) (level.isClientSide ? CLIENT_HULLS : HULLS).add(this);
        RbmkSites.add(this);
        if (noMobs() && level != null && !level.isClientSide) NO_MOBS.add(this);
        if (legacyBuffer && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyBuffer.add(sl, worldPosition);
        if (legacyPump && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyPump.add(sl, worldPosition);
        if (legacyAssembler && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyAssembler.add(sl, worldPosition);
        if (legacyFoundry && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyFoundry.add(sl, worldPosition);
        if (legacyRods && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyRods.add(sl, worldPosition);
        if (legacyPorts && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyPorts.add(sl, worldPosition);
        if (legacyRodPlants && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyRodPlants.add(sl, worldPosition);
        if (legacyPortMoves && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyPortMoves.add(sl, worldPosition);
        if (legacyWind && level instanceof net.minecraft.server.level.ServerLevel sl) com.sqc.nuclearsq.kit.LegacyWind.add(sl, worldPosition);
    }

    @Override
    public net.neoforged.neoforge.client.model.data.ModelData getModelData() {
        return machine.chunkBaked() && level != null && level.isClientSide
                ? com.sqc.nuclearsq.machine.big.client.ChunkMachines.modelData(this)
                : net.neoforged.neoforge.client.model.data.ModelData.EMPTY;
    }

    @Override
    public void setRemoved() {
        if (machine.chunkBaked() && level != null && level.isClientSide) com.sqc.nuclearsq.machine.big.client.ChunkMachines.forget(worldPosition);
        MACHINES.remove(this);
        DRIVES.remove(this);
        BAYS.remove(this);
        CLIENT_DRIVES.remove(this);
        RACKS.remove(this);
        CLIENT_RACKS.remove(this);
        HULLS.remove(this);
        CLIENT_HULLS.remove(this);
        NO_MOBS.remove(this);
        if (greenhouse != null) greenhouse.release();
        if (!unloading && assembler != null && level != null) assembler.discard(level);
        if (!unloading && level != null && !level.isClientSide && formedRot >= 0) {
            for (BigMachine.Port p : machine.ports) {
                BlockPos pos = portPos(p);
                if (pos != null) level.invalidateCapabilities(pos);
            }
        }
        super.setRemoved();
    }

    private boolean unloading;

    @Override
    public void onChunkUnloaded() {
        unloading = true;
        if (assembler != null && level != null && !level.isClientSide) assembler.unbind(level);
        MACHINES.remove(this);
        DRIVES.remove(this);
        BAYS.remove(this);
        CLIENT_DRIVES.remove(this);
        RACKS.remove(this);
        CLIENT_RACKS.remove(this);
        HULLS.remove(this);
        CLIENT_HULLS.remove(this);
        NO_MOBS.remove(this);
        if (greenhouse != null) greenhouse.release();
        super.onChunkUnloaded();
    }

    private int rodHeads() {
        int h = 0;
        for (RodShaft s : shafts) h = h * 31 + s.headY();
        return h;
    }

    public void clientTick() {
        for (RodShaft s : shafts) s.clientTick(stroke());
        if (plant != null && shafts.length > 0) {
            prevHatch = hatch;
            hatch = plant.hatchOpen(shafts[0]) ? Math.min(1f, hatch + 0.1f) : Math.max(0f, hatch - 0.1f);
        }
        if (quarry != null) quarry.clientTick();
        if (greenhouse != null && running && formedRot >= 0 && level != null) GreenhouseCore.drip(level, this);
        if (machine == BigMachine.PARTICLE_ASSEMBLER) {
            if (particleFx == null) particleFx = new ParticleAssemblerFx();
            particleFx.tick(this);
        }
    }

    private final SolderClock solder = new SolderClock();

    public SolderClock solder() { return solder; }

    @Nullable private ParticleAssemblerFx particleFx;

    @Nullable public ParticleAssemblerFx particleFx() { return particleFx; }

    public ItemStack shown() { return shown; }

    @Nullable public QuarryCore quarry() { return quarry; }

    @Nullable public GreenhouseCore greenhouse() { return greenhouse; }
    @Nullable public RodPlant plant() { return plant; }
    public float hatch(float partialTick) { return Mth.lerp(partialTick, prevHatch, hatch); }

    public void pullRod() {
        if (plant == null || shafts.length == 0 || level == null || !formed) return;
        if (plant.pull(shafts[0], level, rodBase(shafts[0]))) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    private ContainerData penData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                int fe = energy.getEnergyStored(), max = energy.getMaxEnergyStored(), done = (int) Math.min(Integer.MAX_VALUE, pen.slaughtered());
                return switch (i) {
                    case 0 -> formed ? java.util.Arrays.asList(STATES).indexOf(stateKey()) : -1;
                    case 1 -> pen.kind() == null ? 0 : pen.kind().ordinal() + 1;
                    case 2 -> pen.adults();
                    case 3 -> pen.babies();
                    case 4 -> pen.others();
                    case 5 -> fe >>> 16;
                    case 6 -> fe & 0xFFFF;
                    case 7 -> max >>> 16;
                    case 8 -> max & 0xFFFF;
                    case 9 -> machine.energy == null ? 0 : machine.energy.use();
                    case 10 -> pen.maxAdults();
                    case 11 -> done >>> 16;
                    case 12 -> done & 0xFFFF;
                    case 13 -> (enabled ? 1 : 0) + (doorOpen ? 2 : 0);
                    default -> 0;
                };
            }

            @Override
            public void set(int i, int v) { }

            @Override
            public int getCount() { return com.sqc.nuclearsq.animalpen.AnimalPenMenu.DATA; }
        };
    }

    private ContainerData greenhouseData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                GreenhouseCore g = greenhouse;
                FluidTank w = tanks.get("water_in");
                int fe = energy == null ? 0 : energy.getEnergyStored(), max = energy == null ? 0 : energy.getMaxEnergyStored();
                int done = (int) Math.min(Integer.MAX_VALUE, g.harvested());
                return switch (i) {
                    case 0 -> formed ? java.util.Arrays.asList(STATES).indexOf(stateKey()) : -1;
                    case 1 -> g.auto() ? 1 : 0;
                    case 2 -> g.canAuto() ? 1 : 0;
                    case 3 -> enabled && formed ? g.factor() : 0;
                    case 4 -> fe >>> 16;
                    case 5 -> fe & 0xFFFF;
                    case 6 -> max >>> 16;
                    case 7 -> max & 0xFFFF;
                    case 8 -> w == null ? 0 : Math.min(32767, w.getFluidAmount());
                    case 9 -> w == null ? 0 : Math.min(32767, w.getCapacity());
                    case 10 -> Math.min(32767, g.fertSeconds());
                    case 11 -> Math.min(32767, g.ripe());
                    case 12 -> Math.min(32767, g.plants());
                    case 13 -> done >>> 16;
                    case 14 -> done & 0xFFFF;
                    case 15 -> enabled ? 1 : 0;
                    case 16 -> Math.min(32767, (machine.energy == null ? 0 : machine.energy.use()) + g.moduleUse());
                    case 17 -> Math.min(32767, machine.extra("water_mb_t"));
                    case 18 -> g.hint();
                    case 19 -> g.modules();
                    default -> 0;
                };
            }

            @Override
            public void set(int i, int v) { }

            @Override
            public int getCount() { return com.sqc.nuclearsq.greenhouse.GreenhouseMenu.DATA; }
        };
    }

    private ContainerData quarryData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                QuarryCore q = quarry;
                boolean area = q.min() != null;
                int mined = q.mined(), fe = energy == null ? 0 : energy.getEnergyStored(), max = energy == null ? 0 : energy.getMaxEnergyStored();
                return switch (i) {
                    case 0 -> formed ? java.util.Arrays.asList(STATES).indexOf(stateKey()) : -1;
                    case 1 -> area ? q.max().getX() - q.min().getX() - 1 : 0;
                    case 2 -> area ? q.max().getZ() - q.min().getZ() - 1 : 0;
                    case 3 -> area ? (q.phase() == QuarryCore.MINE ? q.layerY() : q.top() - 1) : 0;
                    case 4 -> mined >>> 16;
                    case 5 -> mined & 0xFFFF;
                    case 6 -> fe >>> 16;
                    case 7 -> fe & 0xFFFF;
                    case 8 -> max >>> 16;
                    case 9 -> max & 0xFFFF;
                    case 10 -> machine.extra("max_chips");
                    case 11 -> enabled ? 1 : 0;
                    case 12 -> q.phase() == QuarryCore.FILL ? 2 : q.canFill() ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int i, int v) { }

            @Override
            public int getCount() { return com.sqc.nuclearsq.quarry.QuarryMenu.DATA; }
        };
    }

    private int containment() {
        passThrough("feedwater_in", "feedwater_out");
        passThrough("wet_steam_in", "wet_steam_out");
        passThrough("relief_in", "relief_out");
        passThrough("hpi_in", "hpi_out");
        passThrough("emc_in", "emc_out");
        passThrough("hyd_in", "hyd_out");
        passThrough("treatment_in", "treatment_out");
        powered = enabled && usePower();
        return powered ? 1 : 0;
    }

    private void plume(net.minecraft.server.level.ServerLevel sl, double load) {
        BlockPos top = structure().world(worldPosition, Math.max(formedRot, 0), machine.w / 2, machine.h - 1, machine.d / 2);
        boolean xl = machine == BigMachine.COOLING_TOWER_XL, stack = machine == BigMachine.VENT_STACK;
        int count = (int) Math.round((xl || stack ? 2.0 : 1.0) * (0.6 + 1.4 * load));
        for (int i = Math.max(1, count); i > 0; i--) {
            double a = sl.random.nextDouble() * Math.PI * 2, d = Math.sqrt(sl.random.nextDouble()) * machine.w * (stack ? 0.17 : 0.22);
            double rise = (xl || stack ? 0.34 : 0.17) * (0.85 + 0.3 * sl.random.nextDouble());
            DriveCore.far(sl, com.sqc.nuclearsq.registry.ModParticles.COOLING_STEAM.get(),
                    top.getX() + 0.5 + Math.cos(a) * d, top.getY() + 1.0, top.getZ() + 0.5 + Math.sin(a) * d,
                    Math.cos(a) * 0.012 + 0.03, rise, Math.sin(a) * 0.012 + 0.012);
        }
    }

    private int passThrough(String from, String to) {
        FluidTank in = tanks.get(from), out = tanks.get(to);
        if (in == null || out == null || in.isEmpty()) return 0;
        FluidStack fs = in.getFluid().copy();
        int n = out.fill(fs, IFluidHandler.FluidAction.EXECUTE);
        if (n > 0) in.drain(n, IFluidHandler.FluidAction.EXECUTE);
        return n;
    }

    private void setSignal(String port, int value) {
        BigMachine.Port p = machine.port(port);
        BlockPos pos = p == null ? null : portPos(p);
        if (pos != null && level.getBlockEntity(pos) instanceof BigPortBlockEntity be) be.setSignal(value);
    }

    @Override
    public int acceptShaft(BlockPos coupling, int fe, float speed, boolean simulate) {
        if (machine != BigMachine.SHAFT_GENERATOR || !formed || !enabled || energy == null || fe <= 0) return 0;
        if (!structure().world(worldPosition, formedRot, machine.ax, machine.ay, machine.az - 1).equals(coupling)) return 0;
        int eff = Math.max(1, machine.extra("efficiency_pct"));
        int take = (int) Math.min(fe, (energy.getMaxEnergyStored() - energy.getEnergyStored()) * 100L / eff);
        if (take <= 0) return 0;
        if (!simulate) {
            energy.add(take * eff / 100);
            shaftIn += take;
            setChanged();
        }
        return take;
    }

    private void pushOutputs() {
        lastOut = 0;
        for (BigMachine.Port p : machine.ports) {
            if (p.kind() == BigPortKind.ENERGY && battery != null) {
                if (battery.isOutput(p)) pushBattery(p);
                continue;
            }
            if (p.kind() == BigPortKind.ENERGY && fusion != null) {
                if (!p.in()) pushEnergy(p, fusion.out());
                continue;
            }
            if (p.kind() == BigPortKind.ENERGY && !p.in() && energy != null && energy.getEnergyStored() > 0) {
                pushEnergy(p, energy);
                continue;
            }
            if (p.kind() == BigPortKind.ITEM && !p.in() && items != null) {
                pushItems(p);
                continue;
            }
            if (p.in() || !p.kind().isFluid()) continue;
            FluidTank t = tanks.get(machine.isStorageTank() ? "fluid_in" : p.name());
            if (t == null || t.isEmpty()) continue;
            BlockPos pos = portPos(p);
            if (pos == null) continue;
            int left = machine == BigMachine.CONTAINMENT || machine == BigMachine.CONTROL_ROD_DRIVE ? Integer.MAX_VALUE : rate(p);
            for (Direction dir : Direction.values()) {
                if (left <= 0 || t.isEmpty()) break;
                BlockPos n = pos.relative(dir);
                BlockEntity nb = level.getBlockEntity(n);
                if (nb instanceof BigPortBlockEntity || nb instanceof BigMachineBlockEntity) continue;
                IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, n, dir.getOpposite());
                if (h == null) continue;
                FluidStack out = t.drain(left, IFluidHandler.FluidAction.SIMULATE);
                int took = h.fill(out, IFluidHandler.FluidAction.EXECUTE);
                if (took > 0) {
                    t.drain(took, IFluidHandler.FluidAction.EXECUTE);
                    left -= took;
                    moved(p.name(), took);
                }
            }
        }
    }

    private void pushItems(BigMachine.Port p) {
        if (ticks % 20 != 0) return;
        IItemHandler src = itemsAt(p.name());
        BlockPos pos = portPos(p);
        if (src == null || pos == null) return;
        for (Direction dir : Direction.values()) {
            BlockPos n = pos.relative(dir);
            if (level.getBlockEntity(n) instanceof BigPortBlockEntity || level.getBlockEntity(n) instanceof BigMachineBlockEntity) continue;
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, n, dir.getOpposite());
            if (h == null) continue;
            for (int slot = 0; slot < src.getSlots(); slot++) {
                ItemStack st = src.extractItem(slot, 64, true);
                if (st.isEmpty()) continue;
                int moved = st.getCount() - net.neoforged.neoforge.items.ItemHandlerHelper.insertItem(h, st, false).getCount();
                if (moved > 0) src.extractItem(slot, moved, false);
            }
        }
    }

    private void pushEnergy(BigMachine.Port p, MachineEnergy src) {
        BlockPos pos = portPos(p);
        if (pos == null) return;
        int left = machine == BigMachine.CONTAINMENT ? Integer.MAX_VALUE : p.rate();
        int keep = machine == BigMachine.CONTAINMENT ? use() * HULL_RESERVE_TICKS : 0;
        for (Direction dir : Direction.values()) {
            if (left <= 0 || src.getEnergyStored() <= keep) break;
            BlockPos n = pos.relative(dir);
            BlockEntity nb = level.getBlockEntity(n);
            if (nb instanceof BigMachineBlockEntity || nb instanceof BigPortBlockEntity pb && pb.findController() == this) continue;
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, n, dir.getOpposite());
            if (target == null || target == src || !target.canReceive()) continue;
            int took = target.receiveEnergy(Math.min(left, src.getEnergyStored() - keep), false);
            if (took > 0) {
                src.drain(took);
                left -= took;
                lastOut += took;
            }
        }
    }

    private void pushBattery(BigMachine.Port p) {
        BlockPos pos = portPos(p);
        if (pos == null) return;
        for (Direction dir : Direction.values()) {
            int left = battery.budget(p);
            if (left <= 0) break;
            BlockPos n = pos.relative(dir);
            BlockEntity nb = level.getBlockEntity(n);
            if (nb instanceof BigMachineBlockEntity || nb instanceof BigPortBlockEntity pb && pb.findController() == this) continue;
            if (nb instanceof com.sqc.nuclearsq.transport.ConduitBlockEntity c && (c.dist() >= com.sqc.nuclearsq.transport.ConduitBlockEntity.FAR || c.toBattery() && c.dist() >= com.sqc.nuclearsq.transport.ConduitBlockEntity.needFor(battery.store().getEnergyStored(), battery.store().getMaxEnergyStored()))) continue;
            if (nb instanceof com.sqc.nuclearsq.transport.ConduitBlockEntity c && c.toBattery()) left = Math.min(left, balance(c.target()));
            if (left <= 0) continue;
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, n, dir.getOpposite());
            if (target == null || !target.canReceive()) continue;
            battery.took(p, target.receiveEnergy(left, false));
        }
    }

    private int balance(@Nullable IEnergyStorage other) {
        if (other == null) return 0;
        long e1 = battery.store().getEnergyStored(), c1 = Math.max(1, battery.store().getMaxEnergyStored());
        long e2 = other.getEnergyStored(), c2 = Math.max(1, other.getMaxEnergyStored());
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, (e1 * c2 - e2 * c1) / (c1 + c2) / 4));
    }

    public boolean enabled() { return enabled; }
    @Nullable public FusionCore fusion() { return fusion; }

    public void setBurn(int percent) {
        if (fusion == null) return;
        fusion.setBurn(percent);
        setChanged();
    }
    public boolean manual() { return manual; }

    public void setEnabled(boolean value) {
        enabled = value;
        setChanged();
    }

    public void setManual(boolean value) {
        manual = value;
        setChanged();
    }

    public void dumpTank(int portIndex) {
        if (portIndex < 0 || portIndex >= machine.ports.size()) return;
        FluidTank t = tanks.get(machine.ports.get(portIndex).name());
        if (t != null) t.setFluid(FluidStack.EMPTY);
        setChanged();
    }

    public void openRack(net.minecraft.server.level.ServerPlayer sp) {
        if (rack == null) return;
        sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new com.sqc.nuclearsq.storage.ServerRackMenu(id, inv,
                worldPosition, rack.drives(), com.sqc.nuclearsq.storage.ServerRackMenu.data(this), rack.isPatternRack()),
                Component.translatable("gui.nuclearsq.storage.rack." + machine.id)), buf -> {
            buf.writeBlockPos(worldPosition);
            buf.writeVarInt(rack.slots());
            buf.writeBoolean(rack.isPatternRack());
        });
    }

    public void openAssembler(net.minecraft.server.level.ServerPlayer sp) {
        if (assembler == null || level == null) return;
        assembler.updatePreview(level);
        sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new com.sqc.nuclearsq.storage.ComponentAssemblerMenu(id, inv,
                worldPosition, assembler, com.sqc.nuclearsq.storage.ComponentAssemblerMenu.data(this)),
                Component.translatable(getBlockState().getBlock().getDescriptionId())), buf -> buf.writeBlockPos(worldPosition));
    }

    public void setRecipeLock(int index) {
        if (crafter == null || level == null) return;
        crafter.setLock(level, index);
        setChanged();
    }

    public int fillRecipe(net.minecraft.world.entity.player.Player p, boolean all) {
        if (crafter == null || items == null || level == null || crafter.lockIndex() <= 0) return 0;
        var rm = level.getRecipeManager();
        var ids = com.sqc.nuclearsq.progression.MachineRecipes.ids(machine, rm);
        if (crafter.lockIndex() > ids.size()) return 0;
        var r = rm.byKey(ids.get(crafter.lockIndex() - 1)).map(net.minecraft.world.item.crafting.RecipeHolder::value).orElse(null);
        if (r == null) return 0;
        int moved = com.sqc.nuclearsq.progression.MachineRecipes.fill(items,
                com.sqc.nuclearsq.progression.MachineRecipes.needs(r, items.getSlots(), level.registryAccess()), p.getInventory().items, all);
        if (moved > 0) p.getInventory().setChanged();
        return moved;
    }

    public void openCrafter(net.minecraft.server.level.ServerPlayer sp) {
        if (crafter == null || items == null && !machine.isSpentFuelRack()) return;
        sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new BigCrafterMenu(id, inv, worldPosition, machine,
                items, BigCrafterMenu.data(this)), Component.translatable(getBlockState().getBlock().getDescriptionId())), buf -> {
            buf.writeBlockPos(worldPosition);
            buf.writeVarInt(machine.ordinal());
        });
    }

    public void openRbmkPlant(net.minecraft.server.level.ServerPlayer sp) {
        sp.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new RbmkPlantMenu(id, inv, worldPosition, machine,
                rbmkPlant.input(), rbmkPlant.output(), RbmkPlantMenu.data(this), true), Component.translatable(getBlockState().getBlock().getDescriptionId())), buf -> {
            buf.writeBlockPos(worldPosition);
            buf.writeVarInt(machine.ordinal());
        });
    }

    public void openMachineTerminal(net.minecraft.server.level.ServerPlayer sp) {
        if (battery != null) {
            DeviceMenu.open(sp, worldPosition, DeviceMenu.BIG_BATTERY, battery.menuData(machine),
                    Component.translatable(getBlockState().getBlock().getDescriptionId()));
            return;
        }
        DeviceMenu.open(sp, worldPosition, DeviceMenu.BIG, machineData(), Component.translatable(getBlockState().getBlock().getDescriptionId()));
    }

    private ContainerData machineData() {
        return new ContainerData() {
            @Override
            public int get(int i) {
                if (substation != null && i >= FUSION_DATA + 6 && i < FUSION_DATA + 8) {
                    return i == FUSION_DATA + 6 ? substation.feedPermille() : substation.supplyPermille();
                }
                if (substation != null && i >= FUSION_DATA && i < FUSION_DATA + 6) {
                    int v = i < FUSION_DATA + 2 ? substation.inRate() : i < FUSION_DATA + 4 ? substation.outRate() : substation.lineInRate();
                    return (i - FUSION_DATA) % 2 == 0 ? DeviceMenu.lo(v) : DeviceMenu.hi(v);
                }
                if (machine == BigMachine.EMERGENCY_DIESEL && i >= FUSION_DATA && i < FUSION_DATA + 2) {
                    return i == FUSION_DATA ? dieselBat + 1 : dieselRampPct();
                }
                if (fusion != null && i >= FUSION_EXTRA) {
                    return switch (i - FUSION_EXTRA) {
                        case 0 -> fusion.chargePermille();
                        case 1 -> DeviceMenu.lo(fusion.lastDraw());
                        case 2 -> DeviceMenu.hi(fusion.lastDraw());
                        case 3 -> fusion.burnLeft();
                        default -> (int) Math.min(0xFFFF, fusion.ignitionCost() / 1_000_000);
                    };
                }
                if (i >= TERM_PORTS) {
                    int k = i - TERM_PORTS, pi = k / PORT_VALUES;
                    if (machine == BigMachine.FUSION_REACTOR) pi = pi < FUSION_PORTS.length ? FUSION_PORTS[pi] : Integer.MAX_VALUE;
                    if (pi >= machine.ports.size()) return 0;
                    if (k % PORT_VALUES == 5) return portLink(machine.ports.get(pi).name());
                    if (k % PORT_VALUES == 6) return Math.min(0xFFFF, portFlow(machine.ports.get(pi).name()));
                    FluidTank t = tanks.get(machine.ports.get(pi).name());
                    if (t == null) return 0;
                    return switch (k % PORT_VALUES) {
                        case 0 -> DeviceMenu.lo(t.getFluidAmount());
                        case 1 -> DeviceMenu.hi(t.getFluidAmount());
                        case 2 -> DeviceMenu.lo(t.getCapacity());
                        case 3 -> DeviceMenu.hi(t.getCapacity());
                        default -> t.isEmpty() ? 0 : net.minecraft.core.registries.BuiltInRegistries.FLUID.getId(t.getFluid().getFluid());
                    };
                }
                return switch (i) {
                    case 0 -> formed ? 1 : 0;
                    case 1 -> running ? 1 : 0;
                    case 2 -> enabled ? 1 : 0;
                    case 3 -> java.util.Arrays.asList(STATES).indexOf(level == null ? "idle" : stateKey());
                    case 4 -> machine == BigMachine.PRESSURIZER ? Math.round(pressure) : fusion != null ? fusion.temperature() : lastMb;
                    case 5 -> isGenerator() ? lastOut : energy == null ? 0 : Math.round(100f * energy.getEnergyStored() / Math.max(1, energy.getMaxEnergyStored()));
                    case 6 -> powered ? 1 : 0;
                    case 7 -> signalIn;
                    case 8 -> signalOut;
                    case 9 -> rbmkPlant != null ? rbmkPlant.status() : plant != null ? plant.status() : hasWear() ? (tubeLeak() ? 1 : 0) : fusion != null ? fusion.burnSetting() : machine == BigMachine.PRESSURIZER ? boronTarget : machine == BigMachine.EMERGENCY_DIESEL ? dieselMode : manual ? 1 : 0;
                    case 10 -> matched;
                    case 11 -> total;
                    case 12 -> machine.ordinal();
                    case 13 -> {
                        int used = 0;
                        if (items != null) for (int s = 0; s < items.getSlots(); s++) if (!items.getStackInSlot(s).isEmpty()) used++;
                        yield used;
                    }
                    case 14 -> rbmkPlant != null ? (machine.isRbmkPool() ? rbmkPlant.maxCoolSeconds() : rbmkPlant.progressPercent()) : plant != null ? plant.progressPercent() : hasWear() ? wearPercent() : fusion != null ? fusion.wearPercent() : machine == BigMachine.PRESSURIZER ? coreBoron + 1 : machine == BigMachine.EMERGENCY_DIESEL ? dieselOn() * 128 + dieselOff() : level != null && triggered() ? 1 : 0;
                    case FUSION_DATA -> DeviceMenu.lo(fusion == null ? lastMb : fusion.lastNet());
                    case FUSION_DATA + 1 -> DeviceMenu.hi(fusion == null ? lastMb : fusion.lastNet());
                    case FUSION_DATA + 2 -> fusion == null ? flow : Math.min(100, 100 * fusion.wallHeat() / Math.max(1, machine.extra("wall_heat_max")));
                    case FUSION_DATA + 3 -> fusion == null ? 0 : fusion.ignitionPercent();
                    case FUSION_DATA + 4 -> fusion == null ? 0 : fusion.burnNow();
                    case FUSION_DATA + 5 -> fusion != null && fusion.ddMode() && fusion.burning() ? 1 : 0;
                    case FUSION_DATA + 6 -> fusion == null ? 0 : fusion.phase();
                    case FUSION_DATA + 7 -> machine == BigMachine.SOLAR_FIELD && energy != null ? Math.round(1000f * energy.getEnergyStored() / Math.max(1, energy.getMaxEnergyStored())) : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int i, int v) { }

            @Override
            public int getCount() { return DeviceMenu.count(DeviceMenu.BIG); }
        };
    }

    public void sendStatus(Player player) {
        String k = "message.nuclearsq.big.";
        player.sendSystemMessage(Component.translatable(k + "title", Component.translatable(getBlockState().getBlock().getDescriptionId()),
                matched, total));
        if (!formed) {
            player.sendSystemMessage(Component.translatable(k + "incomplete"));
            return;
        }
        player.sendSystemMessage(Component.translatable(k + "state." + stateKey()));
        if (quarry != null && quarry.min() != null) player.sendSystemMessage(Component.translatable("message.nuclearsq.quarry.progress", quarry.max().getX() - quarry.min().getX() - 1, quarry.max().getZ() - quarry.min().getZ() - 1, quarry.phase() == QuarryCore.MINE ? quarry.layerY() : quarry.top() - 1, quarry.mined()));
        if (quarry != null) player.sendSystemMessage(Component.translatable("message.nuclearsq.quarry.chips", quarry.chip(com.sqc.nuclearsq.quarry.QuarryModule.SPEED),
                quarry.chip(com.sqc.nuclearsq.quarry.QuarryModule.ENERGY), quarry.chip(com.sqc.nuclearsq.quarry.QuarryModule.FORTUNE),
                quarry.chip(com.sqc.nuclearsq.quarry.QuarryModule.OUTPUT), machine.extra("max_chips")));
        if (machine.isSpentFuelRack()) player.sendSystemMessage(rackLine());
        if (substation != null) {
            player.sendSystemMessage(Component.translatable(k + "substation", substation.targets().size(), substation.networkNodes(),
                    substation.inRate(), substation.lineRateNow(), substation.outRate()));
            player.sendSystemMessage(Component.translatable(k + "substation_buffers", substation.feed(), substation.supply(), substation.lineRate()));
        }
        for (BigMachine.Port p : machine.ports) player.sendSystemMessage(portLine(p));
    }

    private void windTick() {
        if (level == null) return;
        BlockPos hub = structure().world(worldPosition, Math.max(formedRot, 0), machine.extra("hub_x"), machine.extra("hub_y"), machine.extra("hub_z"));
        if (!com.sqc.nuclearsq.power.WindMath.hasWind(level) || com.sqc.nuclearsq.power.WindMath.covered(level, structure().world(worldPosition, Math.max(formedRot, 0), machine.extra("hub_x"), machine.h - 1, machine.extra("hub_z")))) {
            windRate = 0;
            windHeightPct = windSurroundPct = windGustPct = 0;
            return;
        }
        if (ticks % 100 == 0 || windSurroundPct == 0) {
            windOpen = com.sqc.nuclearsq.power.WindMath.openness(level, hub, machine.extra("ray_range"), machine.extra("ray_skip"));
        }
        float height = com.sqc.nuclearsq.power.WindMath.height(hub.getY());
        float surround = com.sqc.nuclearsq.power.WindMath.surround(windOpen);
        float wind = com.sqc.nuclearsq.power.WindMath.wind(level, level.getGameTime());
        windHeightPct = Math.round(height * 100);
        windSurroundPct = Math.round(surround * 100);
        windGustPct = Math.round(wind * 100);
        windRate = com.sqc.nuclearsq.power.WindMath.rate(machine.extra("fe_per_tick_peak"), height, surround, wind);
    }

    public String stateKey() {
        if (rbmk != null) return rbmk.stateKey();
        if (machine.isRbmkModule()) return rbmkLink != null ? "running" : "unconnected";
        if (!enabled && machine != BigMachine.CONTROL_ROD_DRIVE) return "off";
        if (machine == BigMachine.EMERGENCY_DIESEL) return dieselState();
        if (fusion != null) {
            String r = fusion.state();
            return !r.isEmpty() ? r : fusion.phase() == FusionCore.HEATING ? "heating" : fusion.burning() ? "plasma" : "idle";
        }
        if (energy != null && !powered && !(machine.isEmergency() && !emergencyActive())) return "no_power";
        if (machine.isEmergency() && !emergencyActive()) return "standby";
        if (residueFull()) return "residue_full";
        if (breeder != null) {
            if (breeder.leak()) return "sodium_leak";
            if (breeder.noSodium()) return "no_sodium";
            if (breeder.noDriver() && !running) return "no_driver";
        }
        if (machine == BigMachine.STEAM_GENERATOR && tubeLeak) return "tube_leak";
        if (machine == BigMachine.STEAM_GENERATOR && tank("primary_hot_in").isEmpty() && !running) return "no_primary";
        if (machine == BigMachine.PRESSURIZER && venting) return "venting";
        if ((machine.isPump() || machine == BigMachine.PRESSURIZER) && noReactor) return "no_reactor";
        if (machine == BigMachine.PRESSURIZER && pressure < PRESSURE_LOW) return "low_pressure";
        if (machine == BigMachine.SHAFT_GENERATOR && !running) return "no_shaft";
        if (machine == BigMachine.SOLAR_FIELD && !running) return "no_sun";
        if (machine.isWind() && !running) return "no_wind";
        if (quarry != null && !"running".equals(quarry.state()) && !"no_power".equals(quarry.state())) return quarry.state();
        if (plant != null && plantState() != null) return plantState();
        if (rbmkPlant != null && rbmkPlantState() != null) return rbmkPlantState();
        if (greenhouse != null && ("no_water".equals(greenhouse.state()) || "output_full".equals(greenhouse.state()))) return greenhouse.state();
        if (pen != null && !"running".equals(pen.state())) return pen.state();
        if (!running && missingLink()) return "unconnected";
        return running ? "running" : "idle";
    }

    @Nullable
    private String rbmkPlantState() {
        return switch (rbmkPlant.status()) {
            case RbmkPlant.NO_PART -> "no_part";
            case RbmkPlant.NO_FUEL -> "no_fuel";
            case RbmkPlant.PICKUP -> "rbmk_pickup";
            case RbmkPlant.OUTPUT_FULL -> "output_full";
            case RbmkPlant.HOT -> "rbmk_hot";
            case RbmkPlant.NO_INSERT -> "rbmk_no_insert";
            case RbmkPlant.MISPLACED -> "rbmk_misplaced";
            case RbmkPlant.NO_WATER -> "no_water";
            case RbmkPlant.COOLING -> "rbmk_cooling";
            case RbmkPlant.COOLED -> "rbmk_cooled";
            default -> null;
        };
    }

    @Nullable
    private String plantState() {
        return switch (plant.status()) {
            case RodPlant.NO_HULLS -> "no_hulls";
            case RodPlant.NO_DOCKER -> "no_docker";
            case RodPlant.NO_FUEL -> "no_fuel";
            case RodPlant.BLOCKED -> plant.making() ? "rod_pickup" : "rod_misplaced";
            case RodPlant.OUTPUT_FULL -> "output_full";
            case RodPlant.HOT -> "rod_hot";
            case RodPlant.READY -> "rod_ready";
            case RodPlant.NO_ROD -> "no_rod";
            case RodPlant.LIFTING -> "rod_moving";
            default -> null;
        };
    }

    public Component portLine(BigMachine.Port p) {
        Component line = portLineBase(p);
        int link = machine.showsFlow() ? portLink(p.name()) : LINK_NONE;
        if (link == LINK_MISSING) return line.copy().append(Component.translatable("message.nuclearsq.big.unlinked").withStyle(net.minecraft.ChatFormatting.RED));
        if (link == LINK_OK && p.kind().isFluid()) return line.copy().append(Component.translatable("message.nuclearsq.big.flow", portFlow(p.name())));
        return line;
    }

    private Component portLineBase(BigMachine.Port p) {
        String k = "message.nuclearsq.big.";
        Component name = Component.translatable("port.nuclearsq." + machine.id + "." + p.name());
        FluidTank t = tanks.get(p.name());
        if (t != null) {
            Component fluid = t.isEmpty() ? Component.translatable(k + "empty") : t.getFluid().getHoverName();
            Component line = Component.translatable(k + "fluid", name, t.getFluidAmount(), t.getCapacity(), fluid, rate(p));
            return machine == BigMachine.INTAKE_PUMP && formed && !intakeWet ? line.copy().append(Component.translatable(k + "dry")) : line;
        }
        return switch (p.kind()) {
            case ENERGY -> energy == null ? name : machine == BigMachine.CONTAINMENT ? Component.translatable(k + "energy_pass", name, energy.getEnergyStored(), energy.getMaxEnergyStored(), lastOut) : isGenerator() ? Component.translatable(k + "energy_gen", name, lastOut, generatorPeak())
                    : Component.translatable(k + "energy", name, energy.getEnergyStored(),
                    energy.getMaxEnergyStored(), use());
            case SIGNAL -> Component.translatable(k + "signal", name, p.in() ? signalIn : signalOut,
                    machine == BigMachine.CONTROL_ROD_DRIVE ? Component.translatable(k + "rods", rod, ROD_MAX) : Component.empty());
            case ITEM -> {
                int used = 0;
                if (items != null) for (int i = 0; i < items.getSlots(); i++) if (!items.getStackInSlot(i).isEmpty()) used++;
                yield Component.translatable(k + "items", name, used, p.slots());
            }
            default -> name;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (exo != null) exo.save(tag, registries);
        if (bays != null) tag.put("bays", bays.save(registries));
        tag.putInt("hiddenRot", hiddenRot);
        if (bands >= 0) tag.putInt("bands", bands);
        if (flow > 0) tag.putInt("flow", flow);
        tag.putInt("rod", rod);
        tag.putInt("rodTarget", target);
        tag.putBoolean("terminalMode", terminalMode);
        tag.putInt("channel", channel);
        tag.putBoolean("enabled", enabled);
        if (machine == BigMachine.EMERGENCY_DIESEL) {
            tag.putInt("diesel_mode", dieselMode);
            tag.putInt("diesel_on", dieselOn());
            tag.putInt("diesel_off", dieselOff());
        }
        tag.putBoolean("manual", manual);
        if (machine == BigMachine.STEAM_GENERATOR) {
            tag.putBoolean("tube_leak", tubeLeak);
            tag.putInt("wear", wearSec);
        }
        if (breeder != null) {
            CompoundTag b = new CompoundTag();
            breeder.save(b);
            tag.put("breeder", b);
        }
        if (fusion != null) fusion.save(tag);
        if (sepAcc > 0) tag.putInt("sepAcc", sepAcc);
        if (machine == BigMachine.PRESSURIZER) {
            tag.putFloat("pressure", pressure);
            tag.putBoolean("venting", venting);
        }
        for (int i = 0; i < shafts.length; i++) tag.put("shaft" + i, shafts[i].save());
        if (machine.isSpentFuelRack()) for (int i = 0; i < released.length; i++) if (released[i]) tag.putBoolean("released" + i, true);
        CompoundTag tk = new CompoundTag();
        tanks.forEach((n, t) -> tk.put(n, t.writeToNBT(registries, new CompoundTag())));
        tag.put("tanks", tk);
        if (machine.isStorageTank()) tag.putBoolean("tank2", true);
        if (machine == BigMachine.MAIN_COOLANT_PUMP) tag.putBoolean("pump2", true);
        if (com.sqc.nuclearsq.kit.LegacyAssembler.handles(machine)) tag.putBoolean("asm2", true);
        if (machine == BigMachine.FOUNDRY) tag.putBoolean("foundry3", true);
        if (com.sqc.nuclearsq.kit.LegacyPorts.handles(machine)) tag.putBoolean("ports3", true);
        if (com.sqc.nuclearsq.kit.LegacyPortMoves.handles(machine)) tag.putBoolean("ports4", true);
        if (machine.isWind() && !legacyWind) tag.putBoolean("windGap", true);
        tag.putBoolean("shell5", true);
        if (machine == BigMachine.CONTROL_ROD_DRIVE) tag.putBoolean("rods2", true);
        if (machine == BigMachine.CONTROL_ROD_DRIVE) tag.putBoolean("rods3", true);
        if (energy != null) tag.putInt("fe", energy.getEnergyStored());
        if (items != null && assembler == null) tag.put("items", items.serializeNBT(registries));
        if (crafter != null) tag.put("crafter", crafter.save(registries));
        if (desk != null) tag.put("desk", desk.save(registries));
        if (battery != null) tag.put("battery", battery.save());
        if (rack != null) tag.put("rack", rack.save(registries));
        if (cluster != null) tag.put("cluster", cluster.save(registries));
        if (owner != null) tag.putUUID("owner", owner);
        if (!access.grants().isEmpty()) tag.put("access", access.save());
        if (assembler != null) tag.put("assembler", assembler.save(registries));
        if (disposed > 0) tag.putLong("disposed", disposed);
        if (residueAcc > 0) tag.putInt("residueAcc", residueAcc);
        if (wasteAcc > 0) tag.putInt("wasteAcc", wasteAcc);
        tag.putInt("cherenkov", cherenkov);
        if (machine == BigMachine.CONTAINMENT) {
            tag.putBoolean("doorOpen", doorOpen);
            tag.putBoolean("doorPowered", doorPowered);
        }
        if (core != null) core.save(tag);
        if (rbmk != null) rbmk.save(tag);
        if (rbmkDesk != null) tag.put("rbmk_desk", rbmkDesk.save());
        if (quarry != null) quarry.save(tag, registries);
        if (greenhouse != null) greenhouse.save(tag, registries);
        if (pen != null) {
            pen.save(tag, registries);
            tag.putBoolean("gateOpen", doorOpen);
        }
        if (plant != null) tag.put("rod_plant", plant.save(registries));
        if (rbmkPlant != null) tag.put("rbmk_plant", rbmkPlant.save(registries));
        if (substation != null) {
            CompoundTag st = new CompoundTag();
            substation.save(st);
            tag.put("substation", st);
        }
        if (machine == BigMachine.EMERGENCY_COOLING) tag.putInt("boron_stock", boronStock);
        if (machine == BigMachine.PRESSURIZER) tag.putInt("boron_target", boronTarget);
        if (machine == BigMachine.CONTROL_ROD_DRIVE) {
            tag.putInt("moderator", moderator);
            tag.putInt("cooler", cooler);
        }
        if (machine == BigMachine.CONTROL_ROD_DRIVE || machine == BigMachine.STEAM_GENERATOR) {
            tag.putFloat("vesselTemp", vesselTemp);
            tag.putFloat("vesselAcc", vesselAcc);
            tag.putFloat("preheatAcc", preheatAcc);
            for (int i = 0; i < vesselBurn.length; i++) tag.putFloat("vesselBurn" + i, vesselBurn[i]);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("bands")) bands = tag.getInt("bands");
        if (tag.contains("geo")) {
            CompoundTag g = tag.getCompound("geo");
            boolean wasFormed = formed;
            int wasRot = formedRot;
            formed = g.getBoolean("formed");
            formedRot = g.getInt("rot");
            if (g.contains("bands")) bands = g.getInt("bands");
            if (machine.chunkBaked() && level != null && level.isClientSide && (wasFormed != formed || wasRot != formedRot)) {
                com.sqc.nuclearsq.machine.big.client.ChunkMachines.forget(worldPosition);
            }
            running = g.getBoolean("running");
            fission = g.getBoolean("fission");
            blocked = g.getBoolean("blocked");
            rod = g.getInt("rod");
            rodFault = g.getBoolean("rodFault");
            vesselDry = g.getBoolean("vesselDry");
            cherenkov = g.getInt("cherenkov");
            doorOpen = g.getBoolean("door");
            for (int i = 0; i < shafts.length; i++) shafts[i].readSync(g.getCompound("shaft" + i));
            if (desk != null) desk.load(g.getCompound("desk"), registries);
            charge = g.getInt("charge");
            if (rack != null) rack.readCodes(g.getIntArray("rack"));
            if (crafter != null && g.contains("particle")) crafter.readParticleSync(g.getCompound("particle"), registries);
            if (g.contains("solder")) solder.load(g.getCompound("solder"));
            if (substation != null) substation.loadLinks(g.getCompound("grid"));
            if (exo != null) exo.readPieceSync(g.get("exo"), registries);
            if (bays != null) bays.load(g.getCompound("bays"), registries);
            if (quarry != null) quarry.readSync(g.getCompound("quarry"));
            if (pen != null) pen.readSync(g.getCompound("pen"), registries);
            shown = g.contains("shown") ? ItemStack.parseOptional(registries, g.getCompound("shown")) : ItemStack.EMPTY;
            rbmkView = g.getByteArray("rbmkv");
            rbmkSink = g.getLongArray("rbmks");
            rbmkJump = g.contains("rbmkj") ? g.getLong("rbmkj") : -1;
            rbmkFuel = g.getByteArray("rbmkf");
            poolView = g.getByteArray("rbmkp");
            if (rbmkPlant != null && g.contains("rbmka")) rbmkPlant.readAnim(g.getCompound("rbmka"));
            rbmkDeskView = g.contains("rbmkd") ? new RbmkDesk.View(g.getCompound("rbmkd")) : null;
            return;
        }
        if (exo != null) exo.load(tag, registries);
        if (bays != null && tag.contains("bays")) bays.load(tag.getCompound("bays"), registries);
        legacyBuffer = machine == BigMachine.STORAGE_TANK_SMALL && !tag.contains("tank2");
        legacyPump = machine == BigMachine.MAIN_COOLANT_PUMP && !tag.contains("pump2");
        legacyPorts = com.sqc.nuclearsq.kit.LegacyPorts.handles(machine) && !tag.contains("ports3");
        legacyAssembler = com.sqc.nuclearsq.kit.LegacyAssembler.handles(machine) && !tag.contains("asm2");
        legacyFoundry = machine == BigMachine.FOUNDRY && tag.contains("asm2") && !tag.contains("foundry3");
        legacyRods = machine == BigMachine.CONTROL_ROD_DRIVE && !tag.contains("rods2");
        legacyRodPlants = machine == BigMachine.CONTROL_ROD_DRIVE && !tag.contains("rods3");
        legacyPortMoves = com.sqc.nuclearsq.kit.LegacyPortMoves.handles(machine) && !tag.contains("ports4");
        legacyWind = machine.isWind() && !tag.contains("windGap");
        shellClean = !tag.contains("shell5");
        hiddenRot = tag.contains("hiddenRot") ? tag.getInt("hiddenRot") : -1;
        reassert = hiddenRot >= 0;
        doorOpen = tag.getBoolean("doorOpen");
        doorPowered = tag.getBoolean("doorPowered");
        rod = tag.getInt("rod");
        target = tag.getInt("rodTarget");
        terminalMode = tag.getBoolean("terminalMode");
        channel = tag.getInt("channel");
        enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        if (tag.contains("diesel_mode")) {
            dieselMode = Mth.clamp(tag.getInt("diesel_mode"), 0, 2);
            dieselOn = Mth.clamp(tag.getInt("diesel_on"), 0, 95);
            dieselOff = Mth.clamp(tag.getInt("diesel_off"), dieselOn + 5, 100);
        }
        manual = tag.getBoolean("manual");
        if (fusion != null) fusion.load(tag);
        sepAcc = tag.getInt("sepAcc");
        pressure = tag.getFloat("pressure");
        venting = tag.getBoolean("venting");
        tubeLeak = tag.getBoolean("tube_leak");
        wearSec = tag.getInt("wear");
        if (breeder != null) breeder.load(tag.getCompound("breeder"));
        for (int i = 0; i < shafts.length; i++) shafts[i].load(tag.getCompound("shaft" + i));
        for (int i = 0; i < released.length; i++) released[i] = tag.getBoolean("released" + i);
        setFlow(tag.getInt("flow"));
        CompoundTag tk = tag.getCompound("tanks");
        tanks.forEach((n, t) -> {
            t.readFromNBT(registries, tk.getCompound(n));
            if (t.getFluidAmount() > t.getCapacity()) t.getFluid().setAmount(t.getCapacity());
        });
        if (energy != null) energy.setStored(tag.getInt("fe"));
        if (items != null && tag.contains("items")) {
            int size = items.getSlots();
            items.deserializeNBT(registries, tag.getCompound("items"));
            if (items.getSlots() < size) {
                java.util.List<net.minecraft.world.item.ItemStack> old = new java.util.ArrayList<>();
                for (int i = 0; i < items.getSlots(); i++) old.add(items.getStackInSlot(i));
                items.setSize(size);
                for (int i = 0; i < old.size(); i++) items.setStackInSlot(i, old.get(i));
            }
        }
        if (crafter != null) crafter.load(tag.getCompound("crafter"), registries);
        if (desk != null) desk.load(tag.getCompound("desk"), registries);
        if (battery != null) battery.load(tag.getCompound("battery"));
        if (rack != null) rack.load(tag.getCompound("rack"), registries);
        if (cluster != null) cluster.load(tag.getCompound("cluster"), registries);
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        access.load(tag.getCompound("access"));
        if (assembler != null) assembler.load(tag.getCompound("assembler"), registries);
        disposed = tag.getLong("disposed");
        residueAcc = tag.getInt("residueAcc");
        wasteAcc = tag.getInt("wasteAcc");
        cherenkov = tag.contains("cherenkov") ? net.minecraft.util.Mth.clamp(tag.getInt("cherenkov"), 0, com.sqc.nuclearsq.reactor.Cherenkov.MAX)
                : com.sqc.nuclearsq.reactor.Cherenkov.DEFAULT;
        if (core != null) core.load(tag);
        if (rbmk != null) rbmk.load(tag);
        if (rbmkDesk != null) rbmkDesk.load(tag.getCompound("rbmk_desk"));
        if (quarry != null) quarry.load(tag, registries);
        if (greenhouse != null) greenhouse.load(tag, registries);
        if (pen != null) {
            pen.load(tag, registries);
            if (tag.contains("gateOpen")) doorOpen = tag.getBoolean("gateOpen");
        }
        if (plant != null) plant.load(tag.getCompound("rod_plant"), registries);
        if (rbmkPlant != null) rbmkPlant.load(tag.getCompound("rbmk_plant"), registries);
        if (substation != null) substation.load(tag.getCompound("substation"));
        boronStock = Mth.clamp(tag.getInt("boron_stock"), 0, BORON_STOCK_MAX);
        boronTarget = Mth.clamp(tag.getInt("boron_target"), 0, CoreChemistry.BORON_MAX);
        moderator = Mth.clamp(tag.getInt("moderator"), 0, PartStages.MODERATORS.size());
        cooler = Mth.clamp(tag.getInt("cooler"), 0, PartStages.COOLERS.size());
        if (tag.contains("vesselTemp")) vesselTemp = tag.getFloat("vesselTemp");
        vesselAcc = tag.getFloat("vesselAcc");
        preheatAcc = tag.getFloat("preheatAcc");
        for (int i = 0; i < vesselBurn.length; i++) vesselBurn[i] = tag.getFloat("vesselBurn" + i);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag(), g = new CompoundTag();
        g.putBoolean("formed", formed);
        g.putInt("rot", formedRot);
        if (machine == BigMachine.VENT_STACK) g.putInt("bands", bands);
        g.putBoolean("running", running);
        g.putBoolean("fission", fission);
        g.putBoolean("blocked", blocked);
        g.putInt("rod", rod);
        g.putBoolean("rodFault", rodFault);
        g.putBoolean("vesselDry", vesselDry);
        g.putInt("cherenkov", cherenkov);
        g.putBoolean("door", doorOpen);
        for (int i = 0; i < shafts.length; i++) g.put("shaft" + i, shafts[i].syncTag());
        if (desk != null) g.put("desk", desk.save(registries));
        if (battery != null || machine.isStorageTank()) g.putInt("charge", chargeLevel());
        if (rack != null) g.putIntArray("rack", rack.codes());
        if (machine == BigMachine.PARTICLE_ASSEMBLER && crafter != null) g.put("particle", crafter.particleSync(registries));
        if (solder.synced()) g.put("solder", solder.save());
        if (substation != null) {
            CompoundTag grid = new CompoundTag();
            substation.saveLinks(grid);
            g.put("grid", grid);
        }
        if (exo != null) g.put("exo", exo.pieceSync(registries));
        if (bays != null) g.put("bays", bays.save(registries));
        if (quarry != null) g.put("quarry", quarry.syncTag());
        if (pen != null) g.put("pen", pen.syncTag(registries));
        if (!shown.isEmpty()) g.put("shown", shown.save(registries));
        if (rbmk != null) {
            g.putByteArray("rbmkv", rbmk.view());
            g.putLongArray("rbmks", rbmk.sinkEnds());
            if (rbmk.jumping() > 0 && level != null) g.putLong("rbmkj", level.getGameTime() - rbmk.jumping());
            g.putByteArray("rbmkf", rbmk.fuelView());
        }
        else if (machine.isRbmkModule()) {
            g.putByteArray("rbmkv", rbmkView);
            RbmkDesk pd = rbmkPanelDesk();
            if (pd != null) g.put("rbmkd", pd.syncTag());
        }
        if (rbmkPlant != null && machine.isRbmkPool()) g.putByteArray("rbmkp", rbmkPlant.poolView());
        if (rbmkPlant != null && !machine.isRbmkPool()) g.put("rbmka", rbmkPlant.animTag());
        tag.put("geo", g);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnimationController.AnimationStateHandler<BigMachineBlockEntity> main = state -> state.setAndContinue(running ? RUNNING : blocked ? BLOCKED : IDLE);
        controllers.add(machine == BigMachine.SOLDER_MACHINE && level != null && level.isClientSide
                ? new com.sqc.nuclearsq.machine.big.client.SolderController(this, main) : new AnimationController<>(this, "main", 10, main));
        if (machine == BigMachine.CONTAINMENT || machine == BigMachine.ANIMAL_PEN) {
            controllers.add(new AnimationController<>(this, "door", 0, state -> {
                boolean open = doorOpen;
                if (doorShown == null) state.getController().setAnimation(open ? DOOR_OPENED : DOOR_CLOSED);
                else if (doorShown != open) state.getController().setAnimation(open ? DOOR_OPENING : DOOR_CLOSING);
                doorShown = open;
                return software.bernie.geckolib.animation.PlayState.CONTINUE;
            }));
        }
        if (machine.isGreenhouse()) {
            controllers.add(new AnimationController<>(this, "door", 0, state -> {
                boolean open = nearDoor(false);
                if (doorShown == null) state.getController().setAnimation(open ? DOOR_OPENED : DOOR_CLOSED);
                else if (doorShown != open) state.getController().setAnimation(open ? DOOR_OPENING : DOOR_CLOSING);
                doorShown = open;
                return software.bernie.geckolib.animation.PlayState.CONTINUE;
            }));
        }
        if (machine == BigMachine.GREENHOUSE_LARGE) {
            controllers.add(new AnimationController<>(this, "back_door", 0, state -> {
                boolean open = nearDoor(true);
                if (backShown == null) state.getController().setAnimation(open ? BACK_OPENED : BACK_CLOSED);
                else if (backShown != open) state.getController().setAnimation(open ? BACK_OPENING : BACK_CLOSING);
                backShown = open;
                return software.bernie.geckolib.animation.PlayState.CONTINUE;
            }));
        }
    }

    private boolean nearDoor(boolean back) {
        if (level == null || formedRot < 0 || !formed) return false;
        BlockPos p = structure().world(worldPosition, formedRot, machine.w / 2, 0, back ? machine.d - 1 : 0);
        return level.hasNearbyAlivePlayer(p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5, 3.0);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() { return geoCache; }
}
