package com.sqc.nuclearsq.gametest;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.AreaMonitorBlockEntity;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataRegistry;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataSources;
import com.sqc.nuclearsq.data.RadiationMapBlock;
import com.sqc.nuclearsq.data.RadiationMapBlockEntity;
import com.sqc.nuclearsq.radiation.RadiationManager;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class RadiationMapTests {
    private RadiationMapTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "radiation_map", timeoutTicks = 20)
    public static void radiationMapCollectsSensors(GameTestHelper h) {
        BlockPos rel = new BlockPos(3, 2, 3);
        h.setBlock(rel, DataRegistry.AREA_MONITOR.get().defaultBlockState()
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACE, AttachFace.FLOOR)
                .setValue(FaceAttachedHorizontalDirectionalBlock.FACING, Direction.NORTH));
        BlockPos abs = h.absolutePos(rel);
        if (!(h.getLevel().getBlockEntity(abs) instanceof AreaMonitorBlockEntity sensor)) throw new GameTestAssertException("kein Sensor");
        RadiationManager.emit(h.getLevel(), h.absolutePos(new BlockPos(5, 2, 3)), 0.01);
        sensor.measure();
        DataSource s = DataSources.at(h.getLevel(), abs);
        if (s == null) throw new GameTestAssertException("Sensor ist keine Datenquelle");
        List<RadiationMapBlockEntity.Point> pts = RadiationMapBlockEntity.collect(List.of(s));
        if (pts.size() != 1 || !pts.get(0).pos().equals(abs) || Math.abs(pts.get(0).rate() - sensor.rate()) > 1e-12)
            throw new GameTestAssertException("Sensor fehlt auf der Karte");
        if (Math.abs(pts.get(0).threshold() - sensor.threshold()) > 1e-15) throw new GameTestAssertException("Schwelle falsch");
        h.setBlock(new BlockPos(1, 2, 1), DataRegistry.RADIATION_MAP.get().defaultBlockState().setValue(DataPanelBlock.FACING, Direction.NORTH));
        BlockPos o = RadiationMapBlock.layout(h.getLevel(), h.absolutePos(new BlockPos(1, 2, 1))).origin();
        if (!(h.getLevel().getBlockEntity(o) instanceof RadiationMapBlockEntity be)) throw new GameTestAssertException("keine Strahlungskarte");
        be.refresh();
        if (be.net() || !be.points().isEmpty() || be.hottest() != null) throw new GameTestAssertException("ohne Netz ein Sensor");
        h.succeed();
    }
}
