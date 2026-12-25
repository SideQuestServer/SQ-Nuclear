package com.sqc.nuclearsq.machine.shapes;

public final class ComposterShapes {
    private ComposterShapes() {}

    public static final int COUNT = 2;

    public static final double[][][] BOXES = {
            {{0, 0, 0, 16, 16, 16}},
            {{0, 0, 0, 16, 8, 16}},
    };

    public static final boolean[] LADDER = {false, false};

    public static final int[][] CELLS = {
            {0, 0, 0, 0}, {0, 0, 1, 0}, {0, 0, 2, 0}, {1, 0, 0, 0}, {1, 0, 1, 0}, {1, 0, 2, 0}, {1, 1, 1, 1}, {2, 0, 0, 0},
            {2, 0, 1, 0}, {2, 0, 2, 0},
    };

    public static final double[] MONITOR = {1.4688, 0.75, 0.0312, 1.8438, 1.0625, 0.0625};
}
