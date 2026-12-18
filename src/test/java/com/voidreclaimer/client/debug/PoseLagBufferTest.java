package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

class PoseLagBufferTest {
    /** A pose the caller changes after handing it in, as Sable's interpolator does with its running pose. */
    private static final class Pose {
        int at;

        Pose(int at) {
            this.at = at;
        }
    }

    private static final UnaryOperator<Pose> COPY = pose -> new Pose(pose.at);

    @Test
    void offPassesThePoseThrough() {
        PoseLagBuffer<String, Pose> lag = new PoseLagBuffer<>(40, COPY);
        Pose pose = new Pose(1);
        assertSame(pose, lag.delayed("deck", pose));
        assertEquals(0, lag.ships());
    }

    @Test
    void aShipTakesThePoseTicksUpdatesBack() {
        PoseLagBuffer<String, Pose> lag = new PoseLagBuffer<>(40, COPY);
        lag.setTicks(3);
        Pose running = new Pose(0);
        for (int tick = 0; tick <= 10; tick++) {
            running.at = tick;
            int expected = Math.max(0, tick - 3);
            assertEquals(expected, lag.delayed("deck", running).at, "tick " + tick);
        }
    }

    @Test
    void aShipSeenForFewerUpdatesGivesItsOldest() {
        PoseLagBuffer<String, Pose> lag = new PoseLagBuffer<>(40, COPY);
        lag.setTicks(20);
        lag.delayed("deck", new Pose(5));
        assertEquals(5, lag.delayed("deck", new Pose(6)).at);
        assertEquals(5, lag.delayed("deck", new Pose(7)).at);
        // Each ship has its own past.
        assertEquals(100, lag.delayed("other", new Pose(100)).at);
    }

    @Test
    void aShipGoneIsDropped() {
        PoseLagBuffer<String, Pose> lag = new PoseLagBuffer<>(40, COPY);
        lag.setTicks(5);
        lag.delayed("deck", new Pose(1));
        lag.delayed("gone", new Pose(2));
        lag.dropUnseen();
        assertEquals(2, lag.ships());
        lag.delayed("deck", new Pose(3));
        lag.dropUnseen();
        assertEquals(1, lag.ships());
        // Back again, it starts from its new pose, not the old one.
        assertEquals(9, lag.delayed("gone", new Pose(9)).at);
    }

    @Test
    void theCapIsHeldAndZeroForgets() {
        PoseLagBuffer<String, Pose> lag = new PoseLagBuffer<>(40, COPY);
        assertEquals(40, lag.setTicks(500));
        assertEquals(0, lag.setTicks(-3));
        lag.setTicks(40);
        for (int tick = 0; tick <= 100; tick++) {
            assertEquals(Math.max(0, tick - 40), lag.delayed("deck", new Pose(tick)).at, "tick " + tick);
        }
        // Shortened, the oldest poses go at once.
        lag.setTicks(2);
        assertEquals(99, lag.delayed("deck", new Pose(101)).at);
        lag.setTicks(0);
        assertEquals(0, lag.ships());
    }
}
