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
}
