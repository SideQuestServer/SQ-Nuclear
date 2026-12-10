package com.sqc.nuclearsq.camera;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class CameraConfig {
    private CameraConfig() {}

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue ENABLED = BUILDER
            .comment("Show live camera pictures on camera monitors. Off = monitors only show the camera name.")
            .define("enabled", true);

    public static final ModConfigSpec.IntValue FPS = BUILDER
            .comment("Pictures per second of every camera feed.")
            .defineInRange("fps", 25, 1, 25);

    public static final ModConfigSpec.IntValue HEIGHT = BUILDER
            .comment("Height of a camera picture in pixels (width is 16:9). 480 = 854x480.")
            .defineInRange("height", 480, 72, 720);

    public static final ModConfigSpec.IntValue MAX_FEEDS = BUILDER
            .comment("At most this many cameras are drawn at the same time (nearest monitors first).")
            .defineInRange("maxFeeds", 4, 1, 8);

    public static final ModConfigSpec.IntValue VIEW_DISTANCE = BUILDER
            .comment("A monitor shows a live picture only if you are at most this many blocks away and can see it. Further away it stays black.")
            .defineInRange("liveDistance", 128, 8, 128);

    public static final ModConfigSpec.IntValue RANGE = BUILDER
            .comment("How many blocks far a camera can see (64 to 128). Higher needs about 4 times the graphics memory at 128 and the picture takes longer to load. Applies after a restart.")
            .defineInRange("pictureRange", 128, 64, 128);

    public static final ModConfigSpec.IntValue BUDGET_MICROS = BUILDER
            .comment("Time per frame (microseconds) for reading blocks around the cameras. Lower = smoother, pictures build up slower.")
            .defineInRange("budgetMicros", 1500, 250, 10000);

    public static final ModConfigSpec.IntValue SLOW_GPU_MICROS = BUILDER
            .comment("If one camera picture takes longer than this on the graphics card, the camera switches to 128x72.")
            .defineInRange("slowGpuMicros", 4000, 500, 50000);

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static boolean enabled() {
        return !SPEC.isLoaded() || ENABLED.get();
    }

    public static int fps() {
        return SPEC.isLoaded() ? FPS.get() : FPS.getDefault();
    }

    public static int height() {
        return SPEC.isLoaded() ? HEIGHT.get() : HEIGHT.getDefault();
    }

    public static int maxFeeds() {
        return SPEC.isLoaded() ? MAX_FEEDS.get() : MAX_FEEDS.getDefault();
    }

    public static int viewDistance() {
        return SPEC.isLoaded() ? VIEW_DISTANCE.get() : VIEW_DISTANCE.getDefault();
    }

    public static int range() {
        return SPEC.isLoaded() ? RANGE.get() : RANGE.getDefault();
    }

    public static int budgetMicros() {
        return SPEC.isLoaded() ? BUDGET_MICROS.get() : BUDGET_MICROS.getDefault();
    }

    public static int slowGpuMicros() {
        return SPEC.isLoaded() ? SLOW_GPU_MICROS.get() : SLOW_GPU_MICROS.getDefault();
    }
}
