package com.nahidwin.entity;

public enum TotemAnim {
    AWAKEN, FLOAT, OBSERVE, ANNOYED, FURY, ATTACK, CAST, VICTORY, TAUNT, RETURN,
    STARE, PLAY, LOOK, NOD, ASCEND, GIANT;

    public static TotemAnim byId(int id) {
        return values()[Math.floorMod(id, values().length)];
    }
}
