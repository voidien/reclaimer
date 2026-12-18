package com.voidreclaimer.shipcam;

/**
 * A Hull Camera's turn and zoom (ship cameras PR 7, the plan's {@code cam-turn}), pure so they are tested alone: the server keeps only
 * the target a computer set, clamped here; each player's game eases what it draws toward it ({@link #ease}). Yaw turns the picture's
 * view toward its right, pitch toward its top, both in degrees from the way the camera faces, in its own frame (a ship's, aboard one).
 */
public final class CameraTurn {
    /** The farthest a camera turns each way from its facing, in degrees, on each axis. */
    public static final float MOST_TURN = 60f;
    /** The zoom's range: 1x is the camera's whole view, 4x a quarter of it across. */
    public static final float MIN_ZOOM = 1f;
    public static final float MAX_ZOOM = 4f;
    /** How fast a camera turns, in degrees a second. */
    public static final float TURN_RATE = 30f;
    /** How fast it zooms: its zoom doubles (or halves) in this many seconds at most. */
    public static final float ZOOM_DOUBLING_SECONDS = 1f;
    /** Within this many degrees of its target a turn slows, so it settles rather than stops dead (and the zoom, in doublings, the same). */
    public static final float SETTLE = 5f;

    private CameraTurn() {}

    /** A turn of {@code degrees} kept within {@link #MOST_TURN} each way; not a number gives 0. */
    public static float clampTurn(double degrees) {
        if (Double.isNaN(degrees)) {
            return 0f;
        }
        return (float) Math.max(-MOST_TURN, Math.min(MOST_TURN, degrees));
    }

    /** A zoom of {@code zoom} kept between {@link #MIN_ZOOM} and {@link #MAX_ZOOM}; not a number gives 1x. */
    public static float clampZoom(double zoom) {
        if (Double.isNaN(zoom)) {
            return MIN_ZOOM;
        }
        return (float) Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom));
    }

    /** The view's height in degrees at {@code zoom}: {@code fov} at 1x, its half-angle's tangent shrunk by the zoom. */
    /**
     * A kept turn or zoom as CC hands it back: the shortest decimal that reads back as the same float, so {@code turn(15.3, 0)} answers
     * 15.3 and not 15.300000190734863, and a script comparing {@code getZoom() == 1.1} holds (the cam-turn review).
     */
    public static double forLua(float value) {
        return Double.parseDouble(Float.toString(value));
    }

    public static double fov(double fov, double zoom) {
        double tan = Math.tan(Math.toRadians(fov) / 2.0) / Math.max(MIN_ZOOM, zoom);
        return Math.toDegrees(2.0 * Math.atan(tan));
    }

    /**
     * One step of a turn from {@code shown} toward {@code target} over {@code seconds}: at {@link #TURN_RATE} degrees a second, slowing
     * within {@link #SETTLE} degrees of it, never past it.
     */
    public static float easeAngle(float shown, float target, double seconds) {
        return (float) step(shown, target, seconds, TURN_RATE);
    }

    /** One step of the zoom from {@code shown} toward {@code target} over {@code seconds}, in doublings: as {@link #easeAngle}. */
    public static float easeZoom(float shown, float target, double seconds) {
        double from = Math.log(Math.max(MIN_ZOOM, shown)) / Math.log(2);
        double to = Math.log(Math.max(MIN_ZOOM, target)) / Math.log(2);
        // In doublings, scaled so SETTLE reads as degrees: one doubling a ZOOM_DOUBLING_SECONDS as TURN_RATE degrees a second.
        double scale = TURN_RATE * ZOOM_DOUBLING_SECONDS;
        double stepped = step(from * scale, to * scale, seconds, TURN_RATE) / scale;
        return (float) Math.pow(2, stepped);
    }

    private static double step(double shown, double target, double seconds, double rate) {
        double left = target - shown;
        if (seconds <= 0 || left == 0) {
            return seconds <= 0 ? shown : target;
        }
        double speed = rate * Math.min(1.0, Math.abs(left) / SETTLE);
        // A slow last stretch still ends: never under a tenth of the rate.
        double move = Math.max(speed, rate * 0.1) * seconds;
        return Math.abs(left) <= move ? target : shown + Math.signum(left) * move;
    }
}
