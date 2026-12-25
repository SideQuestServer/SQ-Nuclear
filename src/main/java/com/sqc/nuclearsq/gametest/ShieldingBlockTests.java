package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.radiation.ProtectionRegistry;
import com.sqc.nuclearsq.radiation.ConnectedShieldBlock;
import com.sqc.nuclearsq.radiation.LeadGlassBlock;
import com.sqc.nuclearsq.radiation.RadiationValues;
import com.sqc.nuclearsq.radiation.ShieldBlock;
import com.sqc.nuclearsq.radiation.Shielding;
import com.sqc.nuclearsq.transport.TransportRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class ShieldingBlockTests {
    private ShieldingBlockTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "shield_blocks", timeoutTicks = 20)
    public static void shieldingBlocksAreRecognized(GameTestHelper h) {
        double lead = Shielding.transmission(ProtectionRegistry.LEAD_BLOCK.get().defaultBlockState());
        if (lead != RadiationValues.SHIELD_BLOCK) throw new GameTestAssertException("Bleiblock: " + lead);
        double concrete = Shielding.transmission(ProtectionRegistry.RADIATION_CONCRETE.get().defaultBlockState());
        if (concrete != RadiationValues.SHIELD_BLOCK) throw new GameTestAssertException("Strahlenschutzbeton: " + concrete);
        double glass = Shielding.transmission(ProtectionRegistry.LEAD_GLASS.get().defaultBlockState());
        if (glass != RadiationValues.SHIELD_BLOCK) throw new GameTestAssertException("Bleiglas: " + glass);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "shield_blocks", timeoutTicks = 20)
    public static void decoBlocksShieldLikeTheOthersAndSealWithInsert(GameTestHelper h) {
        for (var b : ProtectionRegistry.DECO) {
            BlockState st = b.get().defaultBlockState();
            if (!(b.get() instanceof ConnectedShieldBlock)) throw new GameTestAssertException(b.getId() + " ist kein Verbund-Block");
            if (Shielding.transmission(st) != RadiationValues.SHIELD_BLOCK) throw new GameTestAssertException(b.getId() + " ohne Einlage: " + Shielding.transmission(st));
            double v = Shielding.transmission(st.setValue(ShieldBlock.SEALED, true));
            if (v != RadiationValues.SHIELD_SEALED) throw new GameTestAssertException(b.getId() + " mit Einlage: " + v);
        }
        BlockState lead = ProtectionRegistry.LEAD_BLOCK.get().defaultBlockState();
        BlockState concrete = ProtectionRegistry.RADIATION_CONCRETE.get().defaultBlockState();
        if (Shielding.transmission(lead) != RadiationValues.SHIELD_BLOCK) throw new GameTestAssertException("Bleiblock ohne Einlage: " + Shielding.transmission(lead));
        if (Shielding.transmission(concrete) != RadiationValues.SHIELD_BLOCK) throw new GameTestAssertException("Beton ohne Einlage: " + Shielding.transmission(concrete));
        if (Shielding.transmission(lead.setValue(ShieldBlock.SEALED, true)) != RadiationValues.SHIELD_SEALED) throw new GameTestAssertException("Bleiblock mit Einlage nicht dicht");
        if (Shielding.transmission(concrete.setValue(ShieldBlock.SEALED, true)) != RadiationValues.SHIELD_SEALED) throw new GameTestAssertException("Beton mit Einlage nicht dicht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "shield_blocks", timeoutTicks = 20)
    public static void insertSealsBlockAndBlocksConnect(GameTestHelper h) {
        BlockPos a = new BlockPos(1, 2, 1), b = new BlockPos(2, 2, 1);
        h.setBlock(a, ProtectionRegistry.LEAD_PLATING.get());
        h.setBlock(b, ProtectionRegistry.LEAD_PLATING.get());
        BlockState sa = h.getBlockState(a);
        boolean joined = false;
        for (Direction d : Direction.Plane.HORIZONTAL) joined |= sa.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d));
        if (!joined) throw new GameTestAssertException("Nachbarbloecke verbinden sich nicht");
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(ProtectionRegistry.SHIELD_INSERT.get(), 2);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos abs = h.absolutePos(a);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        sa.useItemOn(stack, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        if (!h.getBlockState(a).getValue(ShieldBlock.SEALED)) throw new GameTestAssertException("Block nach Einlage nicht dicht");
        if (stack.getCount() != 1) throw new GameTestAssertException("Einlage nicht verbraucht: " + stack.getCount());
        h.getBlockState(a).useItemOn(stack, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        if (stack.getCount() != 1) throw new GameTestAssertException("Zweite Einlage auf dichtem Block verbraucht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "shield_blocks", timeoutTicks = 20)
    public static void leadGlassJoinsAndWrenchSwitchesPane(GameTestHelper h) {
        LeadGlassBlock glass = ProtectionRegistry.LEAD_GLASS.get();
        BlockPos[] pane = {new BlockPos(1, 2, 1), new BlockPos(2, 2, 1), new BlockPos(2, 3, 1)};
        for (BlockPos p : pane) h.setBlock(p, glass);
        glassLook(h, pane[0], 1, 1);
        glassLook(h, pane[1], 1, 2);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack wrench = new ItemStack(TransportRegistry.WRENCH.get());
        BlockPos abs = h.absolutePos(pane[1]);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        for (int i = 1; i <= LeadGlassBlock.STYLES; i++) {
            h.getBlockState(pane[1]).useItemOn(wrench, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
            int style = i % LeadGlassBlock.STYLES + 1;
            glassLook(h, pane[0], style, 1);
            glassLook(h, pane[1], style, 2);
            glassLook(h, pane[2], style, 1);
            if (Shielding.transmission(h.getBlockState(pane[1])) != RadiationValues.SHIELD_BLOCK) throw new GameTestAssertException("Form " + style + " schirmt anders ab");
        }
        p.setShiftKeyDown(true);
        h.getBlockState(pane[1]).useItemOn(wrench, h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        glassLook(h, pane[0], 1, 0);
        glassLook(h, pane[1], 2, 0);
        glassLook(h, pane[2], 1, 0);
        h.succeed();
    }

    private static void glassLook(GameTestHelper h, BlockPos pos, int style, int joined) {
        BlockState st = h.getBlockState(pos);
        int n = 0;
        for (Direction d : Direction.values()) if (st.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) n++;
        if (st.getValue(LeadGlassBlock.STYLE) != style || n != joined)
            throw new GameTestAssertException(pos + ": Form " + st.getValue(LeadGlassBlock.STYLE) + " mit " + n + " Verbindungen statt " + style + " mit " + joined);
    }
}
