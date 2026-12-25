package com.sqc.nuclearsq.compat.ftbchunks;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.UUID;

import com.sqc.nuclearsq.NuclearSQ;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

public final class FtbChunksCompat {
    private FtbChunksCompat() {}

    private static Method api, loaded, manager, chunk, team, member;
    private static Constructor<?> at;
    private static boolean failed;

    public static boolean ownClaim(UUID player, Level level, BlockPos pos) {
        if (failed || !ModList.get().isLoaded("ftbchunks")) return true;
        try {
            if (at == null) {
                Class<?> a = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI$API");
                Class<?> p = Class.forName("dev.ftb.mods.ftblibrary.math.ChunkDimPos");
                api = Class.forName("dev.ftb.mods.ftbchunks.api.FTBChunksAPI").getMethod("api");
                loaded = a.getMethod("isManagerLoaded");
                manager = a.getMethod("getManager");
                chunk = Class.forName("dev.ftb.mods.ftbchunks.api.ClaimedChunkManager").getMethod("getChunk", p);
                team = Class.forName("dev.ftb.mods.ftbchunks.api.ClaimedChunk").getMethod("getTeamData");
                member = Class.forName("dev.ftb.mods.ftbchunks.api.ChunkTeamData").getMethod("isTeamMember", UUID.class);
                at = p.getConstructor(Level.class, BlockPos.class);
            }
            Object o = api.invoke(null);
            if (!(boolean) loaded.invoke(o)) return true;
            Object c = chunk.invoke(manager.invoke(o), at.newInstance(level, pos));
            return c != null && (boolean) member.invoke(team.invoke(c), player);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            failed = true;
            NuclearSQ.LOGGER.warn("FTB Chunks claims could not be read, the Building Tool works without the own claim rule", e);
            return true;
        }
    }
}
