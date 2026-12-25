package com.sqc.nuclearsq.weapon;

public enum Binding implements WeaponPart {
    LEATHER("leder", "leather", 0, 0, 0, 5, Cost.of(2, "minecraft:leather")),
    TAPE("band", "tape", 0, 0, 0, 7, Cost.of(2, "nuclearsq:hdpe_sheet_sqc", "mekanism:hdpe_sheet")),
    WIRE("draht", "wire", 0, 0, 0, 6, Cost.of(4, "minecraft:copper_ingot")),
    CLOTH("stoff", "cloth", 0, 0, 0, 3, Cost.of(2, "#minecraft:wool", "minecraft:white_wool"));

    public final String mesh, id;
    private final int damage, speed, reach, durability;
    private final Cost[] costs;

    Binding(String mesh, String id, int damage, int speed, int reach, int durability, Cost... costs) {
        this.mesh = mesh;
        this.id = id;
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
        return "weapon.nuclearsq.binding." + id;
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
