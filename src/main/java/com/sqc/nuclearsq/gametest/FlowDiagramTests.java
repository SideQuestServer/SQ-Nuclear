package com.sqc.nuclearsq.gametest;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataRegistry;
import com.sqc.nuclearsq.data.FlowDiagramBlock;
import com.sqc.nuclearsq.data.FlowDiagramBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class FlowDiagramTests {
    private FlowDiagramTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "flow_diagram", timeoutTicks = 20)
    public static void flowDiagramLayersLoopsAndNeedsNet(GameTestHelper h) {
        List<FlowDiagramBlockEntity.Edge> loop = List.of(new FlowDiagramBlockEntity.Edge(0, 1, 0, 10), new FlowDiagramBlockEntity.Edge(1, 2, 0, 10),
                new FlowDiagramBlockEntity.Edge(2, 0, 0, 10), new FlowDiagramBlockEntity.Edge(0, 3, 0, 0));
        int[] l = FlowDiagramBlockEntity.layers(4, loop);
        if (l[0] != 0 || l[1] != 1 || l[2] != 2 || l[3] != 1) throw new GameTestAssertException("Kreislauf falsch geordnet: " + java.util.Arrays.toString(l));
        h.setBlock(new BlockPos(2, 2, 2), DataRegistry.FLOW_DIAGRAM.get().defaultBlockState().setValue(DataPanelBlock.FACING, Direction.NORTH));
        BlockPos o = FlowDiagramBlock.layout(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2))).origin();
        if (!(h.getLevel().getBlockEntity(o) instanceof FlowDiagramBlockEntity be)) throw new GameTestAssertException("kein Fliessbild");
        be.refresh();
        if (be.net() || !be.nodes().isEmpty() || !be.edges().isEmpty()) throw new GameTestAssertException("ohne Netz eine Anlage");
        h.succeed();
    }
}
