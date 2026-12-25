package com.sqc.nuclearsq.gametest;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.KitRegistry;
import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.machine.big.LoopTestBuild;
import com.sqc.nuclearsq.machine.big.PrimaryPipes;
import com.sqc.nuclearsq.machine.big.RbmkCore;
import com.sqc.nuclearsq.machine.big.RbmkInsert;
import com.sqc.nuclearsq.reactor.FuelSort;
import com.sqc.nuclearsq.registry.ModFluids;
import com.sqc.nuclearsq.transport.ConduitBlock;
import com.sqc.nuclearsq.transport.FlowValveBlock;
import com.sqc.nuclearsq.transport.TransportRegistry;
import com.sqc.nuclearsq.transport.TransportTier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class VentStackTests {
    private VentStackTests() {}

    private static void check(boolean ok, String msg) {
        if (!ok) throw new GameTestAssertException(msg);
    }

    private static MachineKits.Placement at(BigMachine m, BlockPos anchor) {
        return new MachineKits.Placement(MachineKits.def(m.id), anchor, 0);
    }

    private static Set<Long> force(GameTestHelper h, boolean on, MachineKits.Placement... all) {
        Set<Long> chunks = new HashSet<>();
        for (MachineKits.Placement pl : all) for (BlockPos p : pl.footprint()) chunks.add(ChunkPos.asLong(p.getX() >> 4, p.getZ() >> 4));
        for (long c : chunks) h.getLevel().setChunkForced(ChunkPos.getX(c), ChunkPos.getZ(c), on);
        return chunks;
    }

    private static void loaded(GameTestHelper h, Set<Long> chunks) {
        for (long c : chunks) check(h.getLevel().areEntitiesLoaded(c), "Chunks laden noch");
    }

    private static BigMachineBlockEntity be(GameTestHelper h, MachineKits.Placement pl) {
        if (h.getLevel().getBlockEntity(pl.anchor()) instanceof BigMachineBlockEntity b) return b;
        throw new GameTestAssertException(pl.def().id() + " fehlt");
    }

    private static void fill(BigMachineBlockEntity sg) {
        sg.tank("primary_hot_in").fill(new FluidStack(ModFluids.HOT_PRIMARY_WATER.source.get(), 64000), IFluidHandler.FluidAction.EXECUTE);
        sg.tank("feedwater_in").fill(new FluidStack(ModFluids.FEEDWATER.source.get(), 32000), IFluidHandler.FluidAction.EXECUTE);
        sg.tank("primary_cold_out").drain(64000, IFluidHandler.FluidAction.EXECUTE);
    }

    @GameTest(template = "floor", batch = "vent_stack_pwr", timeoutTicks = 1200)
    public static void steamGeneratorVentsOnlyExcess(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(80, 4, 40));
        MachineKits.Placement stack = at(BigMachine.VENT_STACK, a), gen = at(BigMachine.STEAM_GENERATOR, a.offset(0, 0, 30));
        Set<Long> chunks = force(h, true, stack, gen);
        BlockPos joint = a.offset(0, 16, 30);
        Set<BlockPos> pipes = new HashSet<>();
        for (int z = 33; z >= 24; z--) pipes.add(a.offset(0, 16, z));
        for (int y = 16; y >= 1; y--) pipes.add(a.offset(0, y, 24));
        for (int z = 23; z >= 17; z--) pipes.add(a.offset(0, 1, z));
        var pipe = TransportRegistry.PIPES.get(TransportTier.HARDENED).get();
        boolean[] go = {false};
        h.onEachTick(() -> {
            if (go[0]) fill(be(h, gen));
        });
        h.startSequence()
                .thenWaitUntil(() -> loaded(h, chunks))
                .thenExecute(() -> {
                    MachineKits.place(h.getLevel(), stack);
                    MachineKits.place(h.getLevel(), gen);
                    for (BlockPos p : pipes) if (!p.equals(joint)) h.getLevel().setBlockAndUpdate(p, pipe.defaultBlockState());
                    for (BlockPos p : pipes) if (h.getLevel().getBlockState(p).getBlock() instanceof ConduitBlock c) c.refresh(h.getLevel(), p);
                    go[0] = true;
                })
                .thenWaitUntil(() -> check(be(h, stack).isFormed() && be(h, gen).isFormed(), "nicht aufgebaut"))
                .thenWaitUntil(() -> check(be(h, gen).tank("wet_steam_out").getSpace() == 0, "Dampf staut sich nicht"))
                .thenExecuteAfter(100, () -> {
                    check(!be(h, gen).isRunning(), "Dampferzeuger laeuft ohne Abnahme weiter");
                    check(be(h, stack).lastMb() == 0 && !be(h, stack).isRunning(), "Schornstein laeuft ohne Rohr");
                    h.getLevel().setBlockAndUpdate(joint, pipe.defaultBlockState());
                    for (BlockPos p : pipes) if (h.getLevel().getBlockState(p).getBlock() instanceof ConduitBlock c) c.refresh(h.getLevel(), p);
                })
                .thenWaitUntil(() -> {
                    check(be(h, stack).isRunning() && be(h, stack).lastMb() > 0, "Schornstein blaest nicht ab");
                    check(be(h, gen).isRunning(), "Dampferzeuger steht trotz Schornstein");
                    check(be(h, stack).tank("wet_steam_in_2").isEmpty(), "Schornstein zieht Dampf aus dem Rohr");
                })
                .thenExecute(() -> {
                    check(be(h, gen).tank("wet_steam_out").getSpace() < 1280, "Schornstein leert den Dampftank");
                    go[0] = false;
                    for (BlockPos p : pipes) h.getLevel().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                    MachineKits.dismantle(h.getLevel(), stack, false);
                    MachineKits.dismantle(h.getLevel(), gen, false);
                    force(h, false, stack, gen);
                })
                .thenSucceed();
    }

    @GameTest(template = "floor", batch = "vent_stack_valve", timeoutTicks = 600)
    public static void valveOnlyVentsDownstream(GameTestHelper h) {
        BlockPos a = h.absolutePos(new BlockPos(80, 4, 40));
        MachineKits.Placement stack = at(BigMachine.VENT_STACK, a), gen = at(BigMachine.STEAM_GENERATOR, a.offset(0, 0, 30));
        Set<Long> chunks = force(h, true, stack, gen);
        BlockPos joint = a.offset(0, 16, 30);
        Set<BlockPos> pipes = new HashSet<>();
        for (int z = 33; z >= 24; z--) pipes.add(a.offset(0, 16, z));
        for (int y = 16; y >= 1; y--) pipes.add(a.offset(0, y, 24));
        for (int z = 23; z >= 17; z--) pipes.add(a.offset(0, 1, z));
        var pipe = TransportRegistry.PIPES.get(TransportTier.HARDENED).get();
        var valve = TransportRegistry.FLOW_VALVE.get();
        Runnable refresh = () -> {
            for (BlockPos p : pipes) if (h.getLevel().getBlockState(p).getBlock() instanceof ConduitBlock c) c.refresh(h.getLevel(), p);
        };
        h.startSequence()
                .thenWaitUntil(() -> loaded(h, chunks))
                .thenExecute(() -> {
                    MachineKits.place(h.getLevel(), stack);
                    MachineKits.place(h.getLevel(), gen);
                    for (BlockPos p : pipes) if (!p.equals(joint)) h.getLevel().setBlockAndUpdate(p, pipe.defaultBlockState());
                    h.getLevel().setBlockAndUpdate(joint, valve.defaultBlockState().setValue(FlowValveBlock.FACING, Direction.SOUTH));
                    refresh.run();
                })
                .thenWaitUntil(() -> check(be(h, stack).isFormed() && be(h, gen).isFormed(), "nicht aufgebaut"))
                .thenExecuteAfter(5, () -> {
                    check(PrimaryPipes.ventStack(h.getLevel(), be(h, gen)) == null, "Schornstein ueber verkehrt herum eingebautes Ventil gefunden");
                    h.getLevel().setBlockAndUpdate(joint, valve.defaultBlockState().setValue(FlowValveBlock.FACING, Direction.NORTH));
                    refresh.run();
                })
                .thenExecuteAfter(5, () -> {
                    check(PrimaryPipes.ventStack(h.getLevel(), be(h, gen)) == be(h, stack), "Schornstein ueber richtig eingebautes Ventil nicht gefunden");
                    for (BlockPos p : pipes) h.getLevel().setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                    MachineKits.dismantle(h.getLevel(), stack, false);
                    MachineKits.dismantle(h.getLevel(), gen, false);
                    force(h, false, stack, gen);
                })
                .thenSucceed();
    }

    private static int steam(GameTestHelper h, RbmkCore core, boolean desk, boolean room, BigMachineBlockEntity stack) {
        Map<String, FluidTank> tanks = new HashMap<>();
        for (String p : core.L.WATER_IN) {
            FluidTank t = new FluidTank(32000);
            t.setFluid(new FluidStack(ModFluids.FEEDWATER.source.get(), 32000));
            tanks.put(p, t);
        }
        for (String p : core.L.STEAM_OUT) {
            FluidTank t = new FluidTank(32000);
            if (!room) t.setFluid(new FluidStack(ModFluids.WET_STEAM.source.get(), 32000));
            tanks.put(p, t);
        }
        RbmkCore.Desk d = desk ? new RbmkCore.Desk() : null;
        if (desk) d.autoDump = true;
        core.desk(d);
        return core.tick(h.getLevel(), i -> h.absolutePos(new BlockPos(80, 80, 40)), tanks, 28500, stack);
    }

    @GameTest(template = "floor", batch = "vent_stack_rbmk", timeoutTicks = 1200)
    public static void rbmkBlowsOffOnlyThroughStack(GameTestHelper h) {
        MachineKits.Placement stack = at(BigMachine.VENT_STACK, h.absolutePos(new BlockPos(80, 4, 40)));
        Set<Long> chunks = force(h, true, stack);
        h.startSequence()
                .thenWaitUntil(() -> loaded(h, chunks))
                .thenExecute(() -> MachineKits.place(h.getLevel(), stack))
                .thenWaitUntil(() -> check(be(h, stack).isFormed(), "nicht aufgebaut"))
                .thenExecute(() -> {
                    RbmkCore core = new RbmkCore(RbmkCore.SMALL);
                    for (int i = 0; i < core.N; i++) {
                        int t = LoopTestBuild.rbmkLayout(core.L, core.DX[i], core.DZ[i]);
                        core.put(i, new RbmkInsert(t, t == RbmkCore.FUEL ? RbmkCore.FUEL_UNIT : 0, FuelSort.URANIUM, false, false, 0));
                    }
                    check(core.start() == null, "Start gesperrt");
                    core.setRodTarget(0);
                    int n = 0;
                    for (int i = 0; i < 6000 && n == 0; i++) n = steam(h, core, false, true, null);
                    check(n > 0 && core.dumped() == 0, "RBMK macht keinen Dampf");
                    for (boolean desk : new boolean[] {false, true}) {
                        check(steam(h, core, desk, false, null) == 0 && core.dumped() == 0, "RBMK blaest ohne Schornstein ab, Pult " + desk);
                        int space = be(h, stack).ventSpace();
                        int out = steam(h, core, desk, false, be(h, stack));
                        check(out > 0 && core.dumped() == out && be(h, stack).ventSpace() == space - out, "Schornstein bekommt den Dampf nicht, Pult " + desk + ": " + out);
                        check(steam(h, core, desk, true, be(h, stack)) > 0 && core.dumped() == 0, "RBMK blaest trotz Abnahme ab, Pult " + desk);
                    }
                })
                .thenExecute(() -> {
                    MachineKits.dismantle(h.getLevel(), stack, false);
                    force(h, false, stack);
                })
                .thenSucceed();
    }

    private static boolean dye(Player p, ItemStack kit, ItemStack dye) {
        Slot slot = new Slot(new SimpleContainer(kit), 0, 0, 0);
        return kit.getItem().overrideOtherStackedOnMe(kit, dye, slot, ClickAction.SECONDARY, p, SlotAccess.NULL);
    }

    @GameTest(template = "floor", batch = "vent_stack_dye", timeoutTicks = 1200)
    public static void kitTakesDyeBeforePlacing(GameTestHelper h) {
        MachineKits.Placement stack = at(BigMachine.VENT_STACK, h.absolutePos(new BlockPos(80, 4, 40)));
        Set<Long> chunks = force(h, true, stack);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack kit = new ItemStack(KitRegistry.KITS.get(BigMachine.VENT_STACK.id).get()), blue = new ItemStack(Items.BLUE_DYE, 3);
        check(dye(p, kit, blue) && kit.get(DataComponents.BASE_COLOR) == DyeColor.BLUE && blue.getCount() == 2, "Kit nimmt die Farbe nicht an");
        check(dye(p, kit, blue) && blue.getCount() == 2, "gleiche Farbe verbraucht Farbstoff");
        ItemStack red = new ItemStack(Items.RED_DYE);
        check(dye(p, kit, red) && !kit.has(DataComponents.BASE_COLOR) && red.isEmpty(), "Rot stellt das Original nicht her");
        check(!dye(p, new ItemStack(KitRegistry.KITS.get(BigMachine.COOLING_TOWER_XL.id).get()), blue), "Kuehlturm laesst sich faerben");
        dye(p, kit, blue);
        AABB area = new AABB(stack.anchor()).inflate(30);
        h.startSequence()
                .thenWaitUntil(() -> loaded(h, chunks))
                .thenExecute(() -> {
                    MachineKits.place(h.getLevel(), stack);
                    MachineKits.restoreColor(h.getLevel(), stack, kit.get(DataComponents.BASE_COLOR));
                    BigMachineBlockEntity b = be(h, stack);
                    var reg = h.getLevel().registryAccess();
                    BigMachineBlockEntity copy = new BigMachineBlockEntity(b.getBlockPos(), b.getBlockState());
                    copy.loadWithComponents(b.saveWithoutMetadata(reg), reg);
                    BigMachineBlockEntity client = new BigMachineBlockEntity(b.getBlockPos(), b.getBlockState());
                    client.loadWithComponents(b.getUpdateTag(reg), reg);
                    check(b.bands() == DyeColor.BLUE.getId() && copy.bands() == b.bands() && client.bands() == b.bands(), "Farbe geht verloren");
                    MachineKits.dismantle(h.getLevel(), stack, true);
                })
                .thenExecuteAfter(2, () -> {
                    List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(kit.getItem()));
                    check(drops.size() == 1 && drops.get(0).getItem().get(DataComponents.BASE_COLOR) == DyeColor.BLUE, "Kit kommt ohne Farbe zurueck");
                    drops.forEach(ItemEntity::discard);
                    force(h, false, stack);
                })
                .thenSucceed();
    }
}
