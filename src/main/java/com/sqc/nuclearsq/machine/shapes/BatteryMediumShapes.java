package com.sqc.nuclearsq.machine.shapes;

public final class BatteryMediumShapes {
    private BatteryMediumShapes() {}

    public static final int COUNT = 13;

    public static final double[][][] BOXES = {
            {{1, 0, 1, 16, 2, 16}, {2, 6, 4, 16, 16, 16}},
            {{1, 0, 0, 16, 2, 15}, {2, 6, 0, 16, 16, 14}},
            {{2, 0, 4, 16, 16, 16}},
            {{2, 0, 0, 16, 16, 14}},
            {{2, 0, 4, 16, 8, 16}},
            {{2, 0, 0, 16, 8, 14}, {5, 9, 2, 16, 12, 12}},
            {{0, 0, 1, 15, 2, 16}, {0, 6, 4, 14, 16, 16}},
            {{0, 0, 0, 15, 2, 15}, {0, 6, 0, 14, 16, 14}},
            {{0, 0, 4, 14, 16, 16}, {2, 5, 3, 10, 12, 3.5}},
            {{0, 0, 0, 14, 16, 14}},
            {{0, 0, 4, 14, 16, 16}},
            {{0, 0, 4, 14, 8, 16}},
            {{0, 0, 0, 14, 8, 14}, {0, 9, 2, 11, 12, 12}},
    };

    public static final boolean[] LADDER = {false, false, false, false, false, false, false, false, false, false, false, false, false};

    public static final int[][] CELLS = {
            {0, 0, 0, 0}, {0, 0, 1, 1}, {0, 1, 0, 2}, {0, 1, 1, 3}, {0, 2, 0, 2}, {0, 2, 1, 3}, {0, 3, 0, 4}, {0, 3, 1, 5},
            {1, 0, 0, 6}, {1, 0, 1, 7}, {1, 1, 0, 8}, {1, 1, 1, 9}, {1, 2, 0, 10}, {1, 2, 1, 9}, {1, 3, 0, 11}, {1, 3, 1, 12},
    };

    public static final double[] MONITOR = {0.1875, 0.6875, 0.2031, 1.625, 3.25, 0.25};
}
