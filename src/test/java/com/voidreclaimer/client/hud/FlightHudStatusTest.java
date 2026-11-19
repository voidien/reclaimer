package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Which status line the flight readout shows ({@link FlightHudLayer#statusKey}). */
class FlightHudStatusTest {
    @Test
    void aBodyRestingInAFieldWithItsDampenerOffIsNotFalling() {
        // powered, weighed, dampener, tooHeavy, onGround, falling
        assertEquals("falling", FlightHudLayer.statusKey(true, true, false, false, false, true), "off the ground in a field with the dampener off it falls");
        assertEquals("dampener_off", FlightHudLayer.statusKey(true, true, false, false, true, false),
                "resting on an asteroid with the dampener off it only says the dampener is off");
        assertEquals("too_heavy", FlightHudLayer.statusKey(true, true, false, true, true, false), "on the ground and too heavy to lift, it says so");
    }

    @Test
    void theOtherLinesAreAsBefore() {
        assertEquals("thrusters_offline", FlightHudLayer.statusKey(false, true, false, false, false, true), "no power comes first");
        assertEquals("too_heavy", FlightHudLayer.statusKey(true, true, true, true, false, false));
        assertEquals("falling_fast", FlightHudLayer.statusKey(true, true, true, false, false, true));
        assertEquals("hover", FlightHudLayer.statusKey(true, true, true, false, false, false));
        assertEquals("hover", FlightHudLayer.statusKey(true, true, true, false, true, true), "on the ground it is not falling fast");
        assertEquals("dampener_on", FlightHudLayer.statusKey(true, false, true, false, false, false), "no field, dampener on");
        assertEquals("dampener_off", FlightHudLayer.statusKey(true, false, false, false, false, true), "no field, dampener off");
    }
}
