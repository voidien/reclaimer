package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The words of the outside-push line (n1127a-debug-outside-push). */
class OutsidePushTest {
    @Test
    void aSteadyPushReadsAsSpeedGainedEachSecondAndItsWay() {
        // The storm of finding 69: 0.01 blocks a tick, every tick, toward -x.
        Vec3 step = new Vec3(-0.01, 0, 0);
        String line = OutsidePush.line(step, step.scale(20), step, 3);
        assertTrue(line.startsWith("Pushed from outside the flight step: 0.20 b/s gained in the last step, 4.00 b/s over the last second toward -1.00 0.00 0.00; "
                + "the largest single push in the last 10 s was 0.20 b/s, 3 steps ago"), line);
    }

    @Test
    void noPushSaysNothingChangedTheSpeed() {
        assertEquals("Pushed from outside the flight step: nothing in the last 10 s (no other mod, mixin or packet changed the body's speed between its steps)",
                OutsidePush.line(Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, 0));
    }

    @Test
    void anOldKnockStillShowsAsTheLargestAfterTheSecondHasPassed() {
        String line = OutsidePush.line(Vec3.ZERO, Vec3.ZERO, new Vec3(0, 0.5, 0), 120);
        assertTrue(line.contains("0.00 b/s over the last second; the largest single push in the last 10 s was 10.00 b/s, 120 steps ago"), line);
    }

    @Test
    void aBodyThatDidNotFlyHereSaysWhereToLook() {
        assertTrue(OutsidePush.line(null, null, null, 0).contains("not measured"), OutsidePush.line(null, null, null, 0));
    }
}
