package com.voidreclaimer.space;

import java.util.Locale;

/**
 * What a Gravity Generator's field pulls toward (the owner's answer of 2026-11-04): the generator itself, or flat onto the surface it is
 * fixed to. A fixed set by design: each is a rule of {@link GravityField}'s math, not content. An unknown saved name reads as {@link #PLANE}.
 */
public enum GravityMode {
    /** Toward the generator, from every side: a small asteroid with one at its heart pulls you onto its surface everywhere. */
    POINT,
    /** Straight onto the surface it is fixed to, on the side it faces: a floor, a wall or a ceiling. */
    PLANE;

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The mode a saved or typed name means; anything unknown is {@link #PLANE}. */
    public static GravityMode of(String name) {
        for (GravityMode mode : values()) {
            if (mode.id().equalsIgnoreCase(name)) {
                return mode;
            }
        }
        return PLANE;
    }

    public GravityMode other() {
        return this == POINT ? PLANE : POINT;
    }
}
