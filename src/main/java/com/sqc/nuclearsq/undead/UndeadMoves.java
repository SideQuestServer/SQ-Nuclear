package com.sqc.nuclearsq.undead;

import java.util.stream.IntStream;

import net.minecraft.util.RandomSource;

public final class UndeadMoves {
    private UndeadMoves() {}

    public static final int BASIC = 9, STUMP = 10, NONE = 15, MIRROR = 16, PUSH = 6;
    static final int[] TICKS = {70, 43, 36, 42, 48, 38, 34, 42, 39};
    static final int[][] HITS = {{9, 23, 42, 50}, {9, 23}, {11}, {16}, {7, 11, 16, 21, 25, 30}, {7, 17}, {10}, {9, 20}, {9, 17}};
    private static final int[] ALL = {0, 1, 2, 3, 4, 5, 6, 7, 8}, HEADLESS = {1, 2, 3, 4, 6, 7}, ARMLESS = {0, 5, 8}, TWIN = {0, 1, 2, 3, 4, 7}, ONE = {1, 3, 4, 5, 7}, BITE = {5};

    static int pick(UndeadType kind, int variant, boolean left, boolean right, int last, RandomSource random) {
        int[] can = kind == UndeadType.HEADLESS ? HEADLESS : kind == UndeadType.TWIN ? TWIN : kind == UndeadType.MUTILATED && variant == 1 ? ARMLESS : ALL;
        int[] want = left && right ? ALL : left || right ? ONE : BITE;
        int[] both = IntStream.of(can).filter(a -> IntStream.of(want).anyMatch(b -> a == b)).toArray();
        if (both.length == 0) return NONE;
        int k = random.nextInt(both.length);
        return both[both[k] == last ? (k + 1) % both.length : k];
    }
}
