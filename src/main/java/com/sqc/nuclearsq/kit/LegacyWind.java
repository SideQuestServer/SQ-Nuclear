package com.sqc.nuclearsq.kit;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;
import com.sqc.nuclearsq.registry.ModDataComponents;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

public final class LegacyWind {
    private LegacyWind() {}

    private record Job(ServerLevel level, BlockPos pos) {}

    private static final int EVERY = 20;
    private static final ArrayDeque<Job> JOBS = new ArrayDeque<>();
    private static int ticks;

    public static void add(ServerLevel level, BlockPos pos) {
        JOBS.add(new Job(level, pos.immutable()));
    }

    static void tick() {
        if (JOBS.isEmpty() || ++ticks % EVERY != 0) return;
        int n = JOBS.size();
        while (n-- > 0) {
            Job j = JOBS.poll();
            if (j.level().isLoaded(j.pos()) && !convert(j.level(), j.pos())) JOBS.add(j);
        }
    }

    static void clear() {
        JOBS.clear();
    }

    public static boolean convert(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BigMachineBlockEntity be) || !be.legacyWind()) return true;
        int rot = MachineKits.windRot(level, be);
        if (rot < 0) return true;
        List<BigMachineBlockEntity> near = MachineKits.windNear(level, be.machine(), pos, rot, true);
        if (near == null) return false;
        boolean wait = false;
        for (BigMachineBlockEntity o : near) {
            if (!first(o, be)) continue;
            if (!o.legacyWind()) {
                toChest(level, pos, be, rot);
                return true;
            }
            wait = true;
        }
        if (wait) return false;
        be.keepWind();
        return true;
    }

    private static boolean first(BigMachineBlockEntity a, BigMachineBlockEntity b) {
        return a.machine().w != b.machine().w ? a.machine().w > b.machine().w : a.getBlockPos().compareTo(b.getBlockPos()) < 0;
    }

    private static void toChest(ServerLevel level, BlockPos pos, BigMachineBlockEntity be, int rot) {
        String id = be.machine().id;
        ItemStack kit = new ItemStack(KitRegistry.KITS.get(id).get());
        int fe = MachineKits.storedEnergy(level, pos);
        if (fe > 0) kit.set(ModDataComponents.STORED_ENERGY.get(), fe);
        List<ItemStack> all = new ArrayList<>(List.of(kit));
        all.addAll(KitRefund.keep(() -> MachineKits.dismantle(level, new MachineKits.Placement(MachineKits.def(id), pos, rot), false)));
        KitRefund.crate(level, pos, pos, all);
    }
}
