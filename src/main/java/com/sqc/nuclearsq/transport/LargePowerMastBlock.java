package com.sqc.nuclearsq.transport;

import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class LargePowerMastBlock extends PowerMastBlock {
    public static final int HEIGHT = 100, SPAN = 4 * GridNode.MAX_SPAN;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, HEIGHT - 1);

    public LargePowerMastBlock(Properties props) {
        super(props);
    }

    @Override public IntegerProperty part() { return PART; }
    @Override public int height() { return HEIGHT; }
    @Override protected boolean lattice() { return true; }
    @Override public int anchorPart() { return (int) Math.round(9.5 * HEIGHT / 12.0); }
    @Override public int span() { return SPAN; }
}
