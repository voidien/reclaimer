package com.voidreclaimer.client.render.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The time a body's modules move by: they stop where they are without power and go on from there. */
class ModuleClockTest {
    @Test
    void withoutPowerTheModulesStopAndGoOnFromThere() {
        ModuleClock clock = new ModuleClock();
        Object body = new Object();
        assertEquals(100.25, clock.at(body, 100.25, true), 1e-9);
        assertEquals(110.5, clock.at(body, 110.5, true), 1e-9);
        assertEquals(110.5, clock.at(body, 150.0, false), 1e-9, "it went on without power");
        assertEquals(110.5, clock.at(body, 300.0, false), 1e-9, "it went on without power");
        assertEquals(110.5, clock.at(body, 400.0, true), 1e-9, "it jumped as the power came back");
        assertEquals(112.5, clock.at(body, 402.0, true), 1e-9);
    }

    @Test
    void aBodyNeverSeenWithPowerIsAtRestAndTwoBodiesKeepTheirOwnTime() {
        ModuleClock clock = new ModuleClock();
        Object asleep = new Object();
        Object awake = new Object();
        assertTrue(clock.at(asleep, 50.0, false) < 0.0);
        assertEquals(60.0, clock.at(awake, 60.0, true), 1e-9);
        assertTrue(clock.at(asleep, 70.0, false) < 0.0, "another body's time woke it");
        assertEquals(0.0, clock.at(asleep, 80.0, true), 1e-9, "it starts from rest");
    }
}
