package com.sqc.nuclearsq.network;

import com.sqc.nuclearsq.machine.DeviceMenu;
import com.sqc.nuclearsq.network.client.ClientPayloadHandler;
import com.sqc.nuclearsq.radiation.RadiationState;
import com.sqc.nuclearsq.turbine.TurbineControllerBlockEntity;
import com.sqc.nuclearsq.turbine.TurbineMenu;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetwork {
    private ModNetwork() {}

    public static DeviceMenu device(net.minecraft.world.entity.player.Player p, int kind) {
        return p.containerMenu instanceof DeviceMenu dm && dm.kind == kind && dm.stillValid(p) ? dm : null;
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(com.sqc.nuclearsq.gamedata.GameDataPayload.TYPE, com.sqc.nuclearsq.gamedata.GameDataPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.gameData(payload)));
        registrar.playToServer(com.sqc.nuclearsq.hub.HubPayloads.Action.TYPE, com.sqc.nuclearsq.hub.HubPayloads.Action.STREAM_CODEC,
                com.sqc.nuclearsq.hub.Hub::handle);
        registrar.playToClient(com.sqc.nuclearsq.hub.HubPayloads.State.TYPE, com.sqc.nuclearsq.hub.HubPayloads.State.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.hub(payload)));
        registrar.playToClient(ExplosionFlashPayload.TYPE, ExplosionFlashPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.explosionFlash(payload)));
        registrar.playToClient(com.sqc.nuclearsq.undead.HoldPayload.TYPE, com.sqc.nuclearsq.undead.HoldPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.undead.client.UndeadHoldClient.set(payload)));
        registrar.playToClient(com.sqc.nuclearsq.fauna.CraterPayload.TYPE, com.sqc.nuclearsq.fauna.CraterPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.fauna.client.CraterEffects.start(payload)));
        registrar.playToServer(com.sqc.nuclearsq.robotics.pet.BallSqueakPayload.TYPE, com.sqc.nuclearsq.robotics.pet.BallSqueakPayload.STREAM_CODEC, com.sqc.nuclearsq.robotics.pet.BallSqueakPayload::handle);
        registrar.playToServer(com.sqc.nuclearsq.kit.KitPlacePayload.TYPE, com.sqc.nuclearsq.kit.KitPlacePayload.STREAM_CODEC, com.sqc.nuclearsq.kit.KitPlacePayload::handle);
        registrar.playToServer(com.sqc.nuclearsq.kit.BlockPlacePayload.TYPE, com.sqc.nuclearsq.kit.BlockPlacePayload.STREAM_CODEC, com.sqc.nuclearsq.kit.BlockPlacePayload::handle);
        registrar.playToServer(com.sqc.nuclearsq.crate.ChestSortPayload.TYPE, com.sqc.nuclearsq.crate.ChestSortPayload.STREAM_CODEC, com.sqc.nuclearsq.crate.ChestSortPayload::handle);
        registrar.playToServer(TurbineControlPayload.TYPE, TurbineControlPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player().containerMenu instanceof TurbineMenu tm
                            && ctx.player().level().getBlockEntity(tm.pos) instanceof TurbineControllerBlockEntity be) {
                        be.setControl(payload.running(), payload.throttle());
                    }
                }));
        registrar.playToServer(DeviceControlPayload.TYPE, DeviceControlPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (device(ctx.player(), DeviceMenu.ROD_DRIVE) instanceof DeviceMenu dm
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be) {
                        switch (payload.action()) {
                            case DeviceControlPayload.ROD_TARGET -> be.setRodTarget(payload.value());
                            case DeviceControlPayload.SCRAM -> be.scram();
                            case DeviceControlPayload.ROD_MODE -> be.setTerminalMode(payload.value() == 1);
                            case DeviceControlPayload.ROD_CHANNEL -> be.setChannel(payload.value());
                            case DeviceControlPayload.ROD_LOCK -> be.setShaftLocked(payload.value() / 2, payload.value() % 2 == 1);
                            default -> { }
                        }
                    }
                    if (device(ctx.player(), DeviceMenu.BIG) instanceof DeviceMenu dm
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be) {
                        switch (payload.action()) {
                            case DeviceControlPayload.BIG_ENABLE -> be.setEnabled(payload.value() == 1);
                            case DeviceControlPayload.BIG_MANUAL -> be.setManual(payload.value() == 1);
                            case DeviceControlPayload.BIG_DUMP -> be.dumpTank(payload.value());
                            case DeviceControlPayload.BIG_REPAIR -> be.repair();
                            case DeviceControlPayload.BIG_BURN -> be.setBurn(payload.value());
                            case DeviceControlPayload.BIG_BORON -> { if (be.machine() == com.sqc.nuclearsq.machine.big.BigMachine.PRESSURIZER) be.setBoronTarget(payload.value()); }
                            case DeviceControlPayload.BIG_PULL -> be.pullRod();
                            case DeviceControlPayload.DIESEL_SET -> be.setDiesel(payload.value() / 128, payload.value() % 128);
                            default -> { }
                        }
                    }
                    if ((device(ctx.player(), DeviceMenu.RBMK) instanceof DeviceMenu d1 ? d1 : device(ctx.player(), DeviceMenu.RBMK_MEDIUM) instanceof DeviceMenu d2 ? d2 : device(ctx.player(), DeviceMenu.RBMK_LARGE)) instanceof DeviceMenu dm && ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be) {
                        com.sqc.nuclearsq.machine.big.RbmkMenu.command(sp, be, payload.action(), payload.value());
                    }
                    if (payload.action() == DeviceControlPayload.GATE_SET && ctx.player().containerMenu instanceof DeviceMenu dm
                            && dm.kind == DeviceMenu.POWER_GATE && com.sqc.nuclearsq.data.RemoteAccess.inReach(ctx.player(), dm.pos)
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.transport.PowerGateBlockEntity gate) {
                        int which = payload.value() / 128, pct = payload.value() % 128;
                        if (which == 0) gate.setRatePct(pct);
                        else gate.setThreshold(which - 1, pct);
                    }
                    if ((payload.action() == DeviceControlPayload.SPLIT_SIDE || payload.action() == DeviceControlPayload.SPLIT_LIMIT || payload.action() == DeviceControlPayload.SPLIT_ORDER)
                            && ctx.player().containerMenu instanceof DeviceMenu dm && dm.kind == DeviceMenu.POWER_SPLITTER
                            && com.sqc.nuclearsq.data.RemoteAccess.inReach(ctx.player(), dm.pos)
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.transport.PowerSplitterBlockEntity split) {
                        int v = payload.value();
                        if (payload.action() == DeviceControlPayload.SPLIT_LIMIT) split.setLimit(v);
                        else if (payload.action() == DeviceControlPayload.SPLIT_ORDER) split.setOrdered(v == 1);
                        else if (v >= 0 && v < 18 && ctx.player().mayBuild())
                            com.sqc.nuclearsq.transport.PowerSplitterBlock.setMode(ctx.player().level(), dm.pos, net.minecraft.core.Direction.from3DDataValue(v / 3),
                                    com.sqc.nuclearsq.transport.PowerSplitterBlock.Mode.values()[v % 3]);
                    }
                    if (payload.action() >= DeviceControlPayload.VALVE_OPEN && payload.action() <= DeviceControlPayload.VALVE_MODE
                            && ctx.player().containerMenu instanceof DeviceMenu dm && dm.kind == DeviceMenu.FLOW_VALVE
                            && com.sqc.nuclearsq.data.RemoteAccess.inReach(ctx.player(), dm.pos)
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.transport.FlowValveBlockEntity valve) {
                        int v = payload.value();
                        if (payload.action() == DeviceControlPayload.VALVE_LIMIT) valve.setLimit(v);
                        else if (payload.action() == DeviceControlPayload.VALVE_MODE) valve.setMode(v);
                        else valve.setEnabled(v == 1);
                    }
                    if (payload.action() >= DeviceControlPayload.KEYPAD_TRY && payload.action() <= DeviceControlPayload.KEYPAD_TIME
                            && ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof DeviceMenu dm
                            && dm.kind == DeviceMenu.KEYPAD && com.sqc.nuclearsq.data.RemoteAccess.inReach(sp, dm.pos)
                            && PacketLimit.allow(sp, "keypad", 4)
                            && sp.level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.door.KeypadBlockEntity pad) {
                        pad.control(sp, payload.action(), payload.value());
                    }
                    if (payload.action() == DeviceControlPayload.DOOR_REDSTONE && ctx.player().containerMenu instanceof DeviceMenu dm
                            && dm.kind == DeviceMenu.DOOR && com.sqc.nuclearsq.data.RemoteAccess.inReach(ctx.player(), dm.pos)
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.door.DoorBlockEntity door && door.mayUse(ctx.player())) {
                        ctx.player().displayClientMessage(door.toggleRedstoneOnly(), true);
                    }
                    if (payload.action() == DeviceControlPayload.DOOR_OPEN && ctx.player().containerMenu instanceof DeviceMenu dm
                            && dm.kind == DeviceMenu.DOOR && com.sqc.nuclearsq.data.RemoteAccess.inReach(ctx.player(), dm.pos)
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.door.DoorBlockEntity door) {
                        net.minecraft.network.chat.Component err = door.setOpenFromOutside(payload.value() == 1);
                        if (err != null) ctx.player().displayClientMessage(err, true);
                    }
                    if (payload.action() == DeviceControlPayload.LIFT_GO && ctx.player().containerMenu instanceof DeviceMenu dm
                            && dm.kind == DeviceMenu.LIFT && dm.stillValid(ctx.player())
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.lift.LiftDriveBlockEntity lift) {
                        net.minecraft.network.chat.Component msg = lift.control(payload.value());
                        if (msg != null) ctx.player().displayClientMessage(msg, true);
                    }
                    if (payload.action() == DeviceControlPayload.AIRLOCK_DOOR && ctx.player().containerMenu instanceof DeviceMenu dm
                            && dm.kind == DeviceMenu.AIRLOCK && com.sqc.nuclearsq.data.RemoteAccess.inReach(ctx.player(), dm.pos)
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.door.AirlockBlockEntity airlock) {
                        airlock.request(Math.max(0, Math.min(2, payload.value())) - 1);
                    }
                    if (device(ctx.player(), DeviceMenu.BIG_BATTERY) instanceof DeviceMenu dm
                            && ctx.player().level().getBlockEntity(dm.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be
                            && be.battery() != null) {
                        switch (payload.action()) {
                            case DeviceControlPayload.BATTERY_PORT -> be.battery().setPortOn(payload.value() / 2, payload.value() % 2 == 1);
                            case DeviceControlPayload.BATTERY_MODE -> be.battery().setMode(payload.value());
                            case DeviceControlPayload.BATTERY_PORT_DIR -> be.battery().setPortOut(payload.value() / 2, payload.value() % 2 == 1);
                            case DeviceControlPayload.BATTERY_THRESH -> be.battery().setThreshold(payload.value() / 128, payload.value() % 128);
                            default -> { }
                        }
                    }
                    if (payload.action() == DeviceControlPayload.BIG_ENABLE && ctx.player().containerMenu instanceof com.sqc.nuclearsq.quarry.QuarryMenu qm
                            && qm.stillValid(ctx.player()) && ctx.player().level().getBlockEntity(qm.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be) {
                        be.setEnabled(payload.value() == 1);
                    }
                    if (payload.action() == DeviceControlPayload.BIG_ENABLE && ctx.player().containerMenu instanceof com.sqc.nuclearsq.machine.big.RbmkPlantMenu pm
                            && pm.stillValid(ctx.player()) && ctx.player().level().getBlockEntity(pm.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be) {
                        be.setEnabled(payload.value() == 1);
                    }
                    if (ctx.player().containerMenu instanceof com.sqc.nuclearsq.greenhouse.GreenhouseMenu gm && gm.stillValid(ctx.player())
                            && ctx.player().level().getBlockEntity(gm.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be && be.greenhouse() != null) {
                        if (payload.action() == DeviceControlPayload.BIG_ENABLE) be.setEnabled(payload.value() == 1);
                        if (payload.action() == DeviceControlPayload.GREENHOUSE_AUTO) be.greenhouse().setAuto(payload.value() == 1);
                    }
                    if (ctx.player().containerMenu instanceof com.sqc.nuclearsq.animalpen.AnimalPenMenu am && am.stillValid(ctx.player())
                            && ctx.player().level().getBlockEntity(am.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be && be.pen() != null) {
                        if (payload.action() == DeviceControlPayload.BIG_ENABLE) be.setEnabled(payload.value() == 1);
                        if (payload.action() == DeviceControlPayload.PEN_GATE) be.setGate(ctx.player(), payload.value() == 1);
                    }
                    if (ctx.player().containerMenu instanceof com.sqc.nuclearsq.machine.big.BigCrafterMenu cm
                            && ctx.player().level().getBlockEntity(cm.pos) instanceof com.sqc.nuclearsq.machine.big.BigMachineBlockEntity be) {
                        if (payload.action() == DeviceControlPayload.BIG_ENABLE) be.setEnabled(payload.value() == 1);
                        if (payload.action() == DeviceControlPayload.RECIPE_LOCK && cm.lockable()) be.setRecipeLock(payload.value());
                        if (payload.action() == DeviceControlPayload.RECIPE_FILL && cm.lockable() && cm.stillValid(ctx.player())
                                && PacketLimit.allow(ctx.player(), "recipe_fill", 10)) be.fillRecipe(ctx.player(), payload.value() == 1);
                        if (payload.action() == DeviceControlPayload.RACK_TOGGLE && be.machine().isSpentFuelRack()) {
                            be.setRackReleased(payload.value(), !be.rackReleased(payload.value()));
                        }
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.ScreenRes.TYPE, com.sqc.nuclearsq.data.DataPayloads.ScreenRes.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && PacketLimit.allow(sp, "screen_res", 5)
                            && com.sqc.nuclearsq.compat.sable.SableCompat.distSqr(sp.level(), sp.blockPosition(), payload.pos()) <= 16 * 16 && sp.level().isLoaded(payload.pos())
                            && com.sqc.nuclearsq.data.ScreenGrid.screen(sp.level().getBlockState(payload.pos()))
                            && com.sqc.nuclearsq.data.ScreenGrid.sharp(sp.level().getBlockState(payload.pos()))
                            && com.sqc.nuclearsq.transport.WrenchItem.mayUse(sp.level(), payload.pos(), sp)) {
                        com.sqc.nuclearsq.data.ScreenGrid.cycleRes(sp.level(), payload.pos(), sp);
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.NetView.TYPE, com.sqc.nuclearsq.data.DataPayloads.NetView.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && PacketLimit.allow(sp, "net_view", 5)
                            && sp.distanceToSqr(payload.pos().getX() + 0.5, payload.pos().getY() + 0.5, payload.pos().getZ() + 0.5) <= 64
                            && sp.level().isLoaded(payload.pos())) {
                        com.sqc.nuclearsq.data.NetMonitor.set(sp, payload.pos(), payload.view());
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.TextSet.TYPE, com.sqc.nuclearsq.data.DataPayloads.TextSet.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && PacketLimit.allow(sp, "text_set", 5)
                            && sp.containerMenu instanceof com.sqc.nuclearsq.data.TextDisplayMenu m && m.pos.equals(payload.pos()) && m.stillValid(sp)
                            && sp.level().getBlockEntity(payload.pos()) instanceof com.sqc.nuclearsq.data.TextDisplayBlockEntity be) {
                        be.setText(payload.text());
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.Select.TYPE, com.sqc.nuclearsq.data.DataPayloads.Select.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.data.DataTerminalMenu m
                            && PacketLimit.allow(sp, "data_select", 5)) {
                        com.sqc.nuclearsq.data.DataTerminalBlock.select(sp, m.pos, payload.source());
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.Control.TYPE, com.sqc.nuclearsq.data.DataPayloads.Control.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.data.DataTerminalMenu m
                            && m.stillValid(sp) && PacketLimit.allow(sp, "data_control", 10)) {
                        var err = com.sqc.nuclearsq.data.DataTree.control(sp.level(), m.pos, payload.source(), payload.key(), payload.value(), sp);
                        if (err != null) sp.displayClientMessage(err, true);
                        m.refresh();
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.ControlAll.TYPE, com.sqc.nuclearsq.data.DataPayloads.ControlAll.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.data.DataTerminalMenu m
                            && m.stillValid(sp) && PacketLimit.allow(sp, "data_control_all", 4)) {
                        int n = com.sqc.nuclearsq.data.DataTree.switchAll(sp.level(), m.pos, java.util.Set.copyOf(payload.sources()), payload.on(), sp);
                        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                                "data.nuclearsq.msg.switched_" + (payload.on() ? "on" : "off"), n), true);
                        m.refresh();
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.Group.TYPE, com.sqc.nuclearsq.data.DataPayloads.Group.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.data.DataTerminalMenu m
                            && m.stillValid(sp) && PacketLimit.allow(sp, "data_group", 4)) {
                        com.sqc.nuclearsq.data.DataGroups.set(sp.serverLevel(), m.pos, payload.old(), payload.name(), java.util.Set.copyOf(payload.members()), sp);
                        m.refresh();
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.Locate.TYPE, com.sqc.nuclearsq.data.DataPayloads.Locate.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.data.DataTerminalMenu m
                            && m.stillValid(sp) && PacketLimit.allow(sp, "data_locate", 4)) {
                        com.sqc.nuclearsq.data.DataTree.locate(sp, m.pos, payload.source());
                    }
                }));
        registrar.playToClient(com.sqc.nuclearsq.data.DataPayloads.Tree.TYPE, com.sqc.nuclearsq.data.DataPayloads.Tree.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.dataTree(payload)));
        registrar.playToServer(com.sqc.nuclearsq.data.DataPayloads.Command.TYPE, com.sqc.nuclearsq.data.DataPayloads.Command.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.data.DataConsoleMenu m
                            && m.allowCommand(sp.level().getGameTime())) {
                        var lines = com.sqc.nuclearsq.data.DataConsole.runChecked(sp.level(), m.pos, sp, payload.line());
                        if (sp.containerMenu == m) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, new com.sqc.nuclearsq.data.DataPayloads.Output(lines));
                    }
                }));
        registrar.playToClient(com.sqc.nuclearsq.data.DataPayloads.Output.TYPE, com.sqc.nuclearsq.data.DataPayloads.Output.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.dataOutput(payload)));
        registrar.playToClient(com.sqc.nuclearsq.data.LogbookPayload.TYPE, com.sqc.nuclearsq.data.LogbookPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.logbook(payload)));
        registrar.playToClient(com.sqc.nuclearsq.data.PowerPayload.TYPE, com.sqc.nuclearsq.data.PowerPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.power(payload)));
        registrar.playToServer(com.sqc.nuclearsq.storage.StoragePayloads.Action.TYPE, com.sqc.nuclearsq.storage.StoragePayloads.Action.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.storage.StorageTerminalMenu m
                            && m.containerId == payload.containerId() && m.stillValid(sp) && PacketLimit.allow(sp, "storage_action", 40)) {
                        m.action(sp, payload.proto(), payload.mode());
                    }
                }));
        registrar.playToClient(com.sqc.nuclearsq.storage.StoragePayloads.Items.TYPE, com.sqc.nuclearsq.storage.StoragePayloads.Items.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.storageItems(payload)));
        registrar.playToServer(com.sqc.nuclearsq.storage.StoragePayloads.Order.TYPE, com.sqc.nuclearsq.storage.StoragePayloads.Order.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.storage.StorageTerminalMenu m
                            && m.containerId == payload.containerId() && m.stillValid(sp) && PacketLimit.allow(sp, "storage_order", 4)) {
                        m.order(payload.proto(), payload.amount());
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.storage.CraftingPayloads.Clear.TYPE, com.sqc.nuclearsq.storage.CraftingPayloads.Clear.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.storage.CraftingTerminalMenu m
                            && m.containerId == payload.containerId() && m.stillValid(sp) && PacketLimit.allow(sp, "crafting_clear", 5)) {
                        m.clearGrid();
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.storage.CraftingPayloads.Fill.TYPE, com.sqc.nuclearsq.storage.CraftingPayloads.Fill.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.storage.CraftingTerminalMenu m
                            && m.containerId == payload.containerId() && m.stillValid(sp) && PacketLimit.allow(sp, "crafting_fill", 5)) {
                        var msg = m.fillRecipe(payload.recipe());
                        if (!msg.getString().isEmpty()) sp.displayClientMessage(msg, true);
                    }
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.storage.ComponentAssemblerMenu m
                            && m.containerId == payload.containerId() && m.stillValid(sp) && PacketLimit.allow(sp, "assembler_template", 5)) {
                        m.templateRecipe(payload.recipe());
                    }
                }));
        registrar.playToClient(com.sqc.nuclearsq.storage.StoragePayloads.Craftables.TYPE, com.sqc.nuclearsq.storage.StoragePayloads.Craftables.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.storageCraftables(payload)));
        registrar.playToServer(com.sqc.nuclearsq.transport.PipeProbePayloads.Ask.TYPE, com.sqc.nuclearsq.transport.PipeProbePayloads.Ask.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.sqc.nuclearsq.transport.PipeProbePayloads.answer(sp, payload.pos());
                }));
        registrar.playToClient(com.sqc.nuclearsq.transport.PipeProbePayloads.Info.TYPE, com.sqc.nuclearsq.transport.PipeProbePayloads.Info.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.pipeProbe(payload)));
        registrar.playToServer(VeinMinePayload.TYPE, VeinMinePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.sqc.nuclearsq.VeinMiner.setHeld(sp, payload.held());
                }));
        registrar.playToServer(com.sqc.nuclearsq.exo.ExoJetpackPayload.TYPE, com.sqc.nuclearsq.exo.ExoJetpackPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.sqc.nuclearsq.exo.ExoJetpack.setInput(sp, payload.bits());
                }));
        registrar.playToServer(com.sqc.nuclearsq.exo.ExoHotbarPayload.TYPE, com.sqc.nuclearsq.exo.ExoHotbarPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) payload.swap(sp);
                }));
        registrar.playToServer(CherenkovPayload.TYPE, CherenkovPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (PacketLimit.allow(ctx.player(), "cherenkov", 20)) com.sqc.nuclearsq.reactor.Cherenkov.apply(ctx.player(), payload.pos(), payload.level());
                }));
        registrar.playToClient(DosimeterPayload.TYPE,DosimeterPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.dosimeter(payload)));
        registrar.playToClient(GeigerPayload.TYPE, GeigerPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.geiger(payload)));
        registrar.playToClient(RadiationDebugPayload.TYPE, RadiationDebugPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.radiationDebug(payload)));
        registrar.playToClient(com.sqc.nuclearsq.data.NetScanPayload.TYPE, com.sqc.nuclearsq.data.NetScanPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.netScan(payload)));
        registrar.playToServer(com.sqc.nuclearsq.nanobot.NanoControlPayload.TYPE, com.sqc.nuclearsq.nanobot.NanoControlPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp && sp.containerMenu instanceof com.sqc.nuclearsq.nanobot.NanoCanisterMenu m
                            && m.stillValid(sp)) {
                        m.handleAction(sp, payload.action(), payload.value());
                    }
                }));
        registrar.playToServer(com.sqc.nuclearsq.door.DoorPaintPayload.TYPE, com.sqc.nuclearsq.door.DoorPaintPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.sqc.nuclearsq.door.DoorPaintPayload.handle(sp, payload.pos());
                }));
        registrar.playToServer(com.sqc.nuclearsq.nanobot.GadgetKeyPayload.TYPE, com.sqc.nuclearsq.nanobot.GadgetKeyPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.sqc.nuclearsq.nanobot.NanoGadget.handleKey(sp, payload.action(), payload.value());
                }));
        registrar.playToClient(com.sqc.nuclearsq.nanobot.GadgetTemplatePayload.TYPE, com.sqc.nuclearsq.nanobot.GadgetTemplatePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.gadgetTemplate(payload)));
        registrar.playToClient(com.sqc.nuclearsq.nanobot.NanoSwarmPayload.TYPE, com.sqc.nuclearsq.nanobot.NanoSwarmPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.nanoSwarm(payload)));
        registrar.playToClient(RadiationDosePayload.TYPE, RadiationDosePayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> RadiationState.set(payload.dose())));
        registrar.playToClient(com.sqc.nuclearsq.progression.Discovered.Payload.TYPE, com.sqc.nuclearsq.progression.Discovered.Payload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.progression.Discovered.receive(payload)));
        registrar.playToClient(com.sqc.nuclearsq.progression.GuideProgress.Payload.TYPE, com.sqc.nuclearsq.progression.GuideProgress.Payload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.progression.GuideProgress.receive(payload)));
        registrar.playToServer(com.sqc.nuclearsq.monitor.ImageMonitorInputPayload.TYPE, com.sqc.nuclearsq.monitor.ImageMonitorInputPayload.STREAM_CODEC,
                com.sqc.nuclearsq.monitor.ImageMonitorInputPayload::handle);
        registrar.playToClient(com.sqc.nuclearsq.monitor.ImageMonitorPayload.TYPE, com.sqc.nuclearsq.monitor.ImageMonitorPayload.STREAM_CODEC,
                com.sqc.nuclearsq.monitor.ImageMonitorPayload::handle);
        registrar.playToServer(com.sqc.nuclearsq.apps.AppPayloads.Action.TYPE, com.sqc.nuclearsq.apps.AppPayloads.Action.STREAM_CODEC,
                com.sqc.nuclearsq.apps.LoginMonitor::handle);
        registrar.playToClient(com.sqc.nuclearsq.apps.AppPayloads.State.TYPE, com.sqc.nuclearsq.apps.AppPayloads.State.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.appLogin(payload)));
        registrar.playToServer(com.sqc.nuclearsq.apps.AuctionPayloads.Action.TYPE, com.sqc.nuclearsq.apps.AuctionPayloads.Action.STREAM_CODEC,
                com.sqc.nuclearsq.apps.AuctionMonitor::handle);
        registrar.playToClient(com.sqc.nuclearsq.apps.AuctionPayloads.State.TYPE, com.sqc.nuclearsq.apps.AuctionPayloads.State.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.appAuction(payload)));
        registrar.playToClient(com.sqc.nuclearsq.apps.AppPayloads.Session.TYPE, com.sqc.nuclearsq.apps.AppPayloads.Session.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.appSession(payload)));
        registrar.playToServer(com.sqc.nuclearsq.apps.BankPayloads.Action.TYPE, com.sqc.nuclearsq.apps.BankPayloads.Action.STREAM_CODEC,
                com.sqc.nuclearsq.apps.BankApp::handle);
        registrar.playToClient(com.sqc.nuclearsq.apps.BankPayloads.State.TYPE, com.sqc.nuclearsq.apps.BankPayloads.State.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.appBank(payload)));
        registrar.playToServer(com.sqc.nuclearsq.apps.ChatPayloads.Action.TYPE, com.sqc.nuclearsq.apps.ChatPayloads.Action.STREAM_CODEC,
                com.sqc.nuclearsq.apps.ChatApp::handle);
        registrar.playToClient(com.sqc.nuclearsq.apps.ChatPayloads.State.TYPE, com.sqc.nuclearsq.apps.ChatPayloads.State.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.appChat(payload)));
        registrar.playToServer(com.sqc.nuclearsq.apps.PagePayloads.Action.TYPE, com.sqc.nuclearsq.apps.PagePayloads.Action.STREAM_CODEC,
                com.sqc.nuclearsq.apps.PageApp::handle);
        registrar.playToClient(com.sqc.nuclearsq.apps.PagePayloads.State.TYPE, com.sqc.nuclearsq.apps.PagePayloads.State.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.appPage(payload)));
        registrar.playToServer(com.sqc.nuclearsq.machine.AccessPayloads.Action.TYPE, com.sqc.nuclearsq.machine.AccessPayloads.Action.STREAM_CODEC,
                com.sqc.nuclearsq.machine.AccessPayloads::handle);
        registrar.playToClient(com.sqc.nuclearsq.machine.AccessPayloads.State.TYPE, com.sqc.nuclearsq.machine.AccessPayloads.State.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.access(payload)));
        registrar.playToClient(MushroomCloudPayload.TYPE, MushroomCloudPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.mushroomCloud(payload)));
        registrar.playToClient(WreckDebrisPayload.TYPE, WreckDebrisPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.wreckDebris(payload)));
        registrar.playToClient(LidFlightPayload.TYPE, LidFlightPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> ClientPayloadHandler.lidFlight(payload)));
        registrar.playToClient(com.sqc.nuclearsq.robotics.decon.RobotPayloads.ControlState.TYPE, com.sqc.nuclearsq.robotics.decon.RobotPayloads.ControlState.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.robotics.decon.client.DeconRobotClient.setControl(payload.robotId())));
        registrar.playToServer(com.sqc.nuclearsq.robotics.decon.RobotPayloads.ControlInput.TYPE, com.sqc.nuclearsq.robotics.decon.RobotPayloads.ControlInput.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp
                            && com.sqc.nuclearsq.robotics.decon.DeconRobotEntity.controlledBy(sp) instanceof com.sqc.nuclearsq.robotics.decon.DeconRobotEntity robot) {
                        if (payload.stop()) robot.stopControl("stopped");
                        else robot.input(payload.forward(), payload.turn(), payload.pitch());
                    }
                }));
        registrar.playToClient(com.sqc.nuclearsq.robotics.drone.DronePayloads.State.TYPE, com.sqc.nuclearsq.robotics.drone.DronePayloads.State.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.robotics.drone.client.SurveyDroneControlClient.setControl(payload.droneId())));
        registrar.playToClient(com.sqc.nuclearsq.robotics.drone.DronePayloads.Scan.TYPE, com.sqc.nuclearsq.robotics.drone.DronePayloads.Scan.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> com.sqc.nuclearsq.robotics.drone.client.SurveyDroneControlClient.receive(payload)));
        registrar.playToServer(com.sqc.nuclearsq.robotics.drone.DronePayloads.Fly.TYPE, com.sqc.nuclearsq.robotics.drone.DronePayloads.Fly.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp) com.sqc.nuclearsq.robotics.drone.SurveyTabletItem.fly(sp, payload.mainHand());
                }));
        registrar.playToServer(com.sqc.nuclearsq.robotics.drone.DronePayloads.Input.TYPE, com.sqc.nuclearsq.robotics.drone.DronePayloads.Input.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof net.minecraft.server.level.ServerPlayer sp
                            && com.sqc.nuclearsq.robotics.drone.SurveyDroneEntity.controlledBy(sp) instanceof com.sqc.nuclearsq.robotics.drone.SurveyDroneEntity drone) {
                        if (payload.stop()) drone.stopControl("stopped");
                        else drone.input(payload.forward(), payload.strafe(), payload.up(), payload.yaw(), payload.pitch());
                    }
                }));
    }
}
