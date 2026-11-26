package com.voidreclaimer.client.hold;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** "Boxed in: mine the rock overhead" ({@link BoxedIn}): only a flying body pressing thrust against rock is watched, and it is told after three seconds of not moving. */
class BoxedInTest {
    private static final Vec3 SPOT = new Vec3(10.5, 80.0, -3.5);

    @Test
    void onlyAFlyingBodyPressingThrustAgainstRockIsWatched() {
        assertTrue(BoxedIn.watching(true, true, true));
        assertFalse(BoxedIn.watching(false, true, true), "held, switched off or riding: other words");
        assertFalse(BoxedIn.watching(true, false, true), "no thrust key down: it is simply drifting");
        assertFalse(BoxedIn.watching(true, true, false), "open space round it: nothing is boxing it in");
    }

    @Test
    void itIsToldAfterThreeSecondsStillAndAgainEveryTwoThirdsOfOne() {
        HeldStuck.Watch watch = null;
        int saidAt = -1;
        int times = 0;
        for (int tick = 0; tick <= HeldStuck.AFTER + 2 * HeldStuck.AGAIN; tick++) {
            watch = HeldStuck.step(watch, true, SPOT);
            if (HeldStuck.says(watch)) {
                times++;
                if (saidAt < 0) {
                    saidAt = tick;
                }
            }
        }
        assertTrue(saidAt == HeldStuck.AFTER, "first at three seconds, not " + saidAt);
        assertTrue(times == 3, "three showings in 3 s + 2 repeats, not " + times);
    }

    @Test
    void aBodyThatMovesIsNeverTold() {
        HeldStuck.Watch watch = null;
        Vec3 feet = SPOT;
        for (int i = 0; i < 400; i++) {
            feet = feet.add(0, 0.06, 0);
            watch = HeldStuck.step(watch, true, feet);
            assertFalse(HeldStuck.says(watch), "tick " + i);
        }
    }
}
