package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearConfig;
import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.kit.KitRegistry;
import com.sqc.nuclearsq.kit.MachineKitItem;
import com.sqc.nuclearsq.kit.MachineKits;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class KitFarPlaceTests {
    private static final String FLOOR = "floor";
    private static final String KIT = "main_coolant_pump";
    private static final BlockPos TARGET = new BlockPos(7, 4, 4);

    private KitFarPlaceTests() {}

    private static FakePlayer player(GameTestHelper h, double distance) {
        FakePlayer p = FakePlayerFactory.getMinecraft(h.getLevel());
        Vec3 at = Vec3.atBottomCenterOf(h.absolutePos(TARGET)).add(0, 0, -distance);
        p.setPos(at.x, at.y, at.z);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(KitRegistry.KITS.get(KIT).get()));
        p.getAbilities().instabuild = false;
        return p;
    }

    private static MachineKits.Placement placement(GameTestHelper h) {
        return MachineKits.placement(h.getLevel(), MachineKits.def(KIT), h.absolutePos(TARGET), 0);
    }

    @GameTest(template = FLOOR, batch = "kit_far_in_range", timeoutTicks = 40)
    public static void farPlaceInRangeBuilds(GameTestHelper h) {
        FakePlayer p = player(h, NuclearConfig.kitRange() - 6);
        MachineKits.Placement pl = placement(h);
        if (!MachineKitItem.buildFar(p, false, h.absolutePos(TARGET), 0)) throw new GameTestAssertException("In Reichweite nicht gebaut");
        if (!h.getLevel().getBlockState(pl.anchor()).is(pl.def().controller())) throw new GameTestAssertException("Controller fehlt");
        if (!p.getMainHandItem().isEmpty()) throw new GameTestAssertException("Kit nicht verbraucht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "kit_far_out_of_range", timeoutTicks = 40)
    public static void farPlaceOutOfRangeRefused(GameTestHelper h) {
        FakePlayer p = player(h, NuclearConfig.kitRange() + 12);
        MachineKits.Placement pl = placement(h);
        if (MachineKitItem.buildFar(p, false, h.absolutePos(TARGET), 0)) throw new GameTestAssertException("Ausser Reichweite gebaut");
        if (h.getLevel().getBlockState(pl.anchor()).is(pl.def().controller())) throw new GameTestAssertException("Controller gesetzt");
        if (p.getMainHandItem().isEmpty()) throw new GameTestAssertException("Kit verbraucht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "kit_far_blocked", timeoutTicks = 40)
    public static void farPlaceBlockedRefused(GameTestHelper h) {
        FakePlayer p = player(h, 10);
        MachineKits.Placement pl = placement(h);
        BlockPos stone = pl.footprint().get(pl.footprint().size() - 1);
        h.getLevel().setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        if (MachineKitItem.buildFar(p, false, h.absolutePos(TARGET), 0)) throw new GameTestAssertException("Trotz Hindernis gebaut");
        if (p.getMainHandItem().isEmpty()) throw new GameTestAssertException("Kit verbraucht");
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "kit_far_rotation", timeoutTicks = 40)
    public static void farPlaceKeepsRotation(GameTestHelper h) {
        FakePlayer p = player(h, 12);
        MachineKits.Placement pl = MachineKits.placement(h.getLevel(), MachineKits.def(KIT), h.absolutePos(TARGET), 1);
        if (!MachineKitItem.buildFar(p, false, h.absolutePos(TARGET), 1)) throw new GameTestAssertException("Gedreht nicht gebaut");
        for (BlockPos f : pl.footprint()) {
            if (h.getLevel().getBlockState(f).isAir()) throw new GameTestAssertException("Feld leer bei Drehung 1: " + f);
        }
        h.succeed();
    }
}
