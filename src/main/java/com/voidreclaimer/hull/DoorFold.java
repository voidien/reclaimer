package com.voidreclaimer.hull;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * How a Hangar Door folds (the owner's answer n1225d-fold of 2026-12-25: a zigzag that folds into the wall beside it, and two big halves).
 * A fixed set: each is drawn by code of its own ({@link Folding}).
 */
public enum DoorFold implements StringRepresentable {
    /** A zigzag of leaves half a block long that folds into the wall. It never leaves the door's own row of blocks. */
    ZIGZAG,
    /** Two halves that fold out and lie flat on the wall, on the side the way the door's axis counts up: east, up or south. */
    HALVES,
    /** Two halves on the other side. */
    HALVES_BACK;

    private final String id = name().toLowerCase(Locale.ROOT);

    @Override
    public String getSerializedName() {
        return id;
    }

    public boolean halves() {
        return this != ZIGZAG;
    }

    /** The same fold with the axis counted the other way: a door turned or mirrored. */
    DoorFold turned() {
        return this == HALVES ? HALVES_BACK : this == HALVES_BACK ? HALVES : this;
    }

    /** What a wrench makes of it: the zigzag, then halves away from who holds the wrench, then halves toward them. */
    DoorFold next(boolean awayIsUp) {
        DoorFold away = awayIsUp ? HALVES : HALVES_BACK;
        return this == ZIGZAG ? away : this == away ? away.turned() : ZIGZAG;
    }
}
