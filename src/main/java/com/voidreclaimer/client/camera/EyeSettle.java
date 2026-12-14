package com.voidreclaimer.client.camera;

import org.joml.Quaternionf;
import org.joml.Vector3d;

/**
 * The maths of a held body's eyes easing round when a frame lets it go or takes it (known issue let-go-eye-jump, 2026-12-14). Held, the
 * eyes sit along the frame's up from the feet; adrift, along the world's; off a deck turned over the two are twice the eye height apart,
 * and the camera would jump that far in one frame. Instead, from the frame the hold changes, the eyes are drawn where the camera's own
 * roll ease ({@link CameraSettle}, {@link RollSettle}) carries them: turned with the view as it rolls back, so a deck rolled about the
 * look moves them not at all against the view. What the roll can't carry (a deck tilted across the look) eases out at the same pace,
 * {@link RollSettle#DEGREES_PER_SECOND} of the eyes' own turn and never faster than the roll's ease: half a turn in about a second.
 * Pure, so it can be unit tested; one instance for the local player's camera.
 */
public final class EyeSettle {
    private Vector3d lastTarget;
    private Vector3d lastShown;
    private boolean lastHeld;
    /** What the roll's carry leaves at the change, still drawn at {@code share} of it. */
    private final Vector3d rest = new Vector3d();
    private double share;
    /** The camera's roll offset at the change, in degrees, and the eyes' own turn then. */
    private float rollAtStart;
    private double degrees;

    /** Forgets the last frame: the next one is drawn where it should be (photo mode, another world, no player). */
    public void reset() {
        lastTarget = null;
        lastShown = null;
        share = 0.0;
    }

    /** Whether the eyes are still easing. */
    public boolean easing() {
        return share > 0.0;
    }

    /**
     * Where to draw the eyes from the feet this frame, in the world, {@code seconds} after the last.
     *
     * @param target where they should be: the eye height along the frame's up when held, along the world's +Y when not
     * @param held whether a frame holds the body
     * @param camera the camera's turn as drawn this frame, with the roll {@link CameraSettle} shows
     * @param rollOffset how far that roll is from the one the camera should have, in degrees ({@link CameraSettle#rollOffset})
     */
    public Vector3d shown(Vector3d target, boolean held, Quaternionf camera, float rollOffset, double seconds) {
        Vector3d carried = carried(camera, rollOffset, target);
        if (lastShown != null && (held != lastHeld || degreesBetween(lastTarget, target) > RollSettle.LARGEST_STEP)) {
            rest.set(lastShown).sub(carried);
            share = 1.0;
            rollAtStart = Math.abs(rollOffset);
            degrees = degreesBetween(lastShown, target);
        } else if (share > 0.0) {
            double step = RollSettle.DEGREES_PER_SECOND * Math.max(0.0, Math.min(seconds, RollSettle.LONGEST_FRAME));
            double byTime = degrees <= 1.0e-6 ? 0.0 : share - step / degrees;
            double byRoll = rollAtStart > 1f ? Math.abs(rollOffset) / rollAtStart : 0.0;
            share = Math.max(0.0, Math.min(share, Math.max(byTime, byRoll)));
        }
        Vector3d shown = share > 0.0 ? carried.add(new Vector3d(rest).mul(share)) : new Vector3d(target);
        lastTarget = new Vector3d(target);
        lastShown = new Vector3d(shown);
        lastHeld = held;
        return shown;
    }

    /**
     * {@code eyes} turned as the camera is turned from where it should be to where it is drawn: vanilla's turn is
     * rotationYXZ(pi - yaw, -pitch, -roll), so a drawn roll {@code rollOffset} past the target's is the camera's own turn about its look.
     */
    static Vector3d carried(Quaternionf camera, float rollOffset, Vector3d eyes) {
        if (rollOffset == 0f) {
            return new Vector3d(eyes);
        }
        Quaternionf turn = new Quaternionf(camera).rotateZ(-(float) Math.toRadians(rollOffset)).mul(new Quaternionf(camera).conjugate());
        return eyes.rotate(new org.joml.Quaterniond(turn.x, turn.y, turn.z, turn.w), new Vector3d());
    }

    private static double degreesBetween(Vector3d a, Vector3d b) {
        double la = a.length();
        double lb = b.length();
        if (la < 1.0e-9 || lb < 1.0e-9) {
            return 0.0;
        }
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, a.dot(b) / (la * lb)))));
    }
}
