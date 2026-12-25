package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataRegistry;
import com.sqc.nuclearsq.data.ScreenGrid;
import com.sqc.nuclearsq.data.TrendMenu;
import com.sqc.nuclearsq.data.TrendRecorderBlock;
import com.sqc.nuclearsq.data.TrendRecorderBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class TrendRecorderTests {
    private TrendRecorderTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "trend_recorder", timeoutTicks = 20)
    public static void recorderJoinsAndSwitches(GameTestHelper h) {
        for (int x = 1; x <= 2; x++)
            h.setBlock(new BlockPos(x, 2, 2), DataRegistry.TREND_PANEL.get().defaultBlockState().setValue(DataPanelBlock.FACING, Direction.NORTH));
        ScreenGrid.Layout l = TrendRecorderBlock.layout(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)));
        if (l.w() != 2 || l.h() != 1) throw new GameTestAssertException("Schreiber 2x1 erwartet, " + l.w() + "x" + l.h());
        if (!(h.getLevel().getBlockEntity(l.origin()) instanceof TrendRecorderBlockEntity be)) throw new GameTestAssertException("kein Ursprung");
        be.refresh();
        if (be.net() || !be.channel(0).on() || be.channel(1).on()) throw new GameTestAssertException("Startzustand falsch");
        new TrendMenu(0, l.origin()).clickMenuButton(AuditFixTests.testPlayer(h), 1);
        if (be.range() != 1) throw new GameTestAssertException("Zeitraum nicht umgeschaltet");
        new TrendMenu(0, l.origin()).clickMenuButton(AuditFixTests.testPlayer(h), 2);
        if (be.channel(0).on()) throw new GameTestAssertException("Kurve 1 ohne Netz nicht aus");
        CompoundTag tag = be.saveWithFullMetadata(h.getLevel().registryAccess());
        TrendRecorderBlockEntity copy = new TrendRecorderBlockEntity(l.origin(), h.getLevel().getBlockState(l.origin()));
        copy.loadWithComponents(tag, h.getLevel().registryAccess());
        if (copy.range() != 1 || copy.channel(0).on() || copy.count() != be.count()) throw new GameTestAssertException("Speichern verliert Einstellungen");
        h.succeed();
    }
}
