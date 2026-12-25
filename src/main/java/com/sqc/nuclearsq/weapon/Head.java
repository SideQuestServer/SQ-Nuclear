package com.sqc.nuclearsq.weapon;

public enum Head implements WeaponPart {
    CLUB("keule", "club", 18, 1.1f, 1.2f, 6, 4, 1, 0, Cost.of(2, "#minecraft:logs", "minecraft:oak_log")),
    SAW("saege", "saw", 14, 1.2f, 1.25f, 7, 3, 1, 1, Cost.of(4, "nuclearsq:steel_sheet_sqc")),
    TIP("spitze", "tip", 14, 1.25f, 1.4f, 5, 6, 2, 0, Cost.of(2, "nuclearsq:steel_sheet_sqc")),
    GEAR("zahnrad", "gear", 14, 1.2f, 1.35f, 6, 4, 1, 2, Cost.of(8, "#c:plates/iron", "nuclearsq:iron_plate_sqc")),
    CONCRETE("brocken", "concrete", 14, 0.9f, 0.85f, 10, 2, 1, -1, Cost.of(4, "#c:concretes", "minecraft:light_gray_concrete")),
    BLADE("machete", "blade", 22, 1.4f, 1.55f, 5, 4, 3, 1, Cost.of(4, "nuclearsq:reactor_plate_sqc")),
    CHAIN("kette", "chain", 12, 0.95f, 0.9f, 9, 2, 3, 0, Cost.of(4, "minecraft:chain"), Cost.of(4, "#c:ingots/steel", "nuclearsq:steel_ingot_sqc")),
    SHARD("scherbe", "shard", 12, 1.15f, 1.25f, 5, 7, 1, -2, Cost.of(2, "#c:glass_blocks", "minecraft:glass"));

    public final String mesh, id;
    public final float height;
    private final float power, shortPower;
    private final int damage, speed, reach, durability;
    private final Cost[] costs;

    Head(String mesh, String id, float height, float power, float shortPower, int damage, int speed, int reach, int durability, Cost... costs) {
        this.mesh = mesh;
        this.id = id;
        this.height = height;
        this.power = power;
        this.shortPower = shortPower;
        this.damage = damage;
        this.speed = speed;
        this.reach = reach;
        this.durability = durability;
        this.costs = costs;
    }

    public float power(Handle handle) {
        return handle.power * (handle == Handle.SHORT ? shortPower : power);
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String key() {
        return "weapon.nuclearsq.head." + id;
    }

    @Override
    public Cost[] costs() {
        return costs;
    }

    @Override
    public int damage() {
        return damage;
    }

    @Override
    public int speed() {
        return speed;
    }

    @Override
    public int reach() {
        return reach;
    }

    @Override
    public int durability() {
        return durability;
    }
}
