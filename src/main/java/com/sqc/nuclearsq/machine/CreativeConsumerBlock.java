package com.sqc.nuclearsq.machine;

import com.sqc.nuclearsq.registry.TestSourceRegistry;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class CreativeConsumerBlock extends Block implements EntityBlock {
    private final boolean energy;

    public CreativeConsumerBlock(Properties properties, boolean energy) {
        super(properties);
        this.energy = energy;
    }

    public boolean energy() {
        return energy;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CreativeConsumerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != TestSourceRegistry.CONSUMER_BE.get()) return null;
        return (l, p, s, be) -> ((CreativeConsumerBlockEntity) be).serverTick();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CreativeConsumerBlockEntity be) {
            be.report().forEach(player::sendSystemMessage);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
