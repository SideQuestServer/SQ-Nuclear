package com.sqc.nuclearsq.crane;

import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.FMLEnvironment;

public class CraneRemoteItem extends Item {
    private static final String KEY = "crane";

    public CraneRemoteItem(Properties props) {
        super(props);
    }

    @Nullable
    public static UUID linked(ItemStack stack) {
        if (!(stack.getItem() instanceof CraneRemoteItem)) return null;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.hasUUID(KEY) ? tag.getUUID(KEY) : null;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        Level level = ctx.getLevel();
        if (player == null || !player.isShiftKeyDown() || !(level.getBlockEntity(ctx.getClickedPos()) instanceof CraneEndBlockEntity be)) return InteractionResult.PASS;
        if (!level.isClientSide) {
            if (!be.formed()) be.tryForm();
            CraneEndBlockEntity m = be.master() ? be : level.getBlockEntity(be.getBlockPos().relative(be.spanDir(), -be.span())) instanceof CraneEndBlockEntity mm ? mm : null;
            if (!be.formed() || m == null || m.id() == null) {
                player.displayClientMessage(be.statusLine(), true);
            } else {
                CompoundTag tag = new CompoundTag();
                tag.putUUID(KEY, m.id());
                CustomData.set(DataComponents.CUSTOM_DATA, ctx.getItemInHand(), tag);
                player.displayClientMessage(Component.translatable("message.nuclearsq.crane.linked", m.span()), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        UUID id = linked(stack);
        if (id == null) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable("message.nuclearsq.crane.remote_unlinked"), true);
            return InteractionResultHolder.fail(stack);
        }
        if (level.isClientSide && FMLEnvironment.dist.isClient()) com.sqc.nuclearsq.crane.client.CraneClient.openRemote(id);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        super.appendHoverText(stack, ctx, tip, flag);
        tip.add(Component.translatable(linked(stack) == null ? "tooltip.nuclearsq.crane_remote.unlinked" : "tooltip.nuclearsq.crane_remote.linked")
                .withStyle(linked(stack) == null ? ChatFormatting.GRAY : ChatFormatting.AQUA));
    }
}
