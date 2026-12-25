package com.sqc.nuclearsq.weapon;

public interface WeaponPart {
    String id();

    String key();

    Cost[] costs();

    int damage();

    int speed();

    int reach();

    int durability();
}
