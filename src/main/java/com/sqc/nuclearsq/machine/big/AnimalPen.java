package com.sqc.nuclearsq.machine.big;

import com.sqc.nuclearsq.machine.shapes.AnimalPenShapes;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class AnimalPen {
    private AnimalPen() {}

    public enum Kind {
        COW(EntityType.COW, ItemTags.COW_FOOD), SHEEP(EntityType.SHEEP, ItemTags.SHEEP_FOOD),
        PIG(EntityType.PIG, ItemTags.PIG_FOOD), CHICKEN(EntityType.CHICKEN, ItemTags.CHICKEN_FOOD);

        public final EntityType<? extends Animal> type;
        public final TagKey<Item> feed;

        Kind(EntityType<? extends Animal> type, TagKey<Item> feed) {
            this.type = type;
            this.feed = feed;
        }

        @Nullable
        public static Kind of(EntityType<?> type) {
            for (Kind k : values()) if (k.type == type) return k;
            return null;
        }

        @Nullable
        public static Kind at(int i) {
            return i < 0 || i >= values().length ? null : values()[i];
        }
    }

    public static final int GATE_X = 5, TROUGH_X = 1, FEEDER_X = 2, FEEDER_Z = 6, EAT_TICKS = 40;
    private static final int W = 10, H = 3, D = 9;
    private static final double TROUGH_TOP = 8.5;
    private static final int[] ALT = new int[W * H * D];

    public static final double[][][] BOXES = withVariants();

    public static boolean isFeed(@Nullable Kind kind, ItemStack stack) {
        if (kind != null) return stack.is(kind.feed);
        for (Kind k : Kind.values()) if (stack.is(k.feed)) return true;
        return false;
    }

    public static boolean isGate(int x, int y, int z) {
        return z == 0 && y < 2 && Math.abs(x - GATE_X) <= 1;
    }

    private static boolean isTrough(int x, int y, int z) {
        return x == TROUGH_X && y == 0 && z >= 4 && z <= 7;
    }

    private static boolean isFeeder(int x, int y, int z) {
        return x == FEEDER_X && z == FEEDER_Z && y < 2;
    }

    public static boolean isCabinet(int x) {
        return x == 0;
    }

    public static boolean changes(int[] cell) {
        return isGate(cell[0], cell[1], cell[2]) || isTrough(cell[0], cell[1], cell[2]) || isFeeder(cell[0], cell[1], cell[2]);
    }

    public static int shape(int[] cell, boolean open, @Nullable Kind kind) {
        int x = cell[0], y = cell[1], z = cell[2];
        boolean other = isGate(x, y, z) && open || isTrough(x, y, z) && kind == Kind.CHICKEN || isFeeder(x, y, z) && kind != Kind.CHICKEN;
        return other ? ALT[index(x, y, z)] : cell[3];
    }

    private static int index(int x, int y, int z) {
        return (y * D + z) * W + x;
    }

    private static double[][][] withVariants() {
        List<double[][]> all = new ArrayList<>(Arrays.asList(AnimalPenShapes.BOXES));
        for (int[] c : AnimalPenShapes.CELLS) {
            if (!changes(c)) continue;
            List<double[]> left = new ArrayList<>();
            for (double[] b : AnimalPenShapes.BOXES[c[3]]) {
                boolean gone = isFeeder(c[0], c[1], c[2]) || isTrough(c[0], c[1], c[2]) && b[4] == TROUGH_TOP
                        || isGate(c[0], c[1], c[2]) && (c[0] == GATE_X || (c[0] < GATE_X ? b[0] >= 9 : b[3] <= 7));
                if (!gone) left.add(b);
            }
            ALT[index(c[0], c[1], c[2])] = all.size();
            all.add(left.toArray(new double[0][]));
        }
        return all.toArray(new double[0][][]);
    }

    public static Vec3 point(BigMachineBlockEntity be, double px, double py, double pz) {
        BlockPos o = be.machine().structure.world(be.getBlockPos(), be.formedRot(), GATE_X, 0, 4);
        double x = px / 16, z = pz / 16;
        for (int i = 0; i < be.formedRot(); i++) {
            double nx = -z;
            z = x;
            x = nx;
        }
        return new Vec3(o.getX() + 0.5 + x, o.getY() + py / 16, o.getZ() + 0.5 + z);
    }

    public static Vec3 spot(Kind kind, int guest) {
        if (kind == Kind.CHICKEN) return guest == 0 ? new Vec3(-48, 0, 20.5) : new Vec3(-36.5, 0, 32);
        return new Vec3(kind == Kind.PIG ? -47 : -48, 0, guest == 0 ? 32 : 6);
    }

    public static Vec3 food(Kind kind, int guest) {
        return kind == Kind.CHICKEN ? new Vec3(-48, 3, 32) : new Vec3(-62, 4, guest == 0 ? 32 : 6);
    }

    @Nullable
    public static BigMachineBlockEntity controllerOf(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-W, -H, -W), pos.offset(W, 0, W))) {
            if (level.getBlockState(p).getBlock() instanceof BigMachineControllerBlock c && c.machine() == BigMachine.ANIMAL_PEN
                    && level.getBlockEntity(p) instanceof BigMachineBlockEntity be && be.cellAt(pos) != null) return be;
        }
        return null;
    }

    private static final Map<Integer, Long> EATING = new ConcurrentHashMap<>();

    static void eating(Level level, int[] ids) {
        long now = level.getGameTime();
        EATING.values().removeIf(t -> t < now || t > now + 2L * EAT_TICKS);
        for (int id : ids) EATING.put(id, now + EAT_TICKS);
    }

    public static boolean eats(Animal animal) {
        Long until = EATING.get(animal.getId());
        return until != null && until > animal.level().getGameTime();
    }
}
