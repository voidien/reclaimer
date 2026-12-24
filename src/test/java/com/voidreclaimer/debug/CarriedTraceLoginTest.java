package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When the carried trace starts: an armed guest's login ({@link CarriedTrace#startsAtLogin}), and getting up from a seat ({@link CarriedTrace#startsAtSeat}). */
class CarriedTraceLoginTest {
    @Test
    void onlyAnArmedGuestWithTheRecordSwitchIsTracedFromTheLogin() {
        assertTrue(CarriedTrace.startsAtLogin(true, true), "an armed guest with -D: the trace starts at the login");
        assertFalse(CarriedTrace.startsAtLogin(true, false), "a player with no armed line is not traced from the login");
        assertFalse(CarriedTrace.startsAtLogin(false, true), "without -D nothing is traced");
    }

    @Test
    void whoGetsUpFromASeatAboardIsTracedWhileSwitchedOn() {
        assertTrue(CarriedTrace.startsAtSeat(true, true, false), "up from a seat: the trace starts");
        assertFalse(CarriedTrace.startsAtSeat(true, true, true), "still seated");
        assertFalse(CarriedTrace.startsAtSeat(true, false, false), "never sat: a walk aboard starts nothing");
        assertFalse(CarriedTrace.startsAtSeat(false, true, false), "switched off");
    }
}
