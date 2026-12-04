package com.sqc.nuclearsq.crane;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class CraneDataPortBlock extends CraneRailBlock implements EntityBlock {
    public static final MapCodec<CraneDataPortBlock> PORT_CODEC = simpleCodec(CraneDataPortBlock::new);

    public CraneDataPortBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return PORT_CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CraneDataPortBlockEntity(pos, state);
    }
}
