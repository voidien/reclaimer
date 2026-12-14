package com.voidreclaimer.ship;

/** What a Reaction Wheel Gyroscope can do. Pure, so it can be unit tested. */
public final class GyroscopeMath {
    /** A brake that starts with exactly enough has nothing for the turn being lost as it goes. */
    private static final double RESERVE_MARGIN = 1.25;
    private static final double TICKS_PER_SECOND = 20.0;

    private GyroscopeMath() {}

    /**
     * How fast one Gyroscope changes a ship's spin, as a share of the ship's own inertia, so its feel doesn't go by the ship's shape or its
     * weight alone: a small ship can't be flung about, and a big one needs more of them but isn't out of reach.
     *
     * @param mass       the ship's mass
     * @param turn       radians per second squared on a ship of no mass
     * @param halfAtMass the mass at which it gives half of {@code turn}
     */
    public static double turn(double mass, double turn, double halfAtMass) {
        return turn / (1.0 + Math.max(0.0, mass) / halfAtMass);
    }

    /**
     * Whether a ship's Gyroscopes may spend on anything but stopping: only if what they hold still stops the spin. Nothing else slows a ship
     * in space, so one that spends its last energy turning is left spinning for good.
     *
     * @param spin      how fast the ship spins, radians per second
     * @param turn      how fast one Gyroscope changes that, radians per second squared
     * @param stored    the Forge Energy in all the ship's Gyroscopes: stopping costs the same however many share it
     * @param fePerTick Forge Energy one uses at full power
     */
    public static boolean maySpinUp(double spin, double turn, int stored, int fePerTick) {
        if (turn <= 0.0) {
            return false;
        }
        return stored >= Math.abs(spin) / turn * TICKS_PER_SECOND * fePerTick * RESERVE_MARGIN;
    }

    /**
     * A computer's turn ({@code setTurn}) as the axis it turns about in the ship's frame, each part -1 to 1: {@code pitch} nose up, {@code yaw}
     * turn left and {@code roll} roll right, by the Helm's rule ({@link ThrustAllocator}: roll right about forward, nose up about right, turn
     * left about up), for a Helm facing the ship's own north: forward -z, right +x, up +y. A part outside -1 to 1 is held to it.
     */
    public static org.joml.Vector3d shipTurn(double pitch, double yaw, double roll) {
        return new org.joml.Vector3d(clampAxis(pitch), clampAxis(yaw), -clampAxis(roll));
    }

    private static double clampAxis(double axis) {
        return Math.max(-1.0, Math.min(1.0, axis));
    }
}
