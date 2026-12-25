package com.sqc.nuclearsq.weapon;

public enum Extra implements WeaponPart {
    NONE("ohne", "none", 0, 0, 0, 0),
    NAILS("naegel", "nails", 1, 0, 0, 0, Cost.of(12, "minecraft:iron_nugget")),
    BARBED("draht", "barbed", 1, 0, 0, 1, Cost.of(4, "minecraft:iron_ingot")),
    WEIGHT("gewicht", "weight", 2, -1, 0, 0, Cost.of(2, "#c:ingots/steel", "nuclearsq:steel_ingot_sqc")),
    FIRE("feuer", "fire", 1, 0, 0, -2, Cost.of(2, "#minecraft:wool", "minecraft:white_wool"), Cost.of(2, "nuclearsq:coke_sqc"));

    public final String mesh, id;
    private final int damage, speed, reach, durability;
    private final Cost[] costs;

    Extra(String mesh, String id, int damage, int speed, int reach, int durability, Cost... costs) {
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
        return "weapon.nuclearsq.extra." + id;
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
