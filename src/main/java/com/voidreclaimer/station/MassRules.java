package com.voidreclaimer.station;

/** The Artificial Mass block's numbers: its mass setting and what that costs. Pure, so it is unit-tested. */
public final class MassRules {
    private MassRules() {}

    /** The least and the most a mass setting may be. */
    public static final double MIN = 0.0;
    public static final double MAX = 1.0;

    /** A mass setting kept to 0 up to 1; anything that isn't a number is 0. */
    public static double mass(double asked) {
        return Double.isNaN(asked) ? MIN : Math.max(MIN, Math.min(MAX, asked));
    }

    /**
     * Forge Energy a tick for a block set to {@code mass}: {@code base} whatever it is set to, and up to {@code perMass} more by the
     * mass set (the owner's answer of 2026-11-10: a base plus more by the mass set), rounded up so any mass at all costs something.
     */
    public static int fePerTick(double mass, int base, int perMass) {
        return base + (int) Math.ceil(mass(mass) * perMass - 1.0E-9);
    }

    /** Turns blocks a tick each tick into blocks a second each second. */
    public static final double TICKS_SQUARED = 400.0;
    /** Blocks a second each second that normal gravity gives: vanilla's 0.08 a tick each tick. */
    public static final double NORMAL_PER_SECOND = com.voidreclaimer.space.GravityField.NORMAL * TICKS_SQUARED;

    /**
     * The impulse a field's {@code pull} (blocks a tick each tick, as {@code GravityField.pull} gives it: 0.08 down for normal gravity)
     * gives a block of {@code mass} (0 to 1) that weighs {@code kilograms} at full mass, over {@code seconds}: weight times time, in
     * kilogram blocks a second along the world's axes. Nothing for no mass.
     */
    public static net.minecraft.world.phys.Vec3 impulse(net.minecraft.world.phys.Vec3 pull, double mass, double kilograms, double seconds) {
        return pull.scale(TICKS_SQUARED * mass(mass) * Math.max(0.0, kilograms) * Math.max(0.0, seconds));
    }

    /**
     * The share of normal pull a vessel of {@code vesselKilograms} feels from a field that pulls only its mass blocks, which weigh
     * {@code pulledKilograms} at their settings (a field pulls no other block): what the whole vessel gains, as a share of what each
     * mass block is pulled by. Over 1 for a vessel lighter than its mass blocks' weight; nothing for no mass or a vessel weighed as none.
     */
    public static double share(double pulledKilograms, double vesselKilograms) {
        return pulledKilograms > 0.0 && vesselKilograms > 0.0 ? pulledKilograms / vesselKilograms : 0.0;
    }
}
