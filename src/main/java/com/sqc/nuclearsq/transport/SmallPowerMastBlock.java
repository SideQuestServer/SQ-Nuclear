package com.sqc.nuclearsq.transport;

import net.minecraft.world.level.block.state.properties.IntegerProperty;

public class SmallPowerMastBlock extends PowerMastBlock {
    public static final int HEIGHT = 10, SPAN = GridNode.MAX_SPAN / 2;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, HEIGHT - 1);

    public SmallPowerMastBlock(Properties props) {
        super(props);
    }

    @Override public IntegerProperty part() { return PART; }
    @Override public int height() { return HEIGHT; }
    @Override public int span() { return SPAN; }
}
