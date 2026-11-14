package com.voidreclaimer.fabricator;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * Where a Fabricator pays a job's items from (the owner's answer of 2026-11-14: storage first, then the body, with a toggle on the
 * screen to use only one). A fixed set by design ({@code docs/design/extension-points.md}, "Fixed sets"): the three ways a row of
 * slots can be made of a body and storage.
 */
public enum PayFrom implements StringRepresentable {
    /** The storage first, then the body: the default. */
    BOTH,
    /** The storage only: a body's pockets are never touched. */
    STORAGE,
    /** The body only: the storage touching the Fabricator is left alone. */
    BODY;

    /** Whether the containers touching the Fabricator pay. */
    public boolean usesStorage() {
        return this != BODY;
    }

    /** Whether the body pays. */
    public boolean usesBody() {
        return this != STORAGE;
    }

    /** The next in the cycle a button steps through. */
    public PayFrom next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The mode saved under {@code name}; the default for anything else, so an unknown or missing value never stops a block loading. */
    public static PayFrom byName(String name) {
        for (PayFrom mode : values()) {
            if (mode.getSerializedName().equals(name)) {
                return mode;
            }
        }
        return BOTH;
    }

    /** The mode at {@code index} in {@link #values}; the default for an index out of range. */
    public static PayFrom byIndex(int index) {
        return index >= 0 && index < values().length ? values()[index] : BOTH;
    }
}
