package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class DelayRingTest {
    @Test
    void nothingComesBackUntilTheDelayHasPassed() {
        DelayRing<Integer> ring = new DelayRing<>(3);
        assertNull(ring.push(1));
        assertNull(ring.push(2));
        assertNull(ring.push(3));
        assertEquals(1, ring.push(4));
    }

    @Test
    void eachPushGivesBackTheOneFromDelayPushesAgoRoundAndRound() {
        DelayRing<Integer> ring = new DelayRing<>(40);
        for (int tick = 0; tick < 200; tick++) {
            Integer back = ring.push(tick);
            if (tick < 40) {
                assertNull(back, "tick " + tick);
            } else {
                assertEquals(tick - 40, back, "tick " + tick);
            }
        }
    }

    @Test
    void aDelayOfOneGivesBackTheLastPush() {
        DelayRing<String> ring = new DelayRing<>(1);
        assertNull(ring.push("a"));
        assertEquals("a", ring.push("b"));
        assertEquals("b", ring.push("c"));
    }

    @Test
    void aDelayUnderOneIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new DelayRing<>(0));
    }
}
