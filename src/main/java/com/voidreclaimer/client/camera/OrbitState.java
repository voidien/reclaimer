package com.voidreclaimer.client.camera;

/**
 * The orbit camera's angles and zoom, kept free of rendering classes so they can be unit-tested. While the orbit camera is on,
 * mouse movement turns the camera around the body; scrolling zooms. Once it is off the camera eases back behind the body.
 * Angles are offsets (degrees) from where the body looks, so the body itself never turns.
 */
public final class OrbitState {
    public static final float MAX_PITCH = 89f;
    public static final float MIN_ZOOM = 0.25f;
    public static final float MAX_ZOOM = 6f;
    /** Share of the remaining offset removed each tick after release. */
    public static final float RETURN = 0.25f;
    /** Degrees per unit of mouse movement. */
    public static final float SENSITIVITY = 0.15f;

    private float yaw;
    private float pitch;
    private float zoom = 1f;
    private float oldYaw;
    private float oldPitch;

    public float yaw(float partialTick) {
        return oldYaw + (yaw - oldYaw) * partialTick;
    }

    public float pitch(float partialTick) {
        return oldPitch + (pitch - oldPitch) * partialTick;
    }

    public float zoom() {
        return zoom;
    }

    /**
     * True while the camera is away from its default place at any point of this tick (so the body camera code can skip all work otherwise):
     * the last tick's angles too, so the ease back's last tick, from its last small offset to none, is still drawn between them and the
     * camera doesn't snap home at the tick's start (camcheck sweep, 2026-12-13: 0.05° at once, 0.1 b at a Titan's 100-block orbit).
     */
    public boolean offset() {
        return Math.abs(yaw) > 1.0E-3f || Math.abs(pitch) > 1.0E-3f || Math.abs(oldYaw) > 1.0E-3f || Math.abs(oldPitch) > 1.0E-3f;
    }

    /**
     * One client tick with the player's settings: {@code sensitivity} multiplies the mouse movement, and {@code invertY} swaps its up
     * and down (client config, {@code camera} section).
     */
    public void tick(boolean held, double dx, double dy, double sensitivity, boolean invertY) {
        tick(held, dx * sensitivity, (invertY ? -dy : dy) * sensitivity);
    }

    /** One client tick: {@code dx, dy} are the mouse movement since the last tick, used only while {@code held}. */
    public void tick(boolean held, double dx, double dy) {
        oldYaw = yaw;
        oldPitch = pitch;
        if (held) {
            yaw = wrap(yaw + (float) dx * SENSITIVITY);
            // Wrapping past 180 must not make the blend go the long way round.
            oldYaw = nearTo(oldYaw, yaw);
            pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, pitch + (float) dy * SENSITIVITY));
        } else {
            // Take the short way back round, and keep old and new on the same side so the blend never spins.
            yaw = wrap(yaw);
            oldYaw = nearTo(oldYaw, yaw);
            yaw -= yaw * RETURN;
            pitch -= pitch * RETURN;
            if (Math.abs(yaw) < 0.05f) {
                yaw = 0f;
            }
            if (Math.abs(pitch) < 0.05f) {
                pitch = 0f;
            }
        }
    }

    /**
     * Whether the mouse swings the camera instead of turning the body: the orbit toggle in third person, or the Free Look key held in
     * any view, first person too. Never under a screen.
     */
    public static boolean swings(boolean thirdPerson, boolean on, boolean freeLook, boolean screen) {
        return !screen && (freeLook || (thirdPerson && on));
    }

    /** Scroll steps: positive zooms in. Each step changes the distance by 15%. */
    public void scroll(double steps) {
        zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, (float) (zoom * Math.pow(0.85, steps))));
    }

    /**
     * Whether the orbit camera is on after a tick with {@code presses} presses of its key: each press switches it, and it is off
     * whenever the view is not third person ({@code thirdPerson} false), so it never comes back on by itself.
     */
    public static boolean nextOn(boolean on, int presses, boolean thirdPerson) {
        return thirdPerson && (presses % 2 == 1) != on;
    }

    public void reset() {
        yaw = pitch = oldYaw = oldPitch = 0f;
        zoom = 1f;
    }

    private static float wrap(float degrees) {
        float wrapped = degrees % 360f;
        return wrapped > 180f ? wrapped - 360f : wrapped < -180f ? wrapped + 360f : wrapped;
    }

    private static float nearTo(float value, float reference) {
        float v = value;
        while (v - reference > 180f) {
            v -= 360f;
        }
        while (v - reference < -180f) {
            v += 360f;
        }
        return v;
    }
}
