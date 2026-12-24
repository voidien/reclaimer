package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** What a ship's thruster shows while it fires ({@link EngineLook}). */
class EngineLookTest {
    @Test
    void theShareOfItsForceIsAStep() {
        assertEquals(0, EngineLook.step(0.0));
        assertEquals(0, EngineLook.step(0.005), "a hold's smallest nudge shows nothing");
        assertEquals(0, EngineLook.step(Double.NaN));
        assertEquals(1, EngineLook.step(0.02));
        assertEquals(1, EngineLook.step(0.2));
        assertEquals(3, EngineLook.step(0.5));
        assertEquals(5, EngineLook.step(1.0));
        assertEquals(5, EngineLook.step(3.0), "a fuel worth more than 1 shows full");
    }

    @Test
    void clientsHearAtOnceOfMoreAndLaterOfLess() {
        EngineLook look = new EngineLook();
        assertFalse(look.tell(0, 100));
        assertTrue(look.tell(3, 101));
        assertEquals(3, look.told());
        assertFalse(look.tell(5, 102), "not twice within 3 ticks");
        assertTrue(look.tell(5, 104));
        for (int tick = 105; tick < 110; tick++) {
            assertFalse(look.tell(0, tick), "it stopped only " + (tick - 104) + " ticks ago");
        }
        assertTrue(look.tell(0, 110));
        assertEquals(0, look.told());
    }

    @Test
    void aThrusterThatPulsesIsToldOnce() {
        EngineLook look = new EngineLook();
        int told = 0;
        for (int tick = 0; tick < 200; tick++) {
            told += look.tell(tick % 4 == 0 ? 2 : 0, 1_000 + tick) ? 1 : 0;
        }
        assertEquals(1, told);
        assertEquals(2, look.told());
    }

    @Test
    void thePlumeDiesBeforeTheNozzleCools() {
        EngineLook look = new EngineLook();
        assertFalse(look.seen());
        look.hear(5);
        look.advance(100.0);
        assertEquals(0.0f, look.plume(), "it comes up from nothing");
        look.advance(140.0);
        assertEquals(1.0f, look.plume());
        assertEquals(1.0f, look.heat());
        look.hear(0);
        look.advance(150.0);
        assertEquals(0.0f, look.plume(), "half a second after it stops the plume is gone");
        assertTrue(look.heat() > 0.8f && look.seen(), "and the nozzle still glows: " + look.heat());
        look.advance(240.0);
        assertFalse(look.seen(), "four and a half seconds on it is cold");
    }
}
