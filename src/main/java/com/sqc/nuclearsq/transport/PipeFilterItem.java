package com.sqc.nuclearsq.transport;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public class PipeFilterItem extends BlockItem {
    public static final int SLOTS = 9;

    public PipeFilterItem(Block block, Properties props) {
        super(block, props);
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
            sp.openMenu(new SimpleMenuProvider((id, inv, p) -> new PipeFilterMenu(id, inv, hand), stack.getHoverName()), buf -> buf.writeByte(hand == InteractionHand.OFF_HAND ? 1 : 0));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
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
