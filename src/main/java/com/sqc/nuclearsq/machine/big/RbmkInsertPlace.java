package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = NuclearSQ.MODID)
public final class RbmkInsertPlace {
    private RbmkInsertPlace() {}

    @SubscribeEvent
    public static void onUse(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getEntity().getAbilities().instabuild || e.getEntity().isSecondaryUseActive()) return;
        RbmkInsert ins = RbmkInsert.of(e.getItemStack());
        if (ins == null) return;
        Direction face = e.getFace() == null ? Direction.UP : e.getFace();
        BlockPos bottom = face == Direction.DOWN ? e.getPos().below(RbmkInsert.CELLS) : e.getPos().relative(face);
        if (!RbmkInsertBlock.free(e.getLevel(), bottom)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (e.getLevel().isClientSide) return;
        RbmkInsertBlock.place(e.getLevel(), bottom, ins);
        e.getLevel().playSound(null, bottom, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
    }
}
