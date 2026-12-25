package com.sqc.nuclearsq.machine.big.client;

import com.sqc.nuclearsq.machine.big.BigMachineBlockEntity;

import net.minecraft.client.Minecraft;
import software.bernie.geckolib.animation.AnimationController;

public class SolderController extends AnimationController<BigMachineBlockEntity> {
    private final BigMachineBlockEntity be;

    public SolderController(BigMachineBlockEntity be, AnimationStateHandler<BigMachineBlockEntity> handler) {
        super(be, "main", 0, handler);
        this.be = be;
    }

    @Override
    protected double adjustTick(double tick) {
        double t = super.adjustTick(tick);
        if (getAnimationState() != State.RUNNING || !be.isRunning() || be.getLevel() == null || !be.solder().synced()) return t;
        return be.solder().tick(be.getLevel().getGameTime(), Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }
}
