package com.sqc.nuclearsq.reactor;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.BlockHitResult;
import com.sqc.nuclearsq.multiblock.Waterlog;

public class FuelRodHeadBlock extends WaterlogBlock {
    public static final int ROD_BLOCKS = 4;
    public static final IntegerProperty HULL = IntegerProperty.create("hull", 1, 4);

    private final int tier;

    public FuelRodHeadBlock(Properties properties) {
        this(properties, 1);
    }

    public FuelRodHeadBlock(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any().setValue(Waterlog.WATERLOGGED, false)
                .setValue(HULL, 1)
                .setValue(ReactorProps.ROD_FORMED, false)
                .setValue(ReactorProps.DRIVEN, false)
                .setValue(ReactorProps.GLOWING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ReactorProps.ROD_FORMED, ReactorProps.DRIVEN, ReactorProps.GLOWING, HULL, Waterlog.WATERLOGGED);
    }

    public int maxHull() {
        return Math.max(2, tier);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(ReactorProps.DRIVEN) ? Shapes.empty() : Shapes.block();
    }

    private static final VoxelShape HEAD_BOX = Block.box(1, 0, 1, 15, 16, 15);

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(ReactorProps.DRIVEN) ? Shapes.empty() : HEAD_BOX;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(ReactorProps.DRIVEN) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        player.displayClientMessage(Component.translatable(state.getValue(ReactorProps.ROD_FORMED)
                ? "message.nuclearsq.rod_needs_disassembly" : "message.nuclearsq.rod_needs_plant"), true);
        return InteractionResult.CONSUME;
    }

    private static int weakestHull(Level level, BlockPos head) {
        int min = 4;
        for (int i = 1; i <= ROD_BLOCKS; i++) {
            int t = FuelRodBlock.tier(level.getBlockState(head.below(i)));
            if (t > 0) min = Math.min(min, t);
        }
        return min;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!level.isClientSide && !newState.is(this) && state.getValue(ReactorProps.ROD_FORMED)) setRodFormed(level, pos, false);
        super.onRemove(state, level, pos, newState, moved);
    }

    static void rodBlockRemoved(Level level, BlockPos pos) {
        for (int i = 1; i <= ROD_BLOCKS; i++) {
            BlockState st = level.getBlockState(pos.above(i));
            if (st.getBlock() instanceof FuelRodHeadBlock) {
                if (st.getValue(ReactorProps.ROD_FORMED)) setRodFormed(level, pos.above(i), false);
                return;
            }
            if (!(st.getBlock() instanceof FuelRodBlock)) return;
        }
    }

    public static void setRodFormed(Level level, BlockPos head, boolean value) {
        int hull = value ? weakestHull(level, head) : 1;
        for (int i = 0; i <= ROD_BLOCKS; i++) {
            BlockPos p = head.below(i);
            BlockState st = level.getBlockState(p);
            if (!st.hasProperty(ReactorProps.ROD_FORMED)) continue;
            BlockState next = st.setValue(ReactorProps.ROD_FORMED, value);
            if (next.hasProperty(ReactorProps.GLOWING)) {
                next = next.setValue(ReactorProps.GLOWING, value);
            }
            if (next.hasProperty(HULL)) next = next.setValue(HULL, hull);
            if (!value && next.hasProperty(ReactorProps.DRIVEN)) {
                next = next.setValue(ReactorProps.DRIVEN, false);
            }
            if (next != st) level.setBlock(p, next, 3);
        }
    }
}
