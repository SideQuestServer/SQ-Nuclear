package com.sqc.nuclearsq.machine.big;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class RbmkShell {
    private RbmkShell() {}

    public record Hit(BigMachineBlockEntity hull, int index) {}

    @Nullable
    public static Hit find(Level level, BlockPos pos) {
        for (BigMachine m : new BigMachine[] {BigMachine.RBMK, BigMachine.RBMK_MEDIUM, BigMachine.RBMK_LARGE}) {
            RbmkCore.Layout L = RbmkCore.layout(m);
            for (int rot = 0; rot < 4; rot++) {
                for (int i = 0; i < L.N; i++) {
                    BlockPos off = m.structure.world(BlockPos.ZERO, rot, L.CENTER_X + L.DX[i], L.TOP_Y, L.CENTER_Z + L.DZ[i]);
                    BlockPos ctrl = pos.subtract(off);
                    if (level.getBlockEntity(ctrl) instanceof BigMachineBlockEntity be && be.machine() == m && be.rbmk() != null && be.formedRot() == rot) return new Hit(be, i);
                }
            }
        }
        return null;
    }

    public static ItemInteractionResult click(Level level, BlockPos pos, Player player, InteractionHand hand, ItemStack held) {
        if (hand != InteractionHand.MAIN_HAND) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        Hit hit = find(level, pos);
        if (hit == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        boolean sneak = player.isSecondaryUseActive();
        RbmkCore core = hit.hull().rbmk();
        if (RbmkCore.typeOf(held) == RbmkCore.EMPTY && !held.is(com.sqc.nuclearsq.registry.ReactorRegistry.FUEL_ROD.get()) && !(sneak && held.isEmpty())) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (player instanceof net.minecraft.server.level.ServerPlayer sp
                && !hit.hull().access().can(sp, hit.hull().owner(), com.sqc.nuclearsq.machine.MachineAccess.USE)) {
            sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.nuclearsq.access.denied"), true);
            return ItemInteractionResult.SUCCESS;
        }
        RbmkCore.InteractionReply r = core.use(hit.index(), held, sneak);
        if (!r.handled()) {
            if (core.type(hit.index()) != RbmkCore.EMPTY && RbmkCore.typeOf(held) != RbmkCore.EMPTY) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.nuclearsq.rbmk.occupied"), true);
                return ItemInteractionResult.SUCCESS;
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (r.consume() > 0 && !player.getAbilities().instabuild) held.shrink(r.consume());
        give(player, r.give());
        give(player, r.extra());
        if (r.message() != null) player.displayClientMessage(r.message(), true);
        level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8f, 0.7f);
        hit.hull().setChanged();
        return ItemInteractionResult.SUCCESS;
    }

    private static void give(Player player, ItemStack stack) {
        if (stack.isEmpty()) return;
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }
}
