package com.sqc.nuclearsq.gametest;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.data.DataSources;
import com.sqc.nuclearsq.well.WellBlock;
import com.sqc.nuclearsq.well.WellRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(NuclearSQ.MODID)
@PrefixGameTestTemplate(false)
public final class WellTests {
    private WellTests() {}

    private static final String FLOOR = "floor";

    @GameTest(template = FLOOR, batch = "well", timeoutTicks = 40)
    public static void bucketFillsWithWater(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 2, 2);
        place(h, rel);
        Player p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        BlockPos abs = h.absolutePos(rel.above());
        var hit = new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false);
        h.getLevel().getBlockState(abs).useItemOn(p.getMainHandItem(), h.getLevel(), p, InteractionHand.MAIN_HAND, hit);
        if (!p.getMainHandItem().is(Items.WATER_BUCKET)) throw new GameTestAssertException("Eimer nicht gefuellt: " + p.getMainHandItem());
        h.succeed();
    }

    private static void place(GameTestHelper h, BlockPos rel) {
        var st = WellRegistry.BLOCK.get().defaultBlockState();
        h.setBlock(rel, st);
        h.setBlock(rel.above(), st.setValue(WellBlock.HALF, DoubleBlockHalf.UPPER));
    }

    @GameTest(template = FLOOR, batch = "well", timeoutTicks = 40)
    public static void breakingTheTopRemovesTheBase(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 2, 2);
        place(h, rel);
        h.setBlock(rel.above(), net.minecraft.world.level.block.Blocks.AIR);
        h.assertBlockNotPresent(WellRegistry.BLOCK.get(), rel);
        h.succeed();
    }

    @GameTest(template = FLOOR, batch = "well", timeoutTicks = 60)
    public static void portDeliversWaterOnEverySide(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 2, 2);
        place(h, rel);
        BlockPos abs = h.absolutePos(rel);
        h.runAfterDelay(30, () -> {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, abs, d) == null) throw new GameTestAssertException("kein Anschluss " + d);
            }
            if (h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, abs, Direction.UP) != null) throw new GameTestAssertException("Anschluss oben");
            IFluidHandler cap = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, abs, Direction.NORTH);
            if (cap.fill(new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE) != 0) throw new GameTestAssertException("Brunnen nimmt Wasser an");
            FluidStack first = cap.drain(2000, IFluidHandler.FluidAction.EXECUTE);
            if (first.getFluid() != Fluids.WATER || first.getAmount() != 1000) throw new GameTestAssertException("Puffer " + first.getAmount());
            if (!cap.drain(100, IFluidHandler.FluidAction.EXECUTE).isEmpty()) throw new GameTestAssertException("Puffer nicht leer");
            if (!DataSources.isPort(h.getLevel(), abs) || DataSources.at(h.getLevel(), abs).values().isEmpty()) throw new GameTestAssertException("kein Datenanschluss");
            h.runAfterDelay(1, () -> {
                FluidStack next = cap.drain(1000, IFluidHandler.FluidAction.EXECUTE);
                if (next.getAmount() != 50) throw new GameTestAssertException("Rate " + next.getAmount() + " statt 50 mB pro Tick");
                h.succeed();
            });
        });
    }
}
