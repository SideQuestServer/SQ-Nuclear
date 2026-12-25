package com.sqc.nuclearsq.robotics.pet;

import static com.sqc.nuclearsq.robotics.pet.RoboPetAct.*;

import java.util.ArrayDeque;

import net.minecraft.util.RandomSource;

public final class RoboPetIdle {
    private final ArrayDeque<RoboPetAct> queue = new ArrayDeque<>();
    private RoboPetAct posture = STAND, act = STAND, last = STAND;
    private int left = 60, base, move, up;
    private boolean stayed;

    public RoboPetAct act() {
        return act;
    }

    public RoboPetAct posture() {
        return posture;
    }

    public int key() {
        return act.ordinal() | posture.ordinal() << 5 | (base | move << 4) << 8;
    }

    public void wake() {
        up = 0;
    }

    public boolean strolls() {
        return act == STAND && up < 160;
    }

    public void tick(RandomSource r, boolean cat, int self, boolean empty, boolean stay, boolean calm, boolean front, boolean petted) {
        boolean freed = stayed && !stay;
        stayed = stay;
        up = posture != STAND ? 0 : queue.isEmpty() ? up + 1 : up;
        if (empty) settle(r, OFF);
        else if (stay && posture != SIT && posture != LIE && posture != SLEEP) settle(r, SIT);
        else if (posture == OFF || freed || !stay && !calm) {
            settle(r, STAND);
            left = 30 + r.nextInt(30);
        } else if (petted) {
            settle(r, posture == SLEEP ? LIE : posture);
            left = Math.max(left, 40);
        } else if (--left <= 0 && !(front && posture == STAND)) next(r, cat, self, stay);
    }

    private void settle(RandomSource r, RoboPetAct to) {
        queue.clear();
        if (to != posture || act != posture) rest(r, to);
    }

    private void rest(RandomSource r, RoboPetAct to) {
        if (to != posture) base = r.nextInt(16);
        posture = act = to;
        left = queue.isEmpty() ? switch (to) {
            case STAND -> 40 + r.nextInt(60);
            case SIT -> 50 + r.nextInt(80);
            case LIE -> 70 + r.nextInt(100);
            default -> 500 + r.nextInt(900);
        } : 23;
    }

    private void play(RandomSource r, int self, RoboPetAct to) {
        act = last = to;
        left = to.ticks;
        move = to == TILT ? self & 1 : r.nextInt(16);
    }

    private void next(RandomSource r, boolean cat, int self, boolean stay) {
        RoboPetAct to = queue.poll();
        if (to == null && act != posture) to = posture;
        else if (to == null && posture != SLEEP && (posture == STAND ? r.nextInt(200) >= up : r.nextInt(8) < 5)) {
            to = pick(r, cat, posture, last);
            if (to == FACE && r.nextInt(5) < 3) {
                queue.add(SIDE);
                if (r.nextInt(5) < 3) queue.add(LEG);
            }
        } else if (to == null) to = change(r, cat, stay);
        if (to.posture()) rest(r, to);
        else play(r, self, to);
    }

    private RoboPetAct change(RandomSource r, boolean cat, boolean stay) {
        int k = r.nextInt(10);
        switch (posture) {
            case STAND -> {
                if (k < 6) return SIT;
                queue.add(LIE);
                return k < 8 ? cat ? KNEAD : CIRCLE : queue.poll();
            }
            case SIT -> {
                return stay || k < 6 ? LIE : STAND;
            }
            case LIE -> {
                if (k < 5) return SLEEP;
                if (stay || k < 7) return SIT;
                queue.add(BOW);
                queue.add(REACH);
                if (!cat && r.nextInt(2) == 0) queue.add(SHAKE);
                return STAND;
            }
            default -> {
                queue.add(YAWN);
                return LIE;
            }
        }
    }
}
