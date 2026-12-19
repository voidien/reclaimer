package com.voidreclaimer.client.camera;

import com.voidreclaimer.ClientConfig;
import com.voidreclaimer.network.CrashShakePayload;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The crash shake on the client (crash damage PR 2): a hit told by {@link CrashShakePayload} shakes the view's yaw, pitch and a little
 * roll, by {@link ShakeMath}, timed by the clock rather than ticks so it stays smooth at any frame rate. A new hit takes over only when it
 * shakes harder than what is left of the last. Off with {@code crashShake}, scaled by {@code crashShakeStrength}, never in photo mode.
 * Added by {@link CameraSettle} after it has worked out its roll, so the shake never reads to it as a jump to ease.
 */
public final class CrashShake {
    private CrashShake() {}

    private static double degrees;
    private static double seconds;
    private static long started;
    private static double phase;

    /** A hit told by the server. */
    public static void onShake(CrashShakePayload payload) {
        if (!ClientConfig.CRASH_SHAKE.get()) {
            return;
        }
        double severity = ShakeMath.severity(payload.g());
        double peak = ShakeMath.degrees(severity, ClientConfig.CRASH_SHAKE_STRENGTH.get());
        long now = System.nanoTime();
        if (severity <= 0.0 || peak <= 0.0 || peak < ShakeMath.left(degrees, seconds, (now - started) / 1.0e9)) {
            return;
        }
        degrees = peak;
        seconds = ShakeMath.seconds(severity);
        started = now;
        phase = (now % 6283L) / 1000.0;
    }

    /** Adds what is left of the shake to the view. */
    static void apply(ViewportEvent.ComputeCameraAngles event) {
        if (degrees <= 0.0) {
            return;
        }
        double t = (System.nanoTime() - started) / 1.0e9;
        double left = ShakeMath.left(degrees, seconds, t);
        if (left <= 0.0 || PhotoMode.active()) {
            if (t >= seconds) {
                degrees = 0.0;
            }
            return;
        }
        double turn = 2.0 * Math.PI * t;
        event.setYaw((float) (event.getYaw() + left * Math.sin(turn * 17.0 + phase)));
        event.setPitch((float) (event.getPitch() + left * 0.8 * Math.sin(turn * 23.0 + phase * 2.0)));
        event.setRoll((float) (event.getRoll() + left * 0.4 * Math.sin(turn * 9.0 + phase * 3.0)));
    }
}
