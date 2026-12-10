package com.sqc.nuclearsq.transport;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public class PipeFilterItem extends Item {
    public static final int SLOTS = 9;

    public PipeFilterItem(Properties props) {
        super(props);
    }

    public static NonNullList<ItemStack> list(ItemStack filter) {
        NonNullList<ItemStack> out = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
        filter.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(out);
        return out;
    }

    public static void store(ItemStack filter, List<ItemStack> items) {
        boolean any = false;
        for (ItemStack s : items) any |= !s.isEmpty();
        if (any) filter.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        else filter.remove(DataComponents.CONTAINER);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new PipeFilterMenu(id, inv, hand), stack.getHoverName()), buf -> buf.writeBoolean(hand == InteractionHand.OFF_HAND));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    static ItemInteractionResult install(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!WrenchItem.mayUse(level, pos, player) || !(level.getBlockEntity(pos) instanceof ConduitBlockEntity be)) return ItemInteractionResult.FAIL;
        Direction d = ((ConduitBlock) state.getBlock()).clickedSide(state, be.conn(), pos, hit);
        ItemStack old = be.setFilter(d, stack);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old);
        player.displayClientMessage(Component.translatable("message.nuclearsq.pipe_filter.set", Component.translatable("direction.nuclearsq." + d.getName())), true);
        return ItemInteractionResult.SUCCESS;
    }

    static InteractionResult remove(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown() || !(level.getBlockEntity(pos) instanceof ConduitBlockEntity be)) return InteractionResult.PASS;
        Direction d = ((ConduitBlock) state.getBlock()).clickedSide(state, be.conn(), pos, hit);
        if (be.filter(d).isEmpty()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!WrenchItem.mayUse(level, pos, player)) return InteractionResult.FAIL;
        player.getInventory().placeItemBackInInventory(be.setFilter(d, ItemStack.EMPTY));
        player.displayClientMessage(Component.translatable("message.nuclearsq.pipe_filter.removed", Component.translatable("direction.nuclearsq." + d.getName())), true);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        MutableComponent names = null;
        for (ItemStack s : list(stack)) {
            if (s.isEmpty()) continue;
            names = names == null ? Component.empty().append(s.getHoverName()) : names.append(", ").append(s.getHoverName());
        }
        tip.add(names == null ? Component.translatable("tooltip.nuclearsq.pipe_filter.empty").withStyle(ChatFormatting.GRAY)
                : Component.translatable("tooltip.nuclearsq.pipe_filter.items", names).withStyle(ChatFormatting.GRAY));
    }
}
