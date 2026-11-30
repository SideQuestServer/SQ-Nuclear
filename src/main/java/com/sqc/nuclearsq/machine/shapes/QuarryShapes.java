package com.sqc.nuclearsq.machine.shapes;

public final class QuarryShapes {
    private QuarryShapes() {}

    public static final int COUNT = 2;

    public static final double[][][] BOXES = {
            {{0, 0, 0, 16, 16, 16}},
            {{0, 0, 0, 16, 5, 16}},
    };

    public static final boolean[] LADDER = {false, false};

    public static final int[][] CELLS = {
            {0, 0, 0, 0}, {1, 0, 0, 0}, {2, 0, 0, 0}, {0, 0, 1, 0}, {1, 0, 1, 0}, {2, 0, 1, 0}, {0, 0, 2, 0}, {1, 0, 2, 0}, {2, 0, 2, 0},
            {0, 1, 0, 0}, {1, 1, 0, 0}, {2, 1, 0, 0}, {0, 1, 1, 0}, {1, 1, 1, 0}, {2, 1, 1, 0}, {0, 1, 2, 0}, {1, 1, 2, 0}, {2, 1, 2, 0},
            {0, 2, 0, 1}, {1, 2, 0, 0}, {2, 2, 0, 1}, {0, 2, 1, 0}, {1, 2, 1, 0}, {2, 2, 1, 0}, {0, 2, 2, 1}, {1, 2, 2, 0}, {2, 2, 2, 1},
    };

    public static final double[] MONITOR = {0.0, 1.0625, -0.0625, 1.0, 1.8125, -0.03125};
}
