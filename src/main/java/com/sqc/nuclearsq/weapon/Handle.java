package com.sqc.nuclearsq.weapon;

public enum Handle implements WeaponPart {
    WOOD("holz", "wood", 26, 1.3f, 2, 11, 14, 22, 1, 0, 1, 4, 0, Cost.of(4, "minecraft:stick")),
    PIPE("rohr", "pipe", 26, 1.4f, 2, 10, 13, 21, 0.94f, 1, 0, 4, 2, Cost.of(2, "nuclearsq:pipe_basic_sqc")),
    CLADDING("huelle", "cladding", 46, 1, 15, 24, 32, 41, 1.05f, 0, -1, 7, 1, Cost.of(4, "nuclearsq:zircaloy_sheet_sqc")),
    REBAR("beton", "rebar", 28, 1, 1.5f, 11, 14, 23, 1, 1, -1, 5, 1, Cost.of(4, "#c:ingots/steel", "nuclearsq:steel_ingot_sqc")),
    SHORT("kurz", "short", 10, 1.3f, 1.6f, 6.4f, 6.6f, 7.9f, 1, -1, 3, 1, 0, Cost.of(2, "minecraft:stick"));

    public final String mesh, id;
    public final float length, radius, handLow, handHigh, zoneLow, zoneHigh, power;
    private final int damage, speed, reach, durability;
    private final Cost[] costs;

    Handle(String mesh, String id, float length, float radius, float handLow, float handHigh, float zoneLow, float zoneHigh, float power,
           int damage, int speed, int reach, int durability, Cost... costs) {
        this.mesh = mesh;
        this.id = id;
        this.length = length;
        this.radius = radius;
        this.handLow = handLow;
        this.handHigh = handHigh;
        this.zoneLow = zoneLow;
        this.zoneHigh = zoneHigh;
        this.power = power;
        this.damage = damage;
        this.speed = speed;
        this.reach = reach;
        this.durability = durability;
        this.costs = costs;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public String key() {
        return "weapon.nuclearsq.handle." + id;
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
