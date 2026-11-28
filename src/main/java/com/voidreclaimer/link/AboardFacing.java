package com.voidreclaimer.link;

import org.joml.Quaterniondc;
import org.joml.Vector3d;

/**
 * The way a body left on a ship faces, kept in the ship's frame so that a ship turning later turns the body with it (the known issue "A body
 * left on a parked ship through its Uplink rides it, but only its feet do", fixed 2026-11-28 for its facing along the deck). Yaw and pitch
 * are the game's own: yaw 0 looks along +Z, 90 along -X; pitch 90 looks straight down. Pure math, so a unit test reaches it.
 */
public final class AboardFacing {
    /** How far, in degrees, a turned facing has to differ before the link is written again. */
    static final float TURNED = 0.5f;

    private AboardFacing() {}

    /** The unit vector {@code yaw} and {@code pitch} look along in the world, as {@code Vec3.directionFromRotation} gives it. */
    static Vector3d look(float yaw, float pitch) {
        double y = Math.toRadians(yaw);
        double p = Math.toRadians(pitch);
        return new Vector3d(-Math.sin(y) * Math.cos(p), -Math.sin(p), Math.cos(y) * Math.cos(p));
    }

    /** The steepest pitch a kept facing has, so that a body left looking straight up or down still keeps a yaw to turn with the ship. */
    static final float STEEPEST = 89.5f;

    /**
     * The facing {@code yaw} and {@code pitch} in the world, as a unit vector in the frame of a ship turned by {@code orientation}. The pitch
     * is held within {@link #STEEPEST}: a look straight down names no yaw, and a body left so would never turn.
     */
    public static Vector3d local(Quaterniondc orientation, float yaw, float pitch) {
        return orientation.transformInverse(look(yaw, Math.max(-STEEPEST, Math.min(STEEPEST, pitch))));
    }

    /**
     * {yaw, pitch} in the world of {@code local}, a facing in the frame of a ship turned by {@code orientation}. Looking straight up or down
     * names no yaw, so {@code yaw} is kept then.
     */
    public static float[] world(Quaterniondc orientation, double x, double y, double z, float yaw) {
        Vector3d look = orientation.transform(new Vector3d(x, y, z));
        double length = look.length();
        if (length < 1.0e-9) {
            return new float[] {yaw, 0f};
        }
        look.div(length);
        double flat = Math.sqrt(look.x * look.x + look.z * look.z);
        float pitch = (float) Math.toDegrees(-Math.atan2(look.y, flat));
        float turned = flat < 1.0e-6 ? yaw : (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        return new float[] {turned, pitch};
    }

    /** Whether two yaws differ by more than {@link #TURNED}, the long way round counted the short way. */
    static boolean turned(float a, float b) {
        float d = ((a - b) % 360f + 540f) % 360f - 180f;
        return Math.abs(d) > TURNED;
    }
}
