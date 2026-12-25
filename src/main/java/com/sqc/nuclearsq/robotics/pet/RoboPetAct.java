package com.sqc.nuclearsq.robotics.pet;

import net.minecraft.util.RandomSource;

public enum RoboPetAct {
    STAND(0), SIT(0), LIE(0), SLEEP(0), OFF(0),
    LOOK(90, 4, 3, 3, 4, 3, 2),
    YAWN(46, 1, 2, 2, 1, 2, 2),
    PANT(110, 2, 3, 2, 0, 0, 0),
    TILT(64, 2, 3, 1, 0, 0, 0),
    WAG(70, 3, 2, 1, 0, 0, 0),
    SHAKE(36, 1, 0, 0, 1, 1, 0),
    SNIFF(96, 4, 0, 0, 1, 0, 0),
    BOW(66, 1, 0, 0, 1, 0, 0),
    REACH(76),
    CIRCLE(80),
    SCRATCH(76, 0, 2, 0, 0, 1, 0),
    PAWS(120, 0, 0, 3, 0, 0, 0),
    FACE(172, 0, 0, 0, 0, 6, 0),
    SIDE(130, 0, 0, 0, 0, 2, 0),
    LEG(150, 0, 0, 0, 0, 1, 0),
    KNEAD(112),
    BLINK(76, 0, 0, 0, 1, 3, 3),
    TAIL(90, 0, 0, 0, 2, 3, 2),
    ROLL(130, 0, 0, 0, 0, 0, 2);

    public static final RoboPetAct[] ALL = values();
    public final int ticks;
    private final int[] weight;

    RoboPetAct(int ticks, int... weight) {
        this.ticks = ticks;
        this.weight = weight;
    }

    public boolean posture() {
        return ticks == 0;
    }

    public boolean fits(boolean cat, RoboPetAct posture) {
        return weight(cat, posture) > 0;
    }

    private int weight(boolean cat, RoboPetAct posture) {
        return weight.length == 0 || posture.ordinal() > 2 ? 0 : weight[posture.ordinal() + (cat ? 3 : 0)];
    }

    public static RoboPetAct pick(RandomSource random, boolean cat, RoboPetAct posture, RoboPetAct last) {
        int sum = 0;
        for (RoboPetAct a : ALL) if (a != last) sum += a.weight(cat, posture);
        int r = random.nextInt(sum);
        for (RoboPetAct a : ALL) if (a != last && (r -= a.weight(cat, posture)) < 0) return a;
        return posture;
    }
}
