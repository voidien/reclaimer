package com.voidreclaimer.ship;

import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * The maths of a Helm keeping its vessel at a spot (CC item 2, {@code holdPosition}): the speed the vessel should have toward the
 * spot. The Helm's dampener then brings the vessel to that speed, as it brings it to a matched vessel's. Pure, for unit tests.
 *
 * <p>Each of the ship's three axes on its own, as the dampener works: the wanted speed points at the spot, falls with the distance,
 * and is never more than the thrusters against it could stop in the distance left. An axis the ship cannot push along both ways is
 * not flown: it could not get there, or could not stop there (the dampener still stops what drift it can on it).
 *
 * <p>The dampener is a loop of its own: it opens the thrusters by the drift from the wanted speed, full at {@code HOLD_RAMP}. A hold
 * that asked for speed faster than that loop can follow would swing past its spot, so a weak axis closes more gently
 * ({@link Rules#damping}).
 */
public final class PositionHold {
    private PositionHold() {}

    /**
     * The numbers of the hold.
     *
     * @param closing  the wanted speed for each block of distance, per second: near the spot the vessel closes a share of what is left
     * @param topSpeed the most the hold ever asks for, blocks a second
     * @param braking  the share of the thrusters' braking the approach counts on, 0 to 1: the rest is in hand
     * @param arrived  nearer than this, in blocks, an axis is there and nothing is asked
     * @param damping  an axis closes no faster, for each block, than its weaker thrust (blocks a second each second) over this: 4 times
     *                 the dampener's ramp keeps the two loops from swinging past the spot
     */
    public record Rules(double closing, double topSpeed, double braking, double arrived, double damping) {
        public static final Rules DEFAULT = new Rules(1.0, 8.0, 0.5, 0.01, 4.0 * HelmBlockEntity.HOLD_RAMP);

        /**
         * The rules a server sets: its config's {@code ship.helmHoldClosing}, {@code helmHoldTopSpeed}, {@code helmHoldBraking},
         * {@code helmHoldArrived} and {@code helmHoldDamping}, in that order (the owner's answer of 2026-11-12: all five).
         */
        public static Rules of(double closing, double topSpeed, double braking, double arrived, double damping) {
            return new Rules(closing, topSpeed, braking, arrived, damping);
        }
    }

    /**
     * The speed a vessel should have, in its own frame, to come to a spot and stop there.
     *
     * @param offset        from the vessel to the spot, in the ship's frame, blocks
     * @param stopsPositive what the thrusters can take off a motion along each axis's positive way, blocks a second each second
     * @param stopsNegative the same for a motion along each axis's negative way
     */
    public static Vector3d wanted(Vector3dc offset, Vector3dc stopsPositive, Vector3dc stopsNegative, Rules rules) {
        return new Vector3d(axis(offset.x(), stopsPositive.x(), stopsNegative.x(), rules), axis(offset.y(), stopsPositive.y(), stopsNegative.y(), rules),
                axis(offset.z(), stopsPositive.z(), stopsNegative.z(), rules));
    }

    static double axis(double offset, double stopsPositive, double stopsNegative, Rules rules) {
        double distance = Math.abs(offset);
        // Going the positive way, what stops a positive motion brakes, and what stops a negative one is what pushes there.
        double brake = offset > 0 ? stopsPositive : stopsNegative;
        double push = offset > 0 ? stopsNegative : stopsPositive;
        if (!(distance >= rules.arrived()) || !(brake > 0.0) || !(push > 0.0) || !Double.isFinite(distance)) {
            return 0.0;
        }
        // From speed v a brake of a stops in v * v / 2a blocks.
        double stoppable = Math.sqrt(2.0 * brake * rules.braking() * distance);
        double closing = Math.min(rules.closing(), Math.min(brake, push) / rules.damping());
        return Math.signum(offset) * Math.min(rules.topSpeed(), Math.min(closing * distance, stoppable));
    }
}
