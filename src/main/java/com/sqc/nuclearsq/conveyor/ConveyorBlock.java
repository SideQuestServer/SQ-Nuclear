package com.sqc.nuclearsq.conveyor;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class ConveyorBlock extends Block implements EntityBlock, Conveyor {
    private final int speed;

    protected ConveyorBlock(Properties props, int speed) {
        super(props);
        this.speed = speed;
    }

    @Override
    public int speed() {
        return speed;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ConveyorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return type == ConveyorRegistry.BE.get() ? (l, p, s, be) -> ((ConveyorBlockEntity) be).tick(s) : null;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moving) {
        if (!moving && !state.is(now.getBlock()) && level.getBlockEntity(pos) instanceof ConveyorBlockEntity be) be.dropAll();
        super.onRemove(state, level, pos, now, moving);
    }
}
