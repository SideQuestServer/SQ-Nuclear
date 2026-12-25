package com.sqc.nuclearsq.machine.shapes;

public final class RbmkAlarmPanelShapes {
    private RbmkAlarmPanelShapes() {}

    public static final int COUNT = 1;

    public static final double[][][] BOXES = {
            {{0, 0, 4, 16, 16, 16}},
    };

    public static final boolean[] LADDER = {false};

    public static final int[][] CELLS = {
            {0, 0, 0, 0}, {0, 1, 0, 0}, {0, 2, 0, 0}, {1, 0, 0, 0}, {1, 1, 0, 0}, {1, 2, 0, 0}, {2, 0, 0, 0}, {2, 1, 0, 0},
            {2, 2, 0, 0}, {3, 0, 0, 0}, {3, 1, 0, 0}, {3, 2, 0, 0},
    };

    public static final double[] MONITOR = {-1.9937, 0.0031, 0.1719, 1.9937, 2.9969, 0.995};
}
