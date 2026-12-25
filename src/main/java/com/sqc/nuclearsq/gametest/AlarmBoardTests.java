package com.sqc.nuclearsq.gametest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.AlarmBoardBlock;
import com.sqc.nuclearsq.data.AlarmBoardBlockEntity;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataRegistry;
import com.sqc.nuclearsq.data.DataSource;
import com.sqc.nuclearsq.data.DataValue;
import com.sqc.nuclearsq.data.ScreenGrid;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class AlarmBoardTests {
    private AlarmBoardTests() {}

    private static final String FLOOR = "floor";

    private record Fake(BlockPos pos, int state) implements DataSource {
        public Component name() {
            return Component.literal("P" + pos.getX());
        }

        public String type() {
            return "test";
        }

        public Component stateText() {
            return Component.empty();
        }

        public List<DataValue> values() {
            return List.of();
        }

        public void open(ServerPlayer player) {}
    }

    private static List<DataSource> net(int... states) {
        List<DataSource> out = new ArrayList<>();
        for (int i = 0; i < states.length; i++) out.add(new Fake(new BlockPos(i, 0, 0), states[i]));
        return out;
    }

    private static int fresh(List<AlarmBoardBlockEntity.Field> f) {
        int n = 0;
        for (AlarmBoardBlockEntity.Field x : f) if (x.fresh()) n++;
        return n;
    }

    @GameTest(template = FLOOR, batch = "alarm_board", timeoutTicks = 20)
    public static void acknowledgeLogic(GameTestHelper h) {
        Map<BlockPos, Integer> acked = new HashMap<>();
        var f = AlarmBoardBlockEntity.evaluate(net(DataSource.OK, DataSource.ALARM, DataSource.WARN, DataSource.OFF), acked);
        if (fresh(f) != 2) throw new GameTestAssertException("zwei neue Meldungen erwartet, " + fresh(f));
        if (!f.get(0).fresh() || f.get(0).state() != DataSource.ALARM) throw new GameTestAssertException("Störung nicht zuerst");
        if (AlarmBoardBlockEntity.acknowledge(f, acked) != 2) throw new GameTestAssertException("nicht zwei quittiert");
        f = AlarmBoardBlockEntity.evaluate(net(DataSource.OK, DataSource.ALARM, DataSource.WARN, DataSource.OFF), acked);
        if (fresh(f) != 0) throw new GameTestAssertException("nach Quittieren noch neu");
        f = AlarmBoardBlockEntity.evaluate(net(DataSource.OK, DataSource.WARN, DataSource.ALARM, DataSource.OFF), acked);
        if (fresh(f) != 1 || f.get(0).pos().getX() != 2) throw new GameTestAssertException("Warnung zu Störung nicht neu");
        f = AlarmBoardBlockEntity.evaluate(net(DataSource.OK, DataSource.ALARM, DataSource.OK, DataSource.OFF), acked);
        if (fresh(f) != 1 || f.get(0).pos().getX() != 1) throw new GameTestAssertException("Störung nach Warnung nicht neu");
        f = AlarmBoardBlockEntity.evaluate(net(DataSource.OK, DataSource.OK, DataSource.WARN), acked);
        if (fresh(f) != 1 || acked.size() != 0) throw new GameTestAssertException("Rückkehr zu OK löscht Quittung nicht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "alarm_board", timeoutTicks = 20)
    public static void boardJoinsAndStaysQuiet(GameTestHelper h) {
        for (int x = 1; x <= 3; x++) for (int y = 2; y <= 3; y++)
            h.setBlock(new BlockPos(x, y, 2), DataRegistry.ALARM.get().defaultBlockState().setValue(DataPanelBlock.FACING, Direction.NORTH));
        BlockPos any = h.absolutePos(new BlockPos(2, 3, 2));
        ScreenGrid.Layout l = AlarmBoardBlock.layout(h.getLevel(), any);
        if (l.w() != 3 || l.h() != 2) throw new GameTestAssertException("Tafel 3x2 erwartet, " + l.w() + "x" + l.h());
        if (!(h.getLevel().getBlockEntity(l.origin()) instanceof AlarmBoardBlockEntity be)) throw new GameTestAssertException("kein Ursprung");
        be.refresh();
        if (be.linked() || be.fresh() != 0) throw new GameTestAssertException("ohne Kabel verbunden");
        if (h.getLevel().getBlockState(any).getSignal(h.getLevel(), any, Direction.NORTH) != 0) throw new GameTestAssertException("Signal ohne Meldung");
        if (be.acknowledge() != 0) throw new GameTestAssertException("Quittung ohne Meldung");
        h.succeed();
    }
}
