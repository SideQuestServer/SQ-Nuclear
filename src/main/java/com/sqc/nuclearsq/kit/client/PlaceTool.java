package com.sqc.nuclearsq.kit.client;

import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

interface PlaceTool {
    boolean ready();

    boolean anchored();

    boolean free();

    Component name();

    void anchor(boolean on);

    void rotate(int steps);

    void move(Direction dir);

    void place();
}
