package com.voidreclaimer.station;

/** The Artificial Mass block's numbers: its mass setting and what that costs. Pure, so it is unit-tested. */
public final class MassRules {
    private MassRules() {}

    /** A mass setting kept to 0 up to 1; anything that isn't a number is 0. */
    public static double mass(double asked) {
        return Double.isNaN(asked) ? 0.0 : Math.max(0.0, Math.min(1.0, asked));
    }

    /**
     * Forge Energy a tick for a block set to {@code mass}: {@code base} whatever it is set to, and up to {@code perMass} more by the
     * mass set (the owner's answer of 2026-11-10: a base plus more by the mass set), rounded up so any mass at all costs something.
     */
    public static int fePerTick(double mass, int base, int perMass) {
        return base + (int) Math.ceil(mass(mass) * perMass - 1.0E-9);
    }
}
