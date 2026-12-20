package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The server's carried trace starting at an armed guest's login ({@link CarriedTrace#startsAtLogin}, trace-from-login). */
class CarriedTraceLoginTest {
    @Test
    void onlyAnArmedGuestWithTheRecordSwitchIsTracedFromTheLogin() {
        assertTrue(CarriedTrace.startsAtLogin(true, true), "an armed guest with -D: the trace starts at the login");
        assertFalse(CarriedTrace.startsAtLogin(true, false), "a player with no armed line is not traced from the login");
        assertFalse(CarriedTrace.startsAtLogin(false, true), "without -D nothing is traced");
    }
}
