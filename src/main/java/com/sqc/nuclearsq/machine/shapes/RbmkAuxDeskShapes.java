package com.sqc.nuclearsq.machine.shapes;

public final class RbmkAuxDeskShapes {
    private RbmkAuxDeskShapes() {}

    public static final int COUNT = 4;

    public static final double[][][] BOXES = {
            {{0, 0, 0, 16, 8, 16}, {0, 8, 0, 16, 16, 16}},
            {{0, 0, 0, 16, 8, 8}, {0, 0, 8, 16, 16, 16}},
            {{0, 0, 0, 16, 4, 16}, {0, 0, 12, 16, 12, 16}},
            {{0, 0, 0, 16, 12, 8}, {0, 0, 8, 16, 12, 16}},
    };

    public static final boolean[] LADDER = {false, false, false, false};

    public static final int[][] CELLS = {
            {0, 0, 0, 0}, {0, 0, 1, 1}, {0, 1, 0, 2}, {0, 1, 1, 3}, {1, 0, 0, 0}, {1, 0, 1, 1}, {1, 1, 0, 2}, {1, 1, 1, 3},
            {2, 0, 0, 0}, {2, 0, 1, 1}, {2, 1, 0, 2}, {2, 1, 1, 3}, {3, 0, 0, 0}, {3, 0, 1, 1}, {3, 1, 0, 2}, {3, 1, 1, 3},
    };

    public static final double[] MONITOR = {-1.9937, 0.005, 0.005, 1.9938, 1.9086, 1.995};
}
