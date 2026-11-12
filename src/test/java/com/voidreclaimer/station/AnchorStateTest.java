package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** What a Station Anchor's screen and warnings say, as pure numbers. */
class AnchorStateTest {
    @Test
    void theStateFollowsTheStationTheSwitchAndTheReserve() {
        assertEquals(AnchorRules.NOT_A_STATION, AnchorRules.state(false, true, 500));
        assertEquals(AnchorRules.SWITCHED_OFF, AnchorRules.state(true, false, 500));
        assertEquals(AnchorRules.EMPTY, AnchorRules.state(true, true, 0));
        assertEquals(AnchorRules.HOLDING, AnchorRules.state(true, true, 1));
    }

    @Test
    void thePercentIsNeverZeroWhileSomethingIsLeft() {
        assertEquals(0, AnchorRules.percent(0, 100_000));
        assertEquals(1, AnchorRules.percent(1, 100_000));
        assertEquals(42, AnchorRules.percent(42_999, 100_000));
        assertEquals(100, AnchorRules.percent(100_000, 100_000));
        assertEquals(100, AnchorRules.percent(Integer.MAX_VALUE, Integer.MAX_VALUE));
        assertEquals(0, AnchorRules.percent(5, 0));
    }

    @Test
    void lowIsUnderTheShareAndAShareOfZeroIsNeverLow() {
        assertTrue(AnchorRules.low(24_999, 100_000, 0.25));
        assertFalse(AnchorRules.low(25_000, 100_000, 0.25));
        assertFalse(AnchorRules.low(0, 100_000, 0.0));
    }

    @Test
    void secondsLeftCountsWholeSecondsAndNothingDrainsAFreeHold() {
        assertEquals(500, AnchorRules.secondsLeft(100_000, 10));
        assertEquals(0, AnchorRules.secondsLeft(199, 10));
        assertEquals(-1, AnchorRules.secondsLeft(100_000, 0));
    }

    @Test
    void aMenusNumberSurvivesItsTwoSixteenBitHalves() {
        for (int value : new int[] {0, 1, 32_767, 32_768, 65_535, 65_536, 100_000, 1_000_000, Integer.MAX_VALUE}) {
            assertEquals(value, StationAnchorMenu.join(StationAnchorMenu.low(value), StationAnchorMenu.high(value)), "value " + value);
            // The wire may give the halves back without their sign.
            assertEquals(value, StationAnchorMenu.join(StationAnchorMenu.low(value) & 0xFFFF, StationAnchorMenu.high(value) & 0xFFFF), "value " + value);
        }
    }
}
