package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Which status line the flight readout shows ({@link FlightHudLayer#statusKey}). */
class FlightHudStatusTest {
    @Test
    void aBodyRestingInAFieldWithItsDampenerOffIsNotFalling() {
        // powered, thrust, weighed, dampener, tooHeavy, onGround, falling
        assertEquals("falling", FlightHudLayer.statusKey(true, true, true, false, false, false, true), "off the ground in a field with the dampener off it falls");
        assertEquals("dampener_off", FlightHudLayer.statusKey(true, true, true, false, false, true, false),
                "resting on an asteroid with the dampener off it only says the dampener is off");
        assertEquals("too_heavy", FlightHudLayer.statusKey(true, true, true, false, true, true, false), "on the ground and too heavy to lift, it says so");
    }

    @Test
    void theOtherLinesAreAsBefore() {
        assertEquals("thrusters_offline", FlightHudLayer.statusKey(false, true, true, false, false, false, true), "no power comes first");
        assertEquals("too_heavy", FlightHudLayer.statusKey(true, true, true, true, true, false, false));
        assertEquals("falling_fast", FlightHudLayer.statusKey(true, true, true, true, false, false, true));
        assertEquals("hover", FlightHudLayer.statusKey(true, true, true, true, false, false, false));
        assertEquals("hover", FlightHudLayer.statusKey(true, true, true, true, false, true, true), "on the ground it is not falling fast");
        assertEquals("dampener_on", FlightHudLayer.statusKey(true, true, false, true, false, false, false), "no field, dampener on");
        assertEquals("dampener_off", FlightHudLayer.statusKey(true, true, false, false, false, false, true), "no field, dampener off");
    }

    @Test
    void aBodyWithNoThrustSaysSo() {
        // First-hour pass, 2026-11-21: a Drone that swaps its hull for a Mech Torso has no thruster left (they rode the rotor arms), and the
        // readout said "Dampener ON" and 0.0 b/s while W did nothing.
        assertEquals("no_thrusters", FlightHudLayer.statusKey(true, false, false, true, false, false, false), "no thrust in open space");
        assertEquals("no_thrusters", FlightHudLayer.statusKey(true, false, true, true, true, true, false), "no thrust says so before too heavy");
        assertEquals("thrusters_offline", FlightHudLayer.statusKey(false, false, false, true, false, false, false), "no power still comes first");
    }
}
