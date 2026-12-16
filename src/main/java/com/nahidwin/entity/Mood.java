package com.nahidwin.entity;

/** Personalidade do totem. attackInterval em ticks; speed e a suavizacao do voo. */
public enum Mood {
    CALM(40, 0.10, 0xFFD54A),
    CURIOUS(30, 0.14, 0x7FE7FF),
    ANNOYED(24, 0.18, 0xFF9A2E),
    ANGRY(16, 0.26, 0xFF4A2E),
    FURIOUS(8, 0.42, 0xD40018),
    PROTECTIVE(14, 0.34, 0x66FF99);

    public final int attackInterval;
    public final double speed;
    public final int color;

    Mood(int attackInterval, double speed, int color) {
        this.attackInterval = attackInterval;
        this.speed = speed;
        this.color = color;
    }

    public static Mood byId(int id) {
        return values()[Math.floorMod(id, values().length)];
    }
}
