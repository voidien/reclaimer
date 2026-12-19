package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class CrashTripwireTest {
    @AfterEach
    void forget() {
        CrashTripwire.clear();
    }

    @Test
    void eachPlaceCountsItsErrorsKeepingTheFirstAndTheLast() {
        assertTrue(CrashTripwire.trip("ShipCrash look", new IllegalStateException("no body"), 100));
        assertFalse(CrashTripwire.trip("ShipCrash look", new NullPointerException(), 140));
        assertTrue(CrashTripwire.trip("CrashFx crash", new IllegalArgumentException("bad pos"), 120));

        var trips = CrashTripwire.trips();
        assertEquals(2, trips.size());
        var look = trips.get(0);
        assertEquals("ShipCrash look", look.where());
        assertEquals(2, look.count());
        assertEquals("IllegalStateException: no body", look.first());
        assertEquals(100, look.firstTick());
        assertEquals("NullPointerException", look.last());
        assertEquals(140, look.lastTick());
        assertEquals(1, trips.get(1).count());
    }

    @Test
    void theReadoutSaysNoneOrNamesEachPlace() {
        assertTrue(CrashTripwire.lines().get(0).startsWith("No errors in crash code"));
        CrashTripwire.trip("ShipCrash look", new IllegalStateException("no body"), 100);
        CrashTripwire.trip("ShipCrash look", new IllegalStateException("again"), 101);
        var lines = CrashTripwire.lines();
        assertEquals(2, lines.size());
        assertTrue(lines.get(0).startsWith("2 errors in crash code, caught, at 1 place"), lines.get(0));
        assertEquals("ShipCrash look: 2x; first at tick 100: IllegalStateException: no body; last at tick 101: IllegalStateException: again", lines.get(1));
    }

    @Test
    void clearingForgetsEveryPlace() {
        CrashTripwire.trip("CrashReport tick", new IllegalStateException(), 5);
        CrashTripwire.clear();
        assertTrue(CrashTripwire.trips().isEmpty());
        assertTrue(CrashTripwire.trip("CrashReport tick", new IllegalStateException(), 6));
    }
}
