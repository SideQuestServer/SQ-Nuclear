package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.camera.CameraBlock;
import com.sqc.nuclearsq.camera.CameraRegistry;
import com.sqc.nuclearsq.camera.MonitorBlock;
import com.sqc.nuclearsq.camera.MonitorBlockEntity;
import com.sqc.nuclearsq.data.DataRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class CameraTests {
    private CameraTests() {}

    private static final String FLOOR = "floor";

    private static BlockState camera(Direction facing, AttachFace face) {
        return CameraRegistry.CAMERA.get().defaultBlockState().setValue(CameraBlock.FACING, facing).setValue(CameraBlock.FACE, face);
    }

    @GameTest(template = FLOOR, batch = "camera", timeoutTicks = 40)
    public static void cameraOnDataCableReachesMonitor(GameTestHelper h) {
        BlockPos cable = new BlockPos(3, 3, 3);
        h.setBlock(cable, DataRegistry.CABLE.get().defaultBlockState());
        BlockState wall = camera(Direction.NORTH, AttachFace.WALL);
        BlockState top = camera(Direction.NORTH, AttachFace.FLOOR);
        if (!wall.canSurvive(h.getLevel(), h.absolutePos(cable.north())))
            throw new GameTestAssertException("Kamera haelt nicht seitlich am Datenkabel");
        if (!top.canSurvive(h.getLevel(), h.absolutePos(cable.above())))
            throw new GameTestAssertException("Kamera haelt nicht oben auf dem Datenkabel");
        h.setBlock(cable.north(), wall);
        h.setBlock(cable.south(), CameraRegistry.MONITOR.get().defaultBlockState().setValue(MonitorBlock.FACING, Direction.SOUTH));
        h.runAfterDelay(5, () -> {
            if (!(h.getLevel().getBlockEntity(h.absolutePos(cable.south())) instanceof MonitorBlockEntity m))
                throw new GameTestAssertException("Kein Kameramonitor");
            if (m.cameras().isEmpty()) throw new GameTestAssertException("Monitor erkennt die Kamera am Datenkabel nicht");
            h.succeed();
        });
    }

    @GameTest(template = FLOOR, batch = "camera", timeoutTicks = 40)
    public static void cameraNeedsNoPower(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 3, 3);
        h.setBlock(pos.south(), DataRegistry.CABLE.get().defaultBlockState());
        h.setBlock(pos, camera(Direction.NORTH, AttachFace.WALL));
        h.runAfterDelay(5, () -> {
            if (!(h.getLevel().getBlockEntity(h.absolutePos(pos)) instanceof com.sqc.nuclearsq.camera.CameraBlockEntity c) || !c.powered())
                throw new GameTestAssertException("Kamera sendet ohne Strom nicht");
            if (h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, h.absolutePos(pos), null) != null)
                throw new GameTestAssertException("Kamera sollte keinen Stromanschluss haben");
            h.succeed();
        });
    }
}
