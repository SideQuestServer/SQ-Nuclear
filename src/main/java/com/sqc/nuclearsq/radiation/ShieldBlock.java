package com.sqc.nuclearsq.radiation;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

public class ShieldBlock extends Block {
    public static final BooleanProperty SEALED = BooleanProperty.create("sealed");

    private final double base;

    public ShieldBlock(double base, BlockBehaviour.Properties props) {
        super(props);
        this.base = base;
        registerDefaultState(defaultBlockState().setValue(SEALED, false));
    }

    public double base() {
        return base;
    }

    public static double transmission(BlockState st) {
        if (st.getValue(SEALED)) return RadiationValues.SHIELD_SEALED;
        return st.getBlock() instanceof ShieldBlock sb ? sb.base : 1.0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SEALED);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ProtectionRegistry.SHIELD_INSERT.get())) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (state.getValue(SEALED)) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.nuclearsq.shield.already"), true);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            level.setBlock(pos, state.setValue(SEALED, true), Block.UPDATE_ALL);
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
            player.displayClientMessage(Component.translatable("message.nuclearsq.shield.sealed"), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }
}
