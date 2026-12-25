package com.sqc.nuclearsq.compat.create;

import com.simibubi.create.api.contraption.BlockMovementChecks;
import com.simibubi.create.api.contraption.BlockMovementChecks.CheckResult;
import com.sqc.nuclearsq.door.DoorPanelBlock;
import com.sqc.nuclearsq.power.RtgBlock;
import com.sqc.nuclearsq.power.SolarCollectorBlock;
import com.sqc.nuclearsq.spent.LargeCastorBlock;
import com.sqc.nuclearsq.tool.ToolbenchBlock;
import com.sqc.nuclearsq.transport.BigPipeBlock;
import com.sqc.nuclearsq.transport.PowerMastBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class PartsAttachment {
    private PartsAttachment() {}

    static void register() {
        BlockMovementChecks.registerAttachedCheck((s, level, pos, d) -> together(s, level, pos, d) ? CheckResult.SUCCESS : CheckResult.PASS);
    }

    public static boolean together(BlockState s, Level level, BlockPos pos, Direction d) {
        BlockPos next = pos.relative(d);
        BlockState o = level.getBlockState(next);
        Block b = s.getBlock();
        if (!o.is(b)) return false;
        if (b instanceof PowerMastBlock m) return d.getAxis() == Direction.Axis.Y && o.getValue(m.part()) == s.getValue(m.part()) + d.getStepY();
        if (b instanceof RtgBlock) return d.getAxis() == Direction.Axis.Y && o.getValue(RtgBlock.HALF) != s.getValue(RtgBlock.HALF);
        if (b instanceof LargeCastorBlock) return LargeCastorBlock.master(next, o).equals(LargeCastorBlock.master(pos, s));
        if (b instanceof SolarCollectorBlock) return SolarCollectorBlock.master(next, o).equals(SolarCollectorBlock.master(pos, s));
        if (b instanceof ToolbenchBlock) return d == ToolbenchBlock.toOther(s) && o.getValue(ToolbenchBlock.SECOND) != s.getValue(ToolbenchBlock.SECOND);
        if (b instanceof BigPipeBlock) {
            Direction.Axis a = s.getValue(BigPipeBlock.AXIS);
            return o.getValue(BigPipeBlock.AXIS) == a && BigPipeBlock.origin(next, a, o.getValue(BigPipeBlock.QUAD)).equals(BigPipeBlock.origin(pos, a, s.getValue(BigPipeBlock.QUAD)));
        }
        return b instanceof DoorPanelBlock && d.getAxis() != s.getValue(DoorPanelBlock.AXIS)
                && o.getValue(DoorPanelBlock.AXIS) == s.getValue(DoorPanelBlock.AXIS) && o.getValue(DoorPanelBlock.TURN) == s.getValue(DoorPanelBlock.TURN);
    }
}
