package com.sqc.nuclearsq.quarry;

import com.sqc.nuclearsq.NuclearSQ;
import com.sqc.nuclearsq.machine.big.BigMachine;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;

public final class QuarryChunks {
    private QuarryChunks() {}

    public static final TicketController TICKETS = new TicketController(ResourceLocation.fromNamespaceAndPath(NuclearSQ.MODID, "quarry"),
            (level, helper) -> new java.util.ArrayList<>(helper.getBlockTickets().keySet()).forEach(owner -> {
                if (!level.getBlockState(owner).is(com.sqc.nuclearsq.registry.BigMachineRegistry.CONTROLLERS.get(BigMachine.QUARRY).get())) helper.removeAllTickets(owner);
            }));

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterTicketControllersEvent e) -> e.register(TICKETS));
    }

    public static long force(ServerLevel level, BlockPos owner, BlockPos at, long old, long keep) {
        long now = ChunkPos.asLong(at.getX() >> 4, at.getZ() >> 4);
        if (now == old) return old;
        if (old != Long.MIN_VALUE && old != keep) release(level, owner, old);
        TICKETS.forceChunk(level, owner, ChunkPos.getX(now), ChunkPos.getZ(now), true, true);
        return now;
    }

    public static void release(ServerLevel level, BlockPos owner, long chunk) {
        if (chunk != Long.MIN_VALUE) TICKETS.forceChunk(level, owner, ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false, true);
    }
}
