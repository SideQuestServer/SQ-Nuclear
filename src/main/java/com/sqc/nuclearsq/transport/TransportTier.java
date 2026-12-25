package com.sqc.nuclearsq.transport;

public enum TransportTier {
    BASIC("basic", 1000, 4096, 4),
    REINFORCED("reinforced", 4000, 32768, 16),
    HARDENED("hardened", 16000, 524288, 64),
    SUPERCONDUCTOR("superconductor", 0, 33554432, 0),
    HEAVY("heavy", 0, 134217728, 0, 4, 9, 5),
    BUSBAR("busbar", 0, 536870912, 0, 7, 15, 0);

    public final String name;
    public final int pipeRate, cableRate, itemRate;
    public final int cableHalf, cableTop, raise;

    TransportTier(String name, int pipeRate, int cableRate, int itemRate) {
        this(name, pipeRate, cableRate, itemRate, 2, 5, 5);
    }

    TransportTier(String name, int pipeRate, int cableRate, int itemRate, int cableHalf, int cableTop, int raise) {
        this.name = name;
        this.pipeRate = pipeRate;
        this.cableRate = cableRate;
        this.itemRate = itemRate;
        this.cableHalf = cableHalf;
        this.cableTop = cableTop;
        this.raise = raise;
    }
}
