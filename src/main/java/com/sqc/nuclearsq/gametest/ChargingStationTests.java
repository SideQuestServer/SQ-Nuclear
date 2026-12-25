package com.sqc.nuclearsq.gametest;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.charging.ChargingBays;
import com.sqc.nuclearsq.charging.ChargingStationMenu;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataSources;
import com.sqc.nuclearsq.data.DataValue;
import com.sqc.nuclearsq.exo.ExoRegistry;
import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.nanobot.NanobotRegistry;
import com.sqc.nuclearsq.registry.ModDataComponents;
import com.sqc.nuclearsq.robotics.drone.DroneRegistry;
import com.sqc.nuclearsq.robotics.pet.RoboPetRegistry;
import com.sqc.nuclearsq.storage.StorageRegistry;
import com.sqc.nuclearsq.tool.ToolRegistry;

import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ChargingStationTests {
    private ChargingStationTests() {}

    private static final String FLOOR = "floor", BATCH = "charging_station";
    private static final BigMachine M = BigMachine.CHARGING_STATION;
    private static final BlockPos AT = new BlockPos(3, 4, 3);

    private static void check(boolean ok, String msg) {
        if (!ok) throw new GameTestAssertException(msg);
    }

    private static BigMachineBlockEntity station(GameTestHelper h) {
        BlockPos ctrl = h.absolutePos(AT);
        for (MultiblockStructure.Cell c : M.structure.cells(ctrl, 0)) h.getLevel().setBlockAndUpdate(c.pos(), c.block().defaultBlockState());
        BigMachineBlockEntity be = (BigMachineBlockEntity) h.getLevel().getBlockEntity(ctrl);
        be.serverTick();
        check(be.isFormed() && be.bays() != null, "Ladestation steht nicht: " + be.matched() + "/" + be.total());
        return be;
    }

    private static BlockPos port(BigMachineBlockEntity be, String name) {
        return be.portPos(M.port(name));
    }

    private static ItemStack empty(Item item) {
        ItemStack st = new ItemStack(item);
        st.set(ModDataComponents.STORED_ENERGY.get(), 0);
        return st;
    }

    private static int energy(ItemStack st) {
        return st.getCapability(Capabilities.EnergyStorage.ITEM).getEnergyStored();
    }

    private static IEnergyStorage power(GameTestHelper h, BigMachineBlockEntity be) {
        return h.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, port(be, "energy_in"), Direction.SOUTH);
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 400)
    public static void stationChargesEveryPoweredItem(GameTestHelper h) {
        BigMachineBlockEntity be = station(h);
        ChargingBays bays = be.bays();
        List<Item> all = List.of(ToolRegistry.BUILDING_TOOL.get(), StorageRegistry.WIFI_TERMINAL.get(), ExoRegistry.CORE.get(), NanobotRegistry.POCKET_BATTERIES.get(0).get(),
                DroneRegistry.DRONE_ITEM.get(), RoboPetRegistry.DOG_KIT.get(), RoboPetRegistry.CAT_KIT.get());
        for (Item it : all) {
            bays.items().setStackInSlot(0, ItemStack.EMPTY);
            check(bays.items().insertItem(0, empty(it), false).isEmpty(), it + " passt nicht hinein");
            int max = bays.items().getStackInSlot(0).getCapability(Capabilities.EnergyStorage.ITEM).getMaxEnergyStored();
            for (int i = 0; i < 1200 && energy(bays.items().getStackInSlot(0)) < max; i++) {
                power(h, be).receiveEnergy(Integer.MAX_VALUE, false);
                bays.tick();
            }
            check(energy(bays.items().getStackInSlot(0)) == max, it + " wird nicht voll: " + energy(bays.items().getStackInSlot(0)) + " von " + max);
        }
        check(!bays.items().insertItem(1, new ItemStack(Items.STICK), false).isEmpty(), "Stock liegt in der Ladestation");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void stationSharesPowerEvenly(GameTestHelper h) {
        BigMachineBlockEntity be = station(h);
        ChargingBays bays = be.bays();
        for (int i = 0; i < 4; i++) bays.items().setStackInSlot(i, empty(ToolRegistry.BUILDING_TOOL.get()));
        check(power(h, be).receiveEnergy(4_002, false) == 4_002, "Strom nicht angenommen");
        bays.tick();
        int sum = 0;
        for (int i = 0; i < 4; i++) {
            int e = energy(bays.items().getStackInSlot(i));
            check(e == 1000 || e == 1001, "Platz " + i + " bekam " + e);
            sum += e;
        }
        check(sum == 4_002 && be.energy().getEnergyStored() == 0 && bays.rate() == 4_002, "Strom verloren: " + sum + " / " + be.energy().getEnergyStored());
        check(power(h, be).receiveEnergy(Integer.MAX_VALUE, false) == 40_000, "Anschluss nimmt nicht 40.000 FE/t");
        bays.tick();
        check(bays.rate() == 40_000, "Ladeleistung " + bays.rate());
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 100)
    public static void stationShowsItsState(GameTestHelper h) {
        BigMachineBlockEntity be = station(h);
        ChargingBays bays = be.bays();
        bays.items().setStackInSlot(0, empty(DroneRegistry.DRONE_ITEM.get()));
        h.startSequence().thenIdle(15)
                .thenExecute(() -> {
                    check(bays.state() == ChargingBays.OFF, "Ohne Strom " + bays.state());
                    be.energy().setStored(100_000);
                })
                .thenIdle(15)
                .thenExecute(() -> {
                    check(bays.state() == ChargingBays.CHARGING, "Beim Laden " + bays.state());
                    DataSource d = DataSources.of(be);
                    check(d != null && d.state() == DataSource.OK && d.values().stream().map(DataValue::key).toList().containsAll(List.of("energy", "charge_rate", "bays")), "Datenquelle fehlt");
                })
                .thenIdle(50)
                .thenExecute(() -> check(bays.state() == ChargingBays.READY && be.energy().getEnergyStored() == 60_000, "Voll " + bays.state() + " " + be.energy().getEnergyStored()))
                .thenSucceed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void stationGivesPipesOnlyFullItems(GameTestHelper h) {
        BigMachineBlockEntity be = station(h);
        ChargingBays bays = be.bays();
        IItemHandler in = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, port(be, "item_in"), Direction.SOUTH);
        IItemHandler out = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, port(be, "item_out"), Direction.SOUTH);
        check(in.insertItem(0, empty(DroneRegistry.DRONE_ITEM.get()), false).isEmpty(), "Rohr legt nichts ein");
        check(in.insertItem(1, new ItemStack(DroneRegistry.DRONE_ITEM.get()), false).isEmpty(), "Rohr legt volle Drohne nicht ein");
        check(in.extractItem(1, 1, false).isEmpty() && !out.insertItem(2, empty(DroneRegistry.DRONE_ITEM.get()), false).isEmpty(), "Anschlüsse vertauscht");
        check(out.extractItem(0, 1, false).isEmpty(), "Leere Drohne kam heraus");
        check(out.extractItem(1, 1, false).is(DroneRegistry.DRONE_ITEM.get()), "Volle Drohne blieb drin");
        power(h, be).receiveEnergy(1234, false);
        var reg = h.getLevel().registryAccess();
        BigMachineBlockEntity copy = new BigMachineBlockEntity(be.getBlockPos(), be.getBlockState());
        copy.loadWithComponents(be.saveWithoutMetadata(reg), reg);
        check(copy.energy().getEnergyStored() == be.energy().getEnergyStored() && copy.bays().used() == 1, "Speichern verliert Inhalt");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = BATCH, timeoutTicks = 40)
    public static void stationTakesItemByHandAndDropsIt(GameTestHelper h) {
        BigMachineBlockEntity be = station(h);
        ChargingBays bays = be.bays();
        ServerPlayer sp = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("nuclearsq:charging".getBytes()), "charging_test"));
        BlockPos p = h.absolutePos(AT), top = M.structure.world(p, 0, 1, 1, 0);
        sp.setPos(Vec3.atCenterOf(p.north()));
        sp.getInventory().clearContent();
        sp.setItemInHand(InteractionHand.MAIN_HAND, empty(ToolRegistry.BUILDING_TOOL.get()));
        sp.gameMode.useItemOn(sp, h.getLevel(), sp.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(top), Direction.UP, top, false));
        check(sp.getMainHandItem().isEmpty() && bays.used() == 1, "Rechtsklick legt nicht ein");
        ChargingStationMenu menu = new ChargingStationMenu(1, sp.getInventory(), p, bays.items(), bays.menuData());
        menu.quickMoveStack(sp, 0);
        check(bays.used() == 0 && sp.getInventory().countItem(ToolRegistry.BUILDING_TOOL.get()) == 1, "Shift-Klick nimmt nicht heraus");
        for (int i = 4; i < menu.slots.size(); i++) if (menu.slots.get(i).hasItem()) menu.quickMoveStack(sp, i);
        check(bays.used() == 1, "Shift-Klick legt nicht ein");
        h.getLevel().destroyBlock(p, false);
        List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(p).inflate(2), e -> e.getItem().is(ToolRegistry.BUILDING_TOOL.get()));
        check(drops.size() == 1, "Beim Abbauen fielen " + drops.size() + " Geräte heraus");
        drops.forEach(ItemEntity::discard);
        h.succeed();
    }
}
