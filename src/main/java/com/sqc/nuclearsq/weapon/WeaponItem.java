package com.sqc.nuclearsq.weapon;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class WeaponItem extends Item {
    public WeaponItem(Properties props) {
        super(props);
    }

    public static WeaponParts parts(ItemStack stack) {
        return stack.getOrDefault(WeaponRegistry.PARTS.get(), WeaponParts.DEFAULT);
    }

    public static ItemStack make(WeaponParts parts) {
        ItemStack stack = new ItemStack(WeaponRegistry.WEAPON.get());
        stack.set(WeaponRegistry.PARTS.get(), parts);
        stack.set(DataComponents.MAX_DAMAGE, parts.uses());
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        WeaponParts p = parts(stack);
        return Component.translatable(p.nameKey(), Component.translatable(p.head().key()));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        WeaponParts p = parts(stack);
        var made = Component.translatable(p.handle().key()).append(" + ").append(Component.translatable(p.head().key())).append(" + ").append(Component.translatable(p.binding().key()));
        if (p.extra() != Extra.NONE) made.append(" + ").append(Component.translatable(p.extra().key()));
        lines.add(made.withStyle(ChatFormatting.GRAY));
        stats(p, lines);
    }

    public static Component skill(Head head) {
        return Component.translatable("weapon.nuclearsq.skill", Component.translatable(head.key() + ".skill"), WeaponSkills.cooldown(head) / 20).withStyle(ChatFormatting.GOLD);
    }

    public static void stats(WeaponParts p, List<Component> lines) {
        lines.add(Component.translatable("weapon.nuclearsq.stats", p.damage(), p.speed(), p.reach(), p.durability()).withStyle(ChatFormatting.DARK_GREEN));
        lines.add(Component.translatable("weapon.nuclearsq.pause", String.format(java.util.Locale.ROOT, "%.2f", p.pause() / 20f)).withStyle(ChatFormatting.DARK_GREEN));
        lines.add(Component.translatable(p.head().key() + ".effect").withStyle(ChatFormatting.BLUE));
        lines.add(skill(p.head()));
        if (p.extra() != Extra.NONE) lines.add(Component.translatable(p.extra().key() + ".effect").withStyle(ChatFormatting.BLUE));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack stack = p.getItemInHand(hand);
        boolean shield = p.getOffhandItem().getUseAnimation() == UseAnim.BLOCK && !p.isShiftKeyDown();
        if (hand != InteractionHand.MAIN_HAND || shield || !level.isClientSide || !com.sqc.nuclearsq.weapon.client.WeaponClient.skill(p)) return InteractionResultHolder.pass(stack);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity entity) {
        return true;
    }

    @Override
    public boolean canDisableShield(ItemStack stack, ItemStack shield, LivingEntity entity, LivingEntity attacker) {
        Head head = parts(stack).head();
        return head == Head.SAW || head == Head.CONCRETE || head == Head.CHAIN;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isRepairable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return parts(stack).binding().costs()[0].matches(repair);
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack before, ItemStack after, boolean slotChanged) {
        return slotChanged || !parts(before).equals(parts(after));
    }
}
