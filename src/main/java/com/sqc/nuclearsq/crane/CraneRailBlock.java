package com.sqc.nuclearsq.crane;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;

public class CraneRailBlock extends Block {
    public static final MapCodec<CraneRailBlock> CODEC = simpleCodec(CraneRailBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public CraneRailBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockState n = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d));
            if (n.getBlock() instanceof CraneRailBlock && n.getValue(AXIS) == d.getAxis()) return defaultBlockState().setValue(AXIS, d.getAxis());
        }
        return defaultBlockState().setValue(AXIS, ctx.getHorizontalDirection().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return switch (rot) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Nullable
    public static CraneEndBlockEntity findCrane(Level level, BlockPos pos, Direction.Axis axis) {
        CraneEndBlockEntity c = at(level, pos);
        if (c != null) return c;
        for (Direction d : new Direction[] {Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE),
                Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE)}) {
            for (int k = 1; k <= 256; k++) {
                BlockPos p = pos.relative(d, k);
                if (!level.isLoaded(p)) break;
                BlockState s = level.getBlockState(p);
                if (!(s.getBlock() instanceof CraneRailBlock) || s.getValue(AXIS) != axis) break;
                c = at(level, p);
                if (c != null) return c;
            }
        }
        return null;
    }

    @Nullable
    private static CraneEndBlockEntity at(Level level, BlockPos rail) {
        return level.isLoaded(rail.above()) && level.getBlockEntity(rail.above()) instanceof CraneEndBlockEntity c ? c.masterEnd() : null;
    }
}
