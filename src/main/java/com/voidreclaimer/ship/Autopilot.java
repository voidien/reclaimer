package com.voidreclaimer.ship;

import javax.annotation.Nullable;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/**
 * A command a script gives the Helm in place of flying every axis itself (CC item 2, "The autopilot"): each tick it says what the Helm
 * should bring the vessel to, and the Helm's own steering does it with the real thrusters. Pure, so the numbers can be unit-tested.
 *
 * <p>This first part is the way to face. An axis the script holds itself ({@link PilotAxes}) wins on that axis, as a key wins over a
 * hold. The commands are the Helm's Lua functions, one each, so the set is closed: a new one is a new function.
 */
public sealed interface Autopilot permits Autopilot.FaceDirection, Autopilot.FaceVelocity {
    /** The command's name, as the Lua function that gives it. */
    String name();

    /**
     * The way the nose should point this tick: a unit vector in the world, or null when the command has no wish now (the script's own
     * RCS lock then decides, as with no command).
     *
     * @param velocity the vessel's velocity in the world, blocks a second
     */
    @Nullable
    Vector3d facing(Vector3dc velocity);

    /** Hold the nose along a way in the world, given as a unit vector. */
    record FaceDirection(double x, double y, double z) implements Autopilot {
        /** A way shorter than this has no direction. */
        static final double SHORTEST = 1.0e-6;

        /**
         * The command for the way {@code (x, y, z)}, of any length.
         *
         * @throws IllegalArgumentException for a part that is not a number, or a way with no length
         */
        public static FaceDirection of(double x, double y, double z) {
            double length = Math.sqrt(x * x + y * y + z * z);
            if (!Double.isFinite(length) || length < SHORTEST) {
                throw new IllegalArgumentException("a direction needs three numbers that are not all 0");
            }
            return new FaceDirection(x / length, y / length, z / length);
        }

        @Override
        public String name() {
            return "faceDirection";
        }

        @Override
        public Vector3d facing(Vector3dc velocity) {
            return new Vector3d(x, y, z);
        }
    }

    /** Keep the nose along the way the vessel goes (prograde). Too slow to be going anywhere, it has no wish. */
    record FaceVelocity() implements Autopilot {
        @Override
        public String name() {
            return "faceVelocity";
        }

        @Nullable
        @Override
        public Vector3d facing(Vector3dc velocity) {
            double speed = velocity.length();
            return Double.isFinite(speed) && speed >= Prograde.SHOWN_FROM ? new Vector3d(velocity).div(speed) : null;
        }
    }
}
