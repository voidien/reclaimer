package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A body's pose and animations go on after a change of dimension, which starts its wearer's age again under the same id. */
class WearerClockTest {
    private final WearerClock clock = new WearerClock();

    @Test
    void aWearerNobodySawBeforeRunsOnItsAge() {
        Object wearer = new Object();
        assertEquals(40, clock.at(wearer, 7, 40));
        assertEquals(41, clock.at(wearer, 7, 41));
        assertEquals(3, clock.at(new Object(), 8, 3), "another id has a clock of its own");
    }

    @Test
    void theEntityThatTakesAnIdOverGoesOnFromTheOldAge() {
        clock.at(new Object(), 7, 5000);
        Object arrived = new Object();
        assertEquals(5000, clock.at(arrived, 7, 0), "just arrived");
        assertEquals(5005, clock.at(arrived, 7, 5), "five ticks on: a pose held for four is let go");
    }

    @Test
    void twoEntitiesWithOneIdDoNotPushEachOthersTimeOn() {
        Object old = new Object();
        Object young = new Object();
        clock.at(old, 7, 100);
        clock.at(young, 7, 10);
        for (int tick = 1; tick <= 20; tick++) {
            assertEquals(100 + tick, clock.at(old, 7, 100 + tick));
            assertEquals(100 + tick, clock.at(young, 7, 10 + tick));
        }
    }
}
