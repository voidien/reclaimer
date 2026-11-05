package com.voidreclaimer.debug.showcase;

import java.util.Locale;

/** The showcase's wings: one row of exhibits each in deep space (the owner's plan of 2026-11-04), Earth's ending at its portal. */
public enum Wing {
    HUB("Hub"),
    BLOCKS("Blocks"),
    FACTORY("Factory"),
    SHIPS("Ships and stations"),
    BODIES("Bodies and remote control"),
    SPACE("Deep space"),
    EARTH("Earth");

    private final String title;

    Wing(String title) {
        this.title = title;
    }

    /** Its row in the grid, from the hub's. */
    public int row() {
        return ordinal();
    }

    public String title() {
        return title;
    }

    /** Its name in commands. */
    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The page listing its exhibits, which {@code ExhibitsListedTest} checks. */
    public String docFile() {
        return "docs/showcase/" + id() + ".md";
    }
}
