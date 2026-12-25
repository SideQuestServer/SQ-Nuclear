package com.sqc.nuclearsq.conveyor;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;

public interface Conveyor {
    DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    BooleanProperty POWERED = BlockStateProperties.POWERED;
    double PIXELS_PER_TICK = 1.6;

    int speed();

    int length(BlockState state);

    boolean accepts(BlockState state, Direction move, boolean fromAbove);

    boolean feeds(BlockState state, Direction dir);

    Direction out(BlockState state);

    Vec3 path(BlockState state, Direction move, double s, double side, double height);

    static Vec3 flat(Direction d, double s, double side, double y) {
        Direction r = d.getClockWise();
        return new Vec3(8 + d.getStepX() * (s - 8) + r.getStepX() * side, y, 8 + d.getStepZ() * (s - 8) + r.getStepZ() * side);
    }

    static boolean feeds(LevelReader level, BlockPos pos, Direction dir) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof Conveyor c ? c.feeds(s, dir) : extractor(s, dir);
    }

    static boolean accepts(LevelReader level, BlockPos pos, Direction dir) {
        BlockState s = level.getBlockState(pos);
        return s.getBlock() instanceof Conveyor c && c.accepts(s, dir, false);
    }

    static boolean extractor(BlockState s, Direction facing) {
        return s.is(com.sqc.nuclearsq.extractor.ExtractorRegistry.EXTRACTOR.get()) && s.getValue(FACING) == facing;
    }
}
