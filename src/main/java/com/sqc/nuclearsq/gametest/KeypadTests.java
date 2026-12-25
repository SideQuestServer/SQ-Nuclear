package com.sqc.nuclearsq.gametest;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.door.DoorBlockEntity;
import com.sqc.nuclearsq.door.DoorPanelBlock;
import com.sqc.nuclearsq.door.DoorRegistry;
import com.sqc.nuclearsq.door.KeypadBlock;
import com.sqc.nuclearsq.door.KeypadBlockEntity;
import com.sqc.nuclearsq.door.KeypadPins;
import com.sqc.nuclearsq.network.DeviceControlPayload;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class KeypadTests {
    private KeypadTests() {}

    private static final String FLOOR = "floor";
    private static final BlockPos CTRL = new BlockPos(2, 2, 3);

    private static void check(boolean ok, String msg) {
        if (!ok) throw new GameTestAssertException(msg);
    }

    private static ServerPlayer player(GameTestHelper h, String name) {
        return FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()), name));
    }

    private static DoorBlockEntity door(GameTestHelper h) {
        h.setBlock(CTRL, DoorRegistry.CONTROLLER.get());
        for (int y = 0; y < 2; y++) h.setBlock(CTRL.offset(1, y, 0), DoorRegistry.HANGAR_PANEL.get().defaultBlockState().setValue(DoorPanelBlock.AXIS, Direction.Axis.Z));
        if (!(h.getBlockEntity(CTRL) instanceof DoorBlockEntity be)) throw new GameTestAssertException("keine Torsteuerung");
        be.adopt();
        return be;
    }

    private static KeypadBlockEntity pad(GameTestHelper h, BlockPos at) {
        h.setBlock(at, DoorRegistry.KEYPAD.get().defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.WALL)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.WEST));
        if (!(h.getBlockEntity(at) instanceof KeypadBlockEntity be)) throw new GameTestAssertException("kein Code-Panel");
        return be;
    }

    private static boolean powered(GameTestHelper h, BlockPos at) {
        return h.getBlockState(at).getValue(KeypadBlock.POWERED);
    }

    @GameTest(template = FLOOR, batch = "keypad", timeoutTicks = 200)
    public static void keypadCodeOpensDoorForSetTime(GameTestHelper h) {
        DoorBlockEntity door = door(h);
        BlockPos at = CTRL.west();
        KeypadBlockEntity pad = pad(h, at);
        ServerPlayer p = player(h, "keypad_owner");
        check("0042".equals(KeypadBlockEntity.decode(KeypadBlockEntity.encode("0042"))), "Code mit fuehrender Null geht verloren");
        check(KeypadBlockEntity.decode(KeypadBlockEntity.encode("123")) == null && KeypadBlockEntity.decode(123) == null, "zu kurzer Code wird angenommen");
        pad.control(p, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("1234"));
        check(!powered(h, at), "Panel ohne Code gibt Signal");
        pad.control(p, DeviceControlPayload.KEYPAD_SET, KeypadBlockEntity.encode("1234"));
        pad.control(p, DeviceControlPayload.KEYPAD_TIME, 0);
        check(pad.hasCode() && pad.seconds() == KeypadBlockEntity.MIN_SECONDS, "Code oder Zeit nicht gesetzt: " + pad.seconds());
        pad.control(p, DeviceControlPayload.KEYPAD_TIME, 500);
        check(pad.seconds() == KeypadBlockEntity.MAX_SECONDS, "Zeit nicht auf 120 begrenzt: " + pad.seconds());
        pad.control(p, DeviceControlPayload.KEYPAD_TIME, 2);
        check("1234".equals(KeypadPins.get(h.getLevel().getServer()).pin(p.getUUID())), "PIN nicht beim Spieler gemerkt");
        pad.control(p, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("9999"));
        check(!powered(h, at) && !door.open(), "falscher Code oeffnet");
        pad.control(p, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("1234"));
        check(powered(h, at) && door.open(), "richtiger Code oeffnet das Tor nicht");
        h.runAfterDelay(20 * 2 + 5, () -> {
            check(!powered(h, at) && !door.open(), "Signal endet nicht nach der eingestellten Zeit");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "keypad", timeoutTicks = 40)
    public static void keypadLocksAfterThreeFailsAndOnlyOwnerChanges(GameTestHelper h) {
        BlockPos at = CTRL.west();
        KeypadBlockEntity pad = pad(h, at);
        ServerPlayer owner = player(h, "keypad_boss"), other = player(h, "keypad_guest");
        pad.claim(owner);
        pad.control(owner, DeviceControlPayload.KEYPAD_SET, KeypadBlockEntity.encode("55667788"));
        pad.control(other, DeviceControlPayload.KEYPAD_SET, KeypadBlockEntity.encode("0000"));
        pad.control(other, DeviceControlPayload.KEYPAD_TIME, 99);
        check(pad.seconds() == 5, "Fremder aendert die Zeit");
        pad.control(other, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("0000"));
        check(!powered(h, at), "Fremder aendert den Code");
        pad.control(other, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("1111"));
        check(!h.getBlockState(at).getValue(KeypadBlock.BLOCKED), "nach 2 Fehlern schon gesperrt");
        pad.control(other, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("2222"));
        check(h.getBlockState(at).getValue(KeypadBlock.BLOCKED), "nach 3 Fehlern nicht gesperrt");
        pad.control(other, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("55667788"));
        check(!powered(h, at), "gesperrtes Panel nimmt richtigen Code an");
        KeypadBlockEntity second = pad(h, CTRL.west().north(2));
        second.claim(owner);
        second.control(owner, DeviceControlPayload.KEYPAD_SAME, 0);
        second.control(other, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("55667788"));
        check(second.hasCode() && powered(h, CTRL.west().north(2)), "Gleicher PIN wird nicht uebernommen");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "keypad", timeoutTicks = 120)
    public static void redstoneOnlyDoorIgnoresHand(GameTestHelper h) {
        DoorBlockEntity door = door(h);
        ServerPlayer p = player(h, "keypad_hand");
        BlockPos low = h.absolutePos(CTRL.offset(1, 0, 0));
        door.toggleRedstoneOnly();
        check(door.redstoneOnly(), "Sperre nicht an");
        h.getLevel().getBlockState(low).useWithoutItem(h.getLevel(), p, new BlockHitResult(Vec3.atCenterOf(low), Direction.NORTH, low, false));
        check(!door.open() && door.closed(), "gesperrtes Tor oeffnet per Hand");
        check(!h.getLevel().getBlockState(low).getCollisionShape(h.getLevel(), low).isEmpty(), "gesperrtes Tor nach Klick ohne Hitbox");
        check(door.toggleByHand() != null && !door.open(), "Umschalt-Klick an der Steuerung oeffnet gesperrtes Tor");
        check(door.saveWithoutMetadata(h.getLevel().registryAccess()).getBoolean("RedstoneOnly"), "Sperre nicht gespeichert");
        h.setBlock(CTRL.west(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
        check(door.open(), "Redstone oeffnet gesperrtes Tor nicht");
        h.setBlock(CTRL.west(), net.minecraft.world.level.block.Blocks.AIR);
        h.runAfterDelay(80, () -> {
            check(door.closed() && door.setOpen(true) == null && door.open(), "Terminal-Knopf oeffnet gesperrtes Tor nicht");
            door.toggleRedstoneOnly();
            check(!door.redstoneOnly(), "Sperre geht nicht aus");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "keypad", timeoutTicks = 120)
    public static void keypadNextToDoorIsOnlyWayAndNeedsLogin(GameTestHelper h) {
        DoorBlockEntity door = door(h);
        BlockPos hold = CTRL.offset(2, 0, 0), at = CTRL.offset(3, 0, 0), top = CTRL.offset(1, 2, 0);
        h.setBlock(hold, net.minecraft.world.level.block.Blocks.STONE);
        h.setBlock(at, DoorRegistry.KEYPAD.get().defaultBlockState().setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.WALL)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.EAST));
        if (!(h.getBlockEntity(at) instanceof KeypadBlockEntity pad)) throw new GameTestAssertException("kein Code-Panel");
        ServerPlayer p = player(h, "keypad_guard");
        pad.claim(p);
        pad.control(p, DeviceControlPayload.KEYPAD_SET, KeypadBlockEntity.encode("4321"));
        pad.control(p, DeviceControlPayload.KEYPAD_TIME, 1);
        check(door.keypadOnly() && door.keypads().size() == 1, "Code-Panel am Nachbarblock wird nicht erkannt");
        check(door.toggleByHand() != null && !door.open(), "Rechtsklick oeffnet trotz Code-Panel");
        check(door.setOpenFromOutside(true) != null && !door.open(), "Terminal-Knopf oeffnet trotz Code-Panel");
        h.setBlock(top, net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK);
        check(!door.open(), "fremdes Redstone oeffnet trotz Code-Panel");
        h.setBlock(top, net.minecraft.world.level.block.Blocks.AIR);
        pad.openFor(p);
        pad.control(p, DeviceControlPayload.KEYPAD_SET, KeypadBlockEntity.encode("1111"));
        pad.control(p, DeviceControlPayload.KEYPAD_TIME, 50);
        check(pad.seconds() == 1, "Zeit ohne Anmeldung geaendert");
        pad.control(p, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("4321"));
        check(powered(h, at) && door.open(), "Code-Panel am Nachbarblock oeffnet das Tor nicht");
        pad.control(p, DeviceControlPayload.KEYPAD_SET, KeypadBlockEntity.encode("1111"));
        h.runAfterDelay(30, () -> {
            check(!powered(h, at) && !door.open(), "Tor schliesst nach dem Signal nicht");
            pad.control(p, DeviceControlPayload.KEYPAD_TRY, KeypadBlockEntity.encode("1111"));
            check(powered(h, at), "neuer Code nach Anmeldung nicht gespeichert");
            h.setBlock(at, net.minecraft.world.level.block.Blocks.AIR);
            check(!door.keypadOnly(), "Tor bleibt ohne Code-Panel gesperrt");
            h.succeed();
        });
    }
}
