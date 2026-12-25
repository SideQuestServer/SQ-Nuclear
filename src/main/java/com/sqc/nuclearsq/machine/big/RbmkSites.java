package com.sqc.nuclearsq.machine.big;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public final class RbmkSites {
    private static final Set<BigMachineBlockEntity> SERVER = ConcurrentHashMap.newKeySet(), CLIENT = ConcurrentHashMap.newKeySet();

    private RbmkSites() {}

    public static boolean handles(BigMachine m) {
        return m.isRbmk() || RbmkPlant.handles(m);
    }

    public static void add(BigMachineBlockEntity be) {
        Level level = be.getLevel();
        if (level != null && handles(be.machine())) (level.isClientSide ? CLIENT : SERVER).add(be);
    }

    public static List<BigMachineBlockEntity> in(Level level, int x0, int z0, int x1, int z1) {
        Set<BigMachineBlockEntity> set = level.isClientSide ? CLIENT : SERVER;
        set.removeIf(b -> b.isRemoved() || level.isClientSide && b.getLevel() != level);
        List<BigMachineBlockEntity> out = new ArrayList<>();
        for (BigMachineBlockEntity b : set) {
            if (b.getLevel() != level || b.formedRot() < 0) continue;
            int[] f = b.footprint();
            if (f[2] >= x0 && f[0] <= x1 && f[3] >= z0 && f[1] <= z1) out.add(b);
        }
        return out;
    }

    public static int count(BigMachineBlockEntity be) {
        return be.machine().isRbmk() ? RbmkCore.layout(be.machine()).N : be.machine().isRbmkPool() ? RbmkPlant.slots(be.machine()) : 1;
    }

    public static BlockPos cell(BigMachineBlockEntity be, int i) {
        if (be.machine().isRbmk()) return be.rbmkCell(i);
        if (be.machine().isRbmkPool()) return RbmkPlant.slotCell(be, Math.max(be.formedRot(), 0), i);
        return RbmkPlant.spot(be);
    }

    public static boolean full(Level level, BigMachineBlockEntity be, int i) {
        if (be.machine().isRbmk()) {
            if (!level.isClientSide && be.rbmk() != null) return be.rbmk().type(i) != RbmkCore.EMPTY;
            byte[] v = be.rbmkView();
            return v.length > i * 3 && (v[i * 3] & 7) != 0;
        }
        if (be.machine().isRbmkPool()) {
            if (!level.isClientSide && be.rbmkPlant() != null) return be.rbmkPlant().slot(i) != null;
            byte[] v = be.poolView();
            return v.length > i && v[i] != 0;
        }
        return RbmkInsertBlock.column(level, RbmkPlant.spot(be).above(RbmkInsert.CELLS - 1));
    }

    @Nullable
    public static BigMachineBlockEntity stripAt(Level level, BlockPos spot) {
        for (BigMachineBlockEntity b : in(level, spot.getX(), spot.getZ(), spot.getX(), spot.getZ()))
            if (b.machine() == BigMachine.RBMK_DISASSEMBLY_PLANT && RbmkPlant.spot(b).equals(spot)) return b;
        return null;
    }
}
