package com.sqc.nuclearsq.kit;

import java.util.List;

import com.sqc.nuclearsq.machine.big.BigMachine;
import com.sqc.nuclearsq.multiblock.MultiblockStructure;
import com.sqc.nuclearsq.registry.ModDataComponents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class MachineKitItem extends Item {
    public final String kitId;

    public MachineKitItem(String kitId, Properties props) {
        super(props);
        this.kitId = kitId;
    }

    public MachineKits.Def def() {
        return MachineKits.def(kitId);
    }

    private boolean dyeable() {
        return kitId.equals(BigMachine.VENT_STACK.id);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack kit, ItemStack held, Slot slot, ClickAction action, Player player, SlotAccess access) {
        if (action != ClickAction.SECONDARY || !dyeable() || !(held.getItem() instanceof DyeItem dye) || !slot.allowModification(player)) return false;
        DyeColor now = kit.getOrDefault(DataComponents.BASE_COLOR, DyeColor.RED);
        if (dye.getDyeColor() == now) return true;
        if (dye.getDyeColor() == DyeColor.RED) kit.remove(DataComponents.BASE_COLOR);
        else kit.set(DataComponents.BASE_COLOR, dye.getDyeColor());
        if (!player.getAbilities().instabuild) held.shrink(1);
        player.playSound(SoundEvents.DYE_USE, 0.8f, 1f);
        return true;
    }

    public static BlockPos target(Level level, BlockPos clicked, net.minecraft.core.Direction face) {
        return MachineKits.free(level, clicked) ? clicked : clicked.relative(face);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        Level level = ctx.getLevel();
        if (player == null) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        MachineKits.Placement pl = MachineKits.placement(level, def(), target(level, ctx.getClickedPos(), ctx.getClickedFace()),
                player.getDirection());
        return build(player, level, ctx.getItemInHand(), pl) ? InteractionResult.CONSUME : InteractionResult.FAIL;
    }

    public static boolean build(Player player, Level level, ItemStack stack, MachineKits.Placement pl) {
        if (!player.mayBuild()) return false;
        List<BlockPos> blocked = MachineKits.blocked(level, pl, player);
        if (!blocked.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.kit.blocked", blocked.size())
                    .withStyle(ChatFormatting.RED), true);
            return false;
        }
        int gap = MachineKits.windGap(level, pl);
        if (gap > 0) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.kit.wind_gap", gap).withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!MachineKits.place(level, pl, player)) return false;
        MachineKits.restoreEnergy(level, pl, stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0));
        MachineKits.restoreFluid(level, pl, stack.getOrDefault(ModDataComponents.STORED_FLUID.get(), net.neoforged.neoforge.fluids.SimpleFluidContent.EMPTY));
        MachineKits.restoreColor(level, pl, stack.get(DataComponents.BASE_COLOR));
        Component name = stack.getHoverName();
        if (!player.getAbilities().instabuild) stack.shrink(1);
        player.displayClientMessage(Component.translatable("message.nuclearsq.kit.placed", name), true);
        return true;
    }

    public static boolean buildFar(Player player, boolean offhand, BlockPos target, int rot) {
        ItemStack stack = player.getItemInHand(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
        if (!(stack.getItem() instanceof MachineKitItem kit) || kit.def() == null || (rot & ~3) != 0) return false;
        Level level = player.level();
        if (!level.isLoaded(target)) return false;
        MachineKits.Placement pl = MachineKits.placement(level, kit.def(), target, rot);
        int range = com.sqc.nuclearsq.NuclearConfig.kitRange();
        if (MachineKits.distance(pl, player.getEyePosition()) > range) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.kit.too_far", range).withStyle(ChatFormatting.RED), true);
            return false;
        }
        return build(player, level, stack, pl);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        MultiblockStructure s = def().structure();
        tip.add(Component.translatable("item.nuclearsq.kit.size", s.width(), s.height(), s.depth()).withStyle(ChatFormatting.GRAY));
        int fe = stack.getOrDefault(ModDataComponents.STORED_ENERGY.get(), 0);
        if (fe > 0) tip.add(Component.translatable("item.nuclearsq.kit.stored_energy", String.format("%,d", fe)).withStyle(ChatFormatting.GOLD));
        net.neoforged.neoforge.fluids.SimpleFluidContent fl = stack.getOrDefault(ModDataComponents.STORED_FLUID.get(), net.neoforged.neoforge.fluids.SimpleFluidContent.EMPTY);
        if (!fl.isEmpty()) tip.add(Component.translatable("item.nuclearsq.kit.stored_fluid", String.format("%,d", fl.getAmount()), fl.copy().getHoverName()).withStyle(ChatFormatting.AQUA));
        if (dyeable()) {
            DyeColor c = stack.getOrDefault(DataComponents.BASE_COLOR, DyeColor.RED);
            tip.add(Component.translatable("item.nuclearsq.kit.color", Component.translatable("color.minecraft." + c.getName())).withColor(c.getTextColor()));
            tip.add(Component.translatable("item.nuclearsq.kit.color_tip").withStyle(ChatFormatting.DARK_AQUA));
        }
        tip.add(Component.translatable("item.nuclearsq.kit.tip1").withStyle(ChatFormatting.DARK_AQUA));
        tip.add(Component.translatable("item.nuclearsq.kit.tip2").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("item.nuclearsq.kit.tip3").withStyle(ChatFormatting.DARK_GRAY));
    }
}
