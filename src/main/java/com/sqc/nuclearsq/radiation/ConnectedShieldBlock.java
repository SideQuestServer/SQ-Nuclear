package com.sqc.nuclearsq.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

public class ConnectedShieldBlock extends ShieldBlock {
    public ConnectedShieldBlock(BlockBehaviour.Properties props) {
        super(RadiationValues.SHIELD_BLOCK, props);
        BlockState st = defaultBlockState();
        for (Direction d : Direction.values()) st = st.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), false);
        registerDefaultState(st);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        for (Direction d : Direction.values()) builder.add(PipeBlock.PROPERTY_BY_DIRECTION.get(d));
    }

    private boolean connects(BlockState other) {
        return other.is(this);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState st = defaultBlockState();
        BlockPos pos = ctx.getClickedPos();
        for (Direction d : Direction.values())
            st = st.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d), connects(ctx.getLevel().getBlockState(pos.relative(d))));
        return st;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(dir), connects(neighbor));
    }
}
