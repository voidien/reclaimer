package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class AckHoldQueueTest {
    @Test
    void offSendsAtOnce() {
        AckHoldQueue<Integer> queue = new AckHoldQueue<>(200);
        assertFalse(queue.offer(1));
        assertEquals(0, queue.held());
        assertEquals(List.of(), queue.tick());
    }

    @Test
    void aConfirmationIsHeldUntilTheTicksHavePassed() {
        AckHoldQueue<Integer> queue = new AckHoldQueue<>(200);
        queue.setTicks(40);
        assertTrue(queue.offer(7));
        for (int tick = 1; tick < 40; tick++) {
            assertEquals(List.of(), queue.tick(), "tick " + tick);
        }
        assertEquals(List.of(7), queue.tick());
        assertEquals(0, queue.held());
    }

    @Test
    void theResendsConfirmationJoinsTheWindowAndAllGoInOrder() {
        AckHoldQueue<Integer> queue = new AckHoldQueue<>(200);
        queue.setTicks(40);
        queue.offer(1);
        for (int tick = 1; tick <= 21; tick++) {
            queue.tick();
        }
        // The server's resend, 21 ticks on, is held in the same window, not one of its own.
        assertTrue(queue.offer(2));
        for (int tick = 22; tick < 40; tick++) {
            assertEquals(List.of(), queue.tick(), "tick " + tick);
        }
        assertEquals(List.of(1, 2), queue.tick());
        // The next teleport opens a new window.
        assertTrue(queue.offer(3));
        assertEquals(1, queue.held());
    }

    @Test
    void offSendsEverythingHeld() {
        AckHoldQueue<Integer> queue = new AckHoldQueue<>(200);
        queue.setTicks(40);
        queue.offer(1);
        queue.tick();
        queue.offer(2);
        assertEquals(List.of(1, 2), queue.setTicks(0));
        assertEquals(0, queue.held());
        assertFalse(queue.offer(3));
    }

    @Test
    void theHoldIsKeptToTheCap() {
        AckHoldQueue<Integer> queue = new AckHoldQueue<>(200);
        queue.setTicks(5000);
        assertEquals(200, queue.ticks());
        queue.setTicks(-3);
        assertEquals(0, queue.ticks());
    }
}
