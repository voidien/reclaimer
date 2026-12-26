package com.voidreclaimer.recycler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RecyclerMotionTest {
    @Test
    void theRollersGatherSpeedAtWorkAndComeToAStop() {
        float speed = 0f;
        for (int tick = 0; tick < 5; tick++) {
            speed = RecyclerMotion.speed(speed, true);
        }
        assertEquals(0.5f, speed, 1e-4f, "after a quarter of a second at work");
        for (int tick = 0; tick < 20; tick++) {
            speed = RecyclerMotion.speed(speed, true);
        }
        assertEquals(1f, speed, "no faster than full speed");
        for (int tick = 0; tick < 11; tick++) {
            speed = RecyclerMotion.speed(speed, false);
        }
        assertEquals(0f, speed, "stopped, it stands still");
        assertEquals(0f, RecyclerMotion.speed(0f, false), "and does not turn backwards");
    }

    @Test
    void theItemGoesDownBetweenTheRollersAndTheNextOneStandsWhole() {
        assertEquals(1f, RecyclerMotion.stands(0, 0, 0.5f, 40), "one that waits stands whole");
        assertEquals(0.5f, RecyclerMotion.stands(20, 20, 0f, 40), 1e-5f);
        assertEquals(0.4875f, RecyclerMotion.stands(20, 21, 0.5f, 40), 1e-5f, "smoothly between two ticks");
        assertEquals(0f, RecyclerMotion.stands(40, 40, 1f, 40));
        assertEquals(0.975f, RecyclerMotion.stands(40, 1, 0f, 40), 1e-5f, "the next item is not drawn with the last one's end");
        assertEquals(0f, RecyclerMotion.stands(40, 40, 0f, 1), "a setting made shorter in the middle of an item");
    }

    @Test
    void itGrindsAtOnceAndThenOnceASecond() {
        assertTrue(RecyclerMotion.grinds(0, -RecyclerMotion.GRIND_TICKS), "it is silent as it starts");
        assertFalse(RecyclerMotion.grinds(119, 100));
        assertTrue(RecyclerMotion.grinds(120, 100));
    }
}
