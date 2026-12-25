package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.CoreMap;
import com.sqc.nuclearsq.data.CoreMapBlock;
import com.sqc.nuclearsq.data.CoreMapBlockEntity;
import com.sqc.nuclearsq.data.CoreMapMenu;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class CoreMapTests {
    private CoreMapTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "core_map", timeoutTicks = 20)
    public static void coreMapRoundTripAndViews(GameTestHelper h) {
        CoreMap m = new CoreMap(3, new int[] {0, 1, 2}, new int[] {0, 1, 2}, new byte[] {CoreMap.FUEL, CoreMap.CONTROL, CoreMap.BROKEN},
                new float[] {0.5f, 0.2f, 1f}, new float[] {0f, 0.75f, 0f}, new float[] {0.25f, 0f, 0f}, false);
        CoreMap r = CoreMap.read(m.write());
        if (r.size() != 3 || r.side() != 3 || r.type()[1] != CoreMap.CONTROL || Math.abs(r.rod()[1] - 0.75f) > 1e-3f || Math.abs(r.fuel()[0] - 0.25f) > 1e-3f)
            throw new GameTestAssertException("Kernkarte geht beim Speichern verloren");
        h.setBlock(new BlockPos(2, 2, 2), DataRegistry.CORE_MAP.get().defaultBlockState().setValue(DataPanelBlock.FACING, Direction.NORTH));
        BlockPos o = CoreMapBlock.layout(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2))).origin();
        if (!(h.getLevel().getBlockEntity(o) instanceof CoreMapBlockEntity be)) throw new GameTestAssertException("keine Kernkarte");
        be.refresh();
        if (be.net() || be.map() != null) throw new GameTestAssertException("ohne Netz ein Reaktor");
        new CoreMapMenu(0, o).clickMenuButton(AuditFixTests.testPlayer(h), 2);
        if (be.view() != CoreMapBlockEntity.VIEWS - 1) throw new GameTestAssertException("Ansicht nicht umgeschaltet");
        h.succeed();
    }
}
