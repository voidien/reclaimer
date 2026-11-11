package com.voidreclaimer.client.camera;

/**
 * The maths of a camera roll easing after a jump (held bodies, plan step 2.11): what is left to take off, the short way round, and how far it
 * goes in a frame. Pure, so it can be unit tested.
 */
public final class RollSettle {
    /** Degrees a second the camera rolls back to where it should be: a quarter turn in half a second. */
    public static final double DEGREES_PER_SECOND = 180.0;
    /** The longest frame counted, in seconds, so a stall doesn't skip the ease. */
    public static final double LONGEST_FRAME = 0.1;

    /**
     * The most the target roll moves in one frame and is still drawn as it is: a vessel turning or a roll key held moves it a few degrees a
     * frame, while a hold moving to another face, or a take-off's roll arriving a frame after the hold let go, jumps it at once.
     */
    public static final float LARGEST_STEP = 45f;

    private RollSettle() {}

    /** Whether the target went from {@code previous} to {@code target} in one frame too far to draw, the short way round. */
    public static boolean jumped(float previous, float target) {
        return Math.abs(wrap(target - previous)) > LARGEST_STEP;
    }

    /** The offset to draw on top of {@code target} so the view stays at {@code shown} for now, the short way round, in degrees. */
    public static float offset(float shown, float target) {
        return wrap(shown - target);
    }

    /** {@code offset} eased toward 0 over {@code seconds}, at {@link #DEGREES_PER_SECOND}. */
    public static float ease(float offset, double seconds) {
        double step = DEGREES_PER_SECOND * Math.max(0.0, Math.min(seconds, LONGEST_FRAME));
        if (Math.abs(offset) <= step) {
            return 0f;
        }
        return (float) (offset - Math.signum(offset) * step);
    }

    /** {@code degrees} brought within [-180, 180). */
    static float wrap(float degrees) {
        float wrapped = degrees % 360.0f;
        if (wrapped >= 180.0f) {
            wrapped -= 360.0f;
        }
        if (wrapped < -180.0f) {
            wrapped += 360.0f;
        }
        return wrapped;
    }
}
