package com.fanmod.powerring;

/** Способности: цена энергии и перезарядка в тиках (20 тиков = 1 секунда). */
public enum Ability {
    BEAM(20, 8),
    HAMMER(80, 30),
    GRAB(40, 10),
    WALL(100, 40),
    SHIELD(100, 40),
    DASH(40, 20);

    public final int cost;
    public final int cooldown;

    Ability(int cost, int cooldown) {
        this.cost = cost;
        this.cooldown = cooldown;
    }

    public String key() {
        return "ability.powerring." + name().toLowerCase(java.util.Locale.ROOT);
    }

    public static Ability byIndex(int index) {
        return values()[Math.floorMod(index, values().length)];
    }
}
