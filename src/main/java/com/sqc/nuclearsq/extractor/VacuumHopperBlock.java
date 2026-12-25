package com.sqc.nuclearsq.extractor;

import java.util.EnumMap;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class VacuumHopperBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.FACING_HOPPER;
    private static final VoxelShape BOWL = Shapes.join(box(0, 9, 0, 16, 16, 16), box(2, 11, 2, 14, 16, 14), BooleanOp.ONLY_FIRST);
    private static final VoxelShape BODY = Shapes.or(BOWL, box(2, 4, 2, 14, 9, 14));
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    static {
        SHAPES.put(Direction.DOWN, Shapes.or(BODY, box(5, 1, 5, 11, 4, 11), box(4, 0, 4, 12, 1, 12)));
        for (Direction d : Direction.Plane.HORIZONTAL)
            SHAPES.put(d, Shapes.or(BODY, ItemExtractorBlock.rotated(new double[] {5, 1, 4, 11, 4, 11}, d), ItemExtractorBlock.rotated(new double[] {4.5, 1, 0, 11.5, 4, 4}, d)));
    }

    public VacuumHopperBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction d = ctx.getClickedFace().getOpposite();
        return defaultBlockState().setValue(FACING, d.getAxis() == Direction.Axis.Y ? Direction.DOWN : d);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) {
        return state.setValue(FACING, rot.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VacuumHopperBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide || type != ExtractorRegistry.HOPPER_BE.get()) return null;
        return (l, p, s, be) -> ((VacuumHopperBlockEntity) be).serverTick();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!moving && !state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof VacuumHopperBlockEntity be) Containers.dropContents(level, pos, be.buffer());
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof VacuumHopperBlockEntity be) {
            sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new VacuumHopperMenu(id, inv, pos, be.buffer(), be.filters(), be.menuData()),
                    Component.translatable("block.nuclearsq.vacuum_hopper_sqc")), buf -> buf.writeBlockPos(pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
