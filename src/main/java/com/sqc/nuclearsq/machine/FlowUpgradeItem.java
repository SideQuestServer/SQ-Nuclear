package com.sqc.nuclearsq.machine;

import com.sqc.nuclearsq.kit.MachineKits;
import com.sqc.nuclearsq.registry.PowerRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class FlowUpgradeItem extends Item {
    public static final int MAX = 4;

    public interface Target {
        int flow();

        void setFlow(int n);

        default boolean takesFlow() { return true; }

        default boolean mayUpgrade(ServerPlayer player) { return true; }
    }

    public FlowUpgradeItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext ctx) {
        Level level = ctx.getLevel();
        BlockPos pos = ctx.getClickedPos();
        if (ctx.getPlayer() == null || !MachineKits.isPart(level.getBlockState(pos))) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        MachineKits.Placement owner = MachineKits.owner(level, pos);
        if (!(level.getBlockEntity(owner == null ? pos : owner.anchor()) instanceof Target t) || !t.takesFlow()) {
            ctx.getPlayer().displayClientMessage(Component.translatable("message.nuclearsq.flow_upgrade.none"), true);
        } else if (ctx.getPlayer().isShiftKeyDown()) {
            remove(ctx.getPlayer(), t);
        } else {
            install(ctx.getPlayer(), stack, t);
        }
        return InteractionResult.CONSUME;
    }

    public static boolean install(Player player, ItemStack stack, Target t) {
        if (!allowed(player, t)) return false;
        if (t.flow() >= MAX) {
            player.displayClientMessage(Component.translatable("message.nuclearsq.flow_upgrade.full", MAX), true);
            return false;
        }
        t.setFlow(t.flow() + 1);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        return tell(player, t);
    }

    public static boolean remove(Player player, Target t) {
        if (t.flow() == 0 || !allowed(player, t)) return false;
        t.setFlow(t.flow() - 1);
        player.getInventory().placeItemBackInInventory(new ItemStack(PowerRegistry.FLOW_UPGRADE.get()));
        return tell(player, t);
    }

    private static boolean allowed(Player player, Target t) {
        if (!(player instanceof ServerPlayer sp) || t.mayUpgrade(sp)) return true;
        player.displayClientMessage(Component.translatable("message.nuclearsq.access.denied"), true);
        return false;
    }

    private static boolean tell(Player player, Target t) {
        player.displayClientMessage(Component.translatable("message.nuclearsq.flow_upgrade.set", t.flow(), MAX, 1 << t.flow()), true);
        return true;
    }

    public static void drop(Level level, BlockPos pos, Target t) {
        if (t.flow() > 0) net.minecraft.world.Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(PowerRegistry.FLOW_UPGRADE.get(), t.flow()));
        t.setFlow(0);
    }
}
