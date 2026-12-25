package com.sqc.nuclearsq.tool;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class ToolbenchBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<ToolbenchBlock> CODEC = simpleCodec(ToolbenchBlock::new);
    public static final BooleanProperty SECOND = BooleanProperty.create("second");
    public static final String TITLE = "block.nuclearsq.toolbench_sqc";
    public static final int SWITCH = 0, TO_MODULES = 1, TO_WEAPONS = 2;

    public ToolbenchBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SECOND, false));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SECOND);
    }

    public static Direction toOther(BlockState state) {
        Direction side = state.getValue(FACING).getCounterClockWise();
        return state.getValue(SECOND) ? side.getOpposite() : side;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
        BlockPos other = ctx.getClickedPos().relative(toOther(state));
        return ctx.getLevel().isInWorldBounds(other) && ctx.getLevel().getBlockState(other).canBeReplaced(ctx) ? state : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        if (!level.isClientSide) level.setBlock(pos.relative(toOther(state)), state.setValue(SECOND, true), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction dir, BlockState other, LevelAccessor level, BlockPos pos, BlockPos otherPos) {
        if (dir == toOther(state) && !(other.is(this) && other.getValue(SECOND) != state.getValue(SECOND)
                && other.getValue(FACING) == state.getValue(FACING))) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, other, level, pos, otherPos);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            player.openMenu(crafting(ContainerLevelAccess.create(level, pos)));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static MenuProvider crafting(ContainerLevelAccess access) {
        return new SimpleMenuProvider((id, inv, p) -> new ToolbenchCraftMenu(id, inv, access), Component.translatable(TITLE));
    }

    public static MenuProvider weapons(ContainerLevelAccess access) {
        return new SimpleMenuProvider((id, inv, p) -> new com.sqc.nuclearsq.weapon.WeaponBenchMenu(id, inv, access), Component.translatable(TITLE));
    }

    public static MenuProvider modules(ContainerLevelAccess access) {
        return new SimpleMenuProvider((id, inv, p) -> new ToolbenchMenu(id, inv, access), Component.translatable(TITLE));
    }
}
