package com.sqc.nuclearsq.undead;

import java.util.Locale;

import net.minecraft.world.entity.EntityType;

public enum UndeadType {
    CRAWLER(16, 3, 1.6, 0.6, 0.8f, 0.8f, 0.5f, 12, 24, 12, 0x6E7355, 0x5A1414),
    CLICKER(24, 6, 5.6, 0.3, 0.6f, 1.9f, 1.7f, 7, 12, 10, 0xC9BDB0, 0x7A1A1A),
    BACKCRAWLER(16, 4, 4.7, 1.5, 1.2f, 0.95f, 0.6f, 5, 10, 8, 0x8C7F6B, 0xB03A3A),
    THROWER(20, 3, 2.28, 0.8, 0.6f, 1.9f, 1.7f, 7, 12, 8, 0x74806A, 0x8E1E1E),
    WHISTLER(30, 4, 2.28, 1.0, 0.6f, 1.95f, 1.75f, 6, 15, 3, 0x2E2A2A, 0xD8CFC0),
    HALVED(14, 3, 1.2, 0.7, 0.8f, 0.8f, 0.5f, 11, 22, 10, 0x7C8468, 0x6B1010),
    TREE_LURKER(20, 4, 2.28, 0.7, 0.6f, 1.9f, 1.7f, 11, 18, 6, 0x4E5B34, 0x6B4A2C),
    BURROWER(20, 3, 2.28, 0.7, 0.6f, 1.9f, 1.7f, 11, 18, 8, 0x6A5136, 0x9AA07A),
    HEADLESS(18, 4, 2.28, 0.6, 0.6f, 1.6f, 1.45f, 11, 18, 8, 0x5C6A70, 0xA01414),
    MUTILATED(16, 3, 2.28, 0.6, 0.6f, 1.9f, 1.7f, 11, 18, 12, 0x7B7A5C, 0x9A2A2A),
    BROKEN(16, 3, 2.28, 0.6, 0.6f, 1.9f, 1.7f, 11, 18, 12, 0x80806E, 0xE2DAC0),
    RADIANT(20, 3, 1.9, 0.6, 0.6f, 1.9f, 1.7f, 11, 18, 4, 0x4A5560, 0x2F9BFF),
    BLOATER(24, 8, 1.1, 0.5, 0.8f, 1.9f, 1.7f, 11, 18, 4, 0x8A8C5E, 0x5E6B2E),
    COLOSSUS(60, 9, 1.3, 0.6, 1.1f, 2.4f, 2.1f, 22, 52, 1, 0x6B5A50, 0x8E2A22),
    TWIN(28, 3, 1.6, 0.5, 0.8f, 1.9f, 1.7f, 11, 18, 3, 0x7A6E60, 0xA83A3A),
    LIQUIDATOR(26, 4, 1.7, 0.6, 0.6f, 1.9f, 1.7f, 11, 18, 2, 0xC9B23A, 0x3A3F38),
    RUNNER(12, 3, 5.9, 1.0, 0.6f, 1.9f, 1.7f, 11, 18, 2, 0x8F7A6A, 0xC23028),
    SPITTER(18, 2, 1.8, 0.6, 0.6f, 1.9f, 1.7f, 11, 18, 4, 0x74803E, 0xC8D25A),
    MUTANT(22, 4, 2.0, 0.6, 0.6f, 1.9f, 1.7f, 11, 18, 6, 0x9A6A62, 0x5C2430),
    LEADER(36, 5, 2.6, 0.8, 0.6f, 1.9f, 1.7f, 11, 18, 1, 0x3C4034, 0xB0282A),
    SLEEPER(20, 4, 2.28, 0.6, 0.6f, 1.9f, 1.7f, 11, 18, 5, 0x5E6A58, 0x3F6B35),
    LEAPER(14, 3, 2.5, 0.8, 0.6f, 1.7f, 1.5f, 11, 18, 5, 0x6E6258, 0xD6C9A8),
    GRABBER(28, 3, 1.9, 0.6, 0.6f, 1.9f, 1.7f, 11, 18, 3, 0x5A5C6A, 0x8C7A70);

    public static final double ZOMBIE = 2.28;
    public static final UndeadType[] ALL = values();

    public final String id = name().toLowerCase(Locale.ROOT);
    public final double health, damage, hunt, wander;
    public final float width, height, eye;
    public final int hit, swing, weight, color, spots;

    UndeadType(double health, double damage, double hunt, double wander, float width, float height, float eye, int hit, int swing, int weight, int color, int spots) {
        this.health = health;
        this.damage = damage;
        this.hunt = hunt;
        this.wander = wander;
        this.width = width;
        this.height = height;
        this.eye = eye;
        this.hit = hit;
        this.swing = swing;
        this.weight = weight;
        this.color = color;
        this.spots = spots;
    }

    public static double speed(double blocksPerSecond) {
        return 0.23 * Math.sqrt(blocksPerSecond / ZOMBIE);
    }

    public double huntSpeed(int variant) {
        if (this == MUTILATED && variant == 2) return 1.3;
        if (this == BROKEN && (variant == 0 || variant == 3)) return 1.1;
        return hunt;
    }

    public boolean low() {
        return this == CRAWLER || this == BACKCRAWLER || this == HALVED;
    }

    public boolean basic() {
        return low() || this == CLICKER || this == THROWER || this == COLOSSUS;
    }

    public boolean mirrored(int variant) {
        return !(this == TWIN || this == MUTILATED || this == BROKEN || this == HEADLESS && variant == 3 || this == MUTANT && variant > 0);
    }

    public boolean spareHead(int variant) {
        return this == TWIN || this == MUTANT && variant == 2;
    }

    public EntityType<UndeadEntity> entity() {
        return UndeadRegistry.TYPES.get(this).get();
    }
}
