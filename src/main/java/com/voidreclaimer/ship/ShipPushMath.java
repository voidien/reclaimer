package com.voidreclaimer.ship;

/** Config-free numbers of a body meeting a ship, so they can be unit-tested. Masses are what each counts for against the other. */
public final class ShipPushMath {
    private ShipPushMath() {}

    /** The mass that counts in a hit that doesn't bounce: never more than either of the two. */
    public static double shared(double one, double other) {
        return one <= 0.0 || other <= 0.0 ? 0.0 : one * other / (one + other);
    }

    /** How much of the speed the two closed at a body really loses, 0 to 1: nearly all against a heavy ship, and little against a light one that gives way. */
    public static double bodyLoses(double bodyMass, double shipMass) {
        return shipMass <= 0.0 ? 0.0 : shipMass / (Math.max(0.0, bodyMass) + shipMass);
    }

    /** The mass a hit pushes with: {@link #shared}, held so that one hit gives a ship at most {@code most} of the speed the two closed at. */
    public static double pushMass(double bodyMass, double shipMass, double most) {
        return Math.min(shared(bodyMass, shipMass), Math.max(0.0, shipMass) * most);
    }

    /** A mob's mass, in a body's units: its box's volume in blocks, {@code width} squared times {@code height}, times {@code aBlock}. */
    public static double mobMass(double width, double height, double aBlock) {
        double mass = width * width * height * aBlock;
        return Double.isFinite(mass) && mass > 0.0 ? mass : 0.0;
    }

    /** Vanilla's drag along a fall, each tick: a fall never passes {@code pull / (1 - FALL_DRAG)}. */
    private static final double FALL_DRAG = 0.98;

    /**
     * How fast a body lands after falling {@code fall} blocks at {@code pull} blocks a tick each tick, in blocks a tick: the speed a fall
     * from rest reaches with no drag, held to the speed drag stops a fall at.
     */
    public static double landingSpeed(double fall, double pull) {
        return landingSpeed(fall, pull, 0.0);
    }

    /** {@link #landingSpeed(double, double)} for a body already going down at {@code entered} blocks a tick as its fall began. */
    public static double landingSpeed(double fall, double pull, double entered) {
        if (!(fall > 0.0) || !(pull > 0.0)) {
            return 0.0;
        }
        double before = Double.isFinite(entered) && entered > 0.0 ? entered : 0.0;
        return Math.min(Math.sqrt(before * before + 2.0 * pull * fall), Math.max(before, pull / (1.0 - FALL_DRAG)));
    }
}
