package com.voidreclaimer.fabricator;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/**
 * Where what a Fabricator makes goes (the owner's answer of 2026-11-14: a choice per Fabricator). A fixed set by design
 * ({@code docs/design/extension-points.md}, "Fixed sets").
 */
public enum OutputTo implements StringRepresentable {
    /** The nine output slots, taken by hand or by pipe: the default. */
    SLOTS,
    /**
     * The storage touching the Fabricator, or aboard its ship. A finished job still lands in the output slots; every few ticks the slots
     * are emptied into the storage, so they only fill when the storage has no room, and a job never waits for room while the storage has some.
     */
    STORAGE;

    /** The other one: what a button steps to. */
    public OutputTo next() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The mode saved under {@code name}; the default for anything else, so an unknown or missing value never stops a block loading. */
    public static OutputTo byName(String name) {
        for (OutputTo mode : values()) {
            if (mode.getSerializedName().equals(name)) {
                return mode;
            }
        }
        return SLOTS;
    }

    /** The mode at {@code index} in {@link #values}; the default for an index out of range. */
    public static OutputTo byIndex(int index) {
        return index >= 0 && index < values().length ? values()[index] : SLOTS;
    }
}
