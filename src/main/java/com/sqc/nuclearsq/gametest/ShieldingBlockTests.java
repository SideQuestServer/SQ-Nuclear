package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.radiation.ProtectionRegistry;
import com.sqc.nuclearsq.radiation.ConnectedShieldBlock;
import com.sqc.nuclearsq.radiation.RadiationValues;
import com.sqc.nuclearsq.radiation.ShieldBlock;
import com.sqc.nuclearsq.radiation.Shielding;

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
        if (lead != RadiationValues.SHIELD_LEAD) throw new GameTestAssertException("Bleiblock: " + lead);
        double concrete = Shielding.transmission(ProtectionRegistry.RADIATION_CONCRETE.get().defaultBlockState());
        if (concrete != RadiationValues.SHIELD_HEAVY_CONCRETE) throw new GameTestAssertException("Strahlenschutzbeton: " + concrete);
        double glass = Shielding.transmission(ProtectionRegistry.LEAD_GLASS.get().defaultBlockState());
        if (!(glass < 1.0)) throw new GameTestAssertException("Bleiglas schirmt nicht ab: " + glass);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "shield_blocks", timeoutTicks = 20)
    public static void decoBlocksShieldOnlyWithInsert(GameTestHelper h) {
        for (var b : ProtectionRegistry.DECO) {
            BlockState st = b.get().defaultBlockState();
            if (!(b.get() instanceof ConnectedShieldBlock)) throw new GameTestAssertException(b.getId() + " ist kein Verbund-Block");
            if (Shielding.transmission(st) != 1.0) throw new GameTestAssertException(b.getId() + " schirmt ohne Einlage ab");
            double v = Shielding.transmission(st.setValue(ShieldBlock.SEALED, true));
            if (v != RadiationValues.SHIELD_SEALED) throw new GameTestAssertException(b.getId() + " mit Einlage: " + v);
        }
        BlockState lead = ProtectionRegistry.LEAD_BLOCK.get().defaultBlockState();
        BlockState concrete = ProtectionRegistry.RADIATION_CONCRETE.get().defaultBlockState();
        if (Shielding.transmission(lead) != RadiationValues.SHIELD_LEAD) throw new GameTestAssertException("Bleiblock ohne Einlage: " + Shielding.transmission(lead));
        if (Shielding.transmission(concrete) != RadiationValues.SHIELD_HEAVY_CONCRETE) throw new GameTestAssertException("Beton ohne Einlage: " + Shielding.transmission(concrete));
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
}
