package com.voidreclaimer.client.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SyncLagTest {
    private static final long MS = 1_000_000L;

    @Test
    void offHoldsNothing() {
        SyncLag<String> lag = new SyncLag<>();
        assertFalse(lag.hold(0, "a"));
        assertEquals(0, lag.waiting());
    }

    @Test
    void aSyncWaitsItsDelay() {
        SyncLag<String> lag = new SyncLag<>();
        lag.setMillis(200);
        assertTrue(lag.hold(0, "a"));
        assertEquals(List.of(), lag.due(199 * MS));
        assertEquals(List.of("a"), lag.due(200 * MS));
        assertEquals(List.of(), lag.due(400 * MS));
    }

    @Test
    void syncsKeepTheirOrderWhenTheDelayChanges() {
        SyncLag<String> lag = new SyncLag<>();
        lag.setMillis(500);
        lag.hold(0, "a");
        lag.setMillis(100);
        lag.hold(10 * MS, "b");
        // b's own time has come, but a is older and still waits.
        assertEquals(List.of(), lag.due(200 * MS));
        lag.setMillis(0);
        // Off, yet one sent now would overtake the two that wait: it queues behind them.
        assertTrue(lag.hold(210 * MS, "c"));
        assertEquals(List.of("a", "b", "c"), lag.due(500 * MS));
        assertFalse(lag.hold(510 * MS, "d"));
    }

    @Test
    void clearingDropsWhatWaits() {
        SyncLag<String> lag = new SyncLag<>();
        lag.setMillis(100);
        lag.hold(0, "a");
        lag.clear();
        assertEquals(List.of(), lag.due(1000 * MS));
        assertEquals(100, lag.millis());
    }
}
