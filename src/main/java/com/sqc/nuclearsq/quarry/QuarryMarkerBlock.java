package com.sqc.nuclearsq.quarry;

import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public class QuarryMarkerBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 15, 12);

    public QuarryMarkerBlock(Properties props) {
        super(props);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (level instanceof ServerLevel sl) QuarryMarkers.get(sl).add(pos);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
        QuarryMarkers.get(level).add(pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (level instanceof ServerLevel sl && !now.is(this)) QuarryMarkers.get(sl).remove(pos);
        super.onRemove(state, level, pos, now, moved);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel sl) {
            QuarryMarkers markers = QuarryMarkers.get(sl);
            markers.add(pos);
            player.displayClientMessage(Component.translatable("message.nuclearsq.quarry_marker", reach(markers.onLine(pos, true), pos), reach(markers.onLine(pos, false), pos)), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static Component reach(List<BlockPos> line, BlockPos pos) {
        if (line.isEmpty()) return Component.translatable("message.nuclearsq.quarry_marker.none");
        BlockPos p = line.get(0);
        return Component.translatable("message.nuclearsq.quarry_marker.found", Math.abs(p.getX() - pos.getX()) + Math.abs(p.getZ() - pos.getZ()));
    }
}
