package com.voidreclaimer.client.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.CrashShake;
import org.junit.jupiter.api.Test;

class ShakeMathTest {
    @Test
    void aHitAtTheSafeSpeedDoesNotShakeAndOneAt150ShakesHardest() {
        assertEquals(0.0, ShakeMath.severity(CrashShake.g(5)), 1e-9);
        assertEquals(0.0, ShakeMath.severity(CrashShake.g(2)), 1e-9);
        assertEquals(1.0, ShakeMath.severity(CrashShake.g(150)), 1e-9);
        assertEquals(1.0, ShakeMath.severity(CrashShake.g(400)), 1e-9);
        assertEquals(0.5, ShakeMath.severity(CrashShake.g(77.5)), 1e-9);
    }

    @Test
    void theServerToldGIsTheSpeedLostInOneTick() {
        assertEquals(62.5, CrashShake.g(5), 1e-9);
    }

    @Test
    void harderHitsShakeFurtherAndLongerAndStrengthScalesIt() {
        assertEquals(0.4, ShakeMath.degrees(0, 1), 1e-9);
        assertEquals(3.0, ShakeMath.degrees(1, 1), 1e-9);
        assertEquals(1.5, ShakeMath.degrees(1, 0.5), 1e-9);
        assertEquals(0.0, ShakeMath.degrees(1, 0), 1e-9);
        assertTrue(ShakeMath.seconds(1) > ShakeMath.seconds(0));
        assertEquals(1.2, ShakeMath.seconds(1), 1e-9);
    }

    @Test
    void theShakeRisesFastFallsSlowlyAndEnds() {
        assertEquals(0.0, ShakeMath.envelope(0), 1e-9);
        assertEquals(1.0, ShakeMath.envelope(ShakeMath.RISE), 1e-9);
        assertEquals(0.5, ShakeMath.envelope(ShakeMath.RISE / 2), 1e-9);
        assertTrue(ShakeMath.envelope(0.5) < ShakeMath.envelope(0.3));
        assertEquals(0.25, ShakeMath.envelope(ShakeMath.RISE + (1.0 - ShakeMath.RISE) / 2), 1e-9, "halfway down the fall, eased: a quarter");
        assertEquals(0.0, ShakeMath.envelope(1.0), 1e-9);
        assertEquals(0.0, ShakeMath.left(3.0, 1.2, 1.3), 1e-9);
        assertEquals(3.0, ShakeMath.left(3.0, 1.0, ShakeMath.RISE), 1e-9);
    }
}
