package com.voidreclaimer.ship;

/**
 * The six axes of flying a ship, each from -1 to 1: what the steering code works from. A pilot's keys ({@link PilotInput}) give -1, 0
 * or 1; a script at the Helm may give anything between. Signs are {@link PilotInput}'s: positive is forward, right, up, roll right,
 * nose up, turn left. A value outside the range is held to it, and one that is not a number counts as 0. An axis is touched when it
 * is not exactly 0: the dampener and the RCS lock hold only the axes left alone.
 */
public record PilotAxes(double surge, double sway, double heave, double roll, double pitch, double yaw) {
    public static final PilotAxes NONE = new PilotAxes(0, 0, 0, 0, 0, 0);

    public PilotAxes {
        surge = held(surge);
        sway = held(sway);
        heave = held(heave);
        roll = held(roll);
        pitch = held(pitch);
        yaw = held(yaw);
    }

    /** A pilot's keys as axes: each -1, 0 or 1. */
    public static PilotAxes of(PilotInput keys) {
        return keys.isActive() ? new PilotAxes(keys.surge(), keys.sway(), keys.heave(), keys.roll(), keys.pitch(), keys.yaw()) : NONE;
    }

    /** Whether any axis is touched. */
    public boolean isActive() {
        return moves() || turns();
    }

    /** Whether surge, sway or heave is touched. */
    public boolean moves() {
        return surge != 0.0 || sway != 0.0 || heave != 0.0;
    }

    /** Whether roll, pitch or yaw is touched. */
    public boolean turns() {
        return roll != 0.0 || pitch != 0.0 || yaw != 0.0;
    }

    private static double held(double value) {
        // Not a number compares false with everything, so it is caught first. Adding 0.0 turns -0.0 into 0.0, so equal axes are equal records.
        return Double.isNaN(value) ? 0.0 : Math.max(-1.0, Math.min(1.0, value)) + 0.0;
    }
}
