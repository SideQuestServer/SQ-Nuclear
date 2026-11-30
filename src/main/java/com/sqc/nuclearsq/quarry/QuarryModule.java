package com.sqc.nuclearsq.quarry;

public enum QuarryModule {
    SPEED("speed"), ENERGY("energy"), FORTUNE("fortune"), OUTPUT("output");

    public final String key;

    QuarryModule(String key) {
        this.key = key;
    }

    public String itemId() {
        return "quarry_module_" + key + "_sqc";
    }
}
