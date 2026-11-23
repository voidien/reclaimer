package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The roll readout's sums (idea n1120z-roll-readout): a rate from a tick's turn, the fastest of the last five seconds, the short way round. */
class RollReadoutTest {
    @Test
    void nineDegreesATickReadsAsAHundredAndEightyASecond() {
        RollReadout readout = new RollReadout();
        for (int tick = 0; tick <= 4; tick++) {
            readout.tick(tick * 9f);
        }
        assertEquals(36f, readout.roll(), 1e-4f);
        assertEquals(180f, readout.perSecond(), 1e-3f);
        assertEquals(180f, readout.fastestPerSecond(), 1e-3f);
    }

    @Test
    void aRollToTheLeftReadsNegativeAndItsFastestDoesNot() {
        RollReadout readout = new RollReadout();
        readout.tick(0f);
        readout.tick(-13.5f);
        assertEquals(-270f, readout.perSecond(), 1e-3f);
        assertEquals(270f, readout.fastestPerSecond(), 1e-3f);
    }

    @Test
    void theFirstTickOnThrustersTurnsNothing() {
        RollReadout readout = new RollReadout();
        readout.tick(120f);
        assertEquals(0f, readout.perSecond(), 0f, "a take-off with a roll already on is not a turn");
        assertEquals(0f, readout.fastestPerSecond(), 0f);
    }

    @Test
    void aRollPastHalfRoundGoesTheShortWay() {
        RollReadout readout = new RollReadout();
        readout.tick(175f);
        readout.tick(-176f);
        assertEquals(180f, readout.perSecond(), 1e-2f, "175 to -176 is 9 degrees on, not 351 back");
    }

    @Test
    void theFastestRateIsKeptForFiveSecondsAndThenForgotten() {
        RollReadout readout = new RollReadout();
        readout.tick(0f);
        readout.tick(9f);
        for (int tick = 0; tick < RollReadout.WINDOW - 1; tick++) {
            readout.tick(9f);
        }
        assertEquals(0f, readout.perSecond(), 0f);
        assertEquals(180f, readout.fastestPerSecond(), 1e-3f, "99 still ticks later the turn is in the window");
        readout.tick(9f);
        assertEquals(0f, readout.fastestPerSecond(), 0f, "100 still ticks later it has left");
    }

    @Test
    void offThrustersTheReadoutIsLetGo() {
        RollReadout readout = new RollReadout();
        readout.tick(0f);
        readout.tick(9f);
        assertTrue(readout.flying());
        readout.stop();
        assertFalse(readout.flying());
        assertEquals("Client: body roll: none, thrusters off", readout.line());
        readout.tick(40f);
        assertEquals(0f, readout.fastestPerSecond(), 0f, "the turn before the landing is gone, and the take-off's roll is no turn");
    }

    @Test
    void theLineGivesTheRollItsRateAndTheFastest() {
        RollReadout readout = new RollReadout();
        readout.tick(0f);
        readout.tick(13.5f);
        readout.tick(22.5f);
        assertEquals("Client: body roll 22.5 degrees, turning 180.0 a second, fastest 270.0 a second in the last 5 s", readout.line());
    }
}
