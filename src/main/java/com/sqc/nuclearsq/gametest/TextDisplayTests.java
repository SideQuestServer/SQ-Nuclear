package com.sqc.nuclearsq.gametest;

import java.util.List;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataPanelBlock;
import com.sqc.nuclearsq.data.DataRegistry;
import com.sqc.nuclearsq.data.TextDisplayBlock;
import com.sqc.nuclearsq.data.TextDisplayBlockEntity;
import com.sqc.nuclearsq.data.TextDisplayMenu;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class TextDisplayTests {
    private TextDisplayTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "text_display", timeoutTicks = 20)
    public static void textDisplayKeepsTextAndSettings(GameTestHelper h) {
        h.setBlock(new BlockPos(2, 2, 2), DataRegistry.TEXT_DISPLAY.get().defaultBlockState().setValue(DataPanelBlock.FACING, Direction.NORTH));
        h.setBlock(new BlockPos(3, 2, 2), DataRegistry.TEXT_DISPLAY.get().defaultBlockState().setValue(DataPanelBlock.FACING, Direction.NORTH));
        BlockPos o = TextDisplayBlock.layout(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2))).origin();
        if (TextDisplayBlock.layout(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2))).cells().size() != 2) throw new GameTestAssertException("zwei Anzeigen nicht verbunden");
        if (!(h.getLevel().getBlockEntity(o) instanceof TextDisplayBlockEntity be)) throw new GameTestAssertException("keine Textanzeige");
        be.setText("Halle 1 | §cWarnung" + "x".repeat(400));
        if (be.text().length() != TextDisplayBlockEntity.MAX_TEXT || be.text().indexOf('§') >= 0) throw new GameTestAssertException("Text nicht bereinigt");
        if (be.shown().size() != 2 || !be.shown().get(0).getString().equals("Halle 1")) throw new GameTestAssertException("Zeilen falsch: " + be.shown());
        TextDisplayMenu m = new TextDisplayMenu(0, o);
        m.clickMenuButton(AuditFixTests.testPlayer(h), 1);
        m.clickMenuButton(AuditFixTests.testPlayer(h), 11);
        m.clickMenuButton(AuditFixTests.testPlayer(h), 4);
        if (be.mode() != TextDisplayBlockEntity.MODE_SCROLL || be.size() != 3 || be.fg() != 4) throw new GameTestAssertException("Einstellungen nicht umgeschaltet");
        m.clickMenuButton(AuditFixTests.testPlayer(h), 3);
        if (be.source() != TextDisplayBlockEntity.SOURCE_NET || be.net() || !be.shown().isEmpty()) throw new GameTestAssertException("Quelle Netz ohne Netz zeigt etwas");
        if (!TextDisplayBlockEntity.messages(List.of()).isEmpty()) throw new GameTestAssertException("leeres Netz meldet etwas");
        be.setText("Neu");
        if (be.source() != TextDisplayBlockEntity.SOURCE_TEXT || !be.shown().get(0).getString().equals("Neu")) throw new GameTestAssertException("Text setzt die Quelle nicht zurueck");
        h.succeed();
    }
}
