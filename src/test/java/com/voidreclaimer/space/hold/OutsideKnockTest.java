package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a held body's frame takes as a knock from outside ({@link Holds#knocked}), and what it leaves as vanilla's own rounding. */
class OutsideKnockTest {
    /** Vanilla zeroes each axis of a speed under 0.003 a tick: on all three at once that is about 0.0052, still rounding (L35). */
    @Test
    void vanillasZeroingOnAllThreeAxesIsNoKnock() {
        assertFalse(Holds.knocked(new Vec3(0.00299, -0.00299, 0.00299)));
        assertFalse(Holds.knocked(new Vec3(-0.00299, 0.0, 0.0)));
    }

    @Test
    void aRealPushIsAKnock() {
        assertTrue(Holds.knocked(new Vec3(0.01, 0.0, 0.0)));
        assertTrue(Holds.knocked(new Vec3(0.0, -0.05, 0.02)));
    }
}
