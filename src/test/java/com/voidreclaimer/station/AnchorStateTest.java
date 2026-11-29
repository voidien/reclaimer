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
    void anAnchorBuiltIntoAVesselThatIsNotItsStationSaysSoAndTheOtherNumbersKeepTheirMeaning() {
        // n1118g-anchor-not-station: aboard and not a station is its own state, appended after the four others.
        assertEquals(AnchorRules.NOT_ITS_STATION, AnchorRules.state(true, false, true, 500));
        assertEquals(AnchorRules.NOT_ITS_STATION, AnchorRules.state(true, false, false, 0));
        assertEquals(AnchorRules.NOT_A_STATION, AnchorRules.state(false, false, true, 500), "in the world as plain blocks it is not a station yet");
        assertEquals(AnchorRules.HOLDING, AnchorRules.state(true, true, true, 1), "an Anchor that is its station reads as it did");
        assertEquals(AnchorRules.SWITCHED_OFF, AnchorRules.state(true, true, false, 500));
        assertEquals(AnchorRules.EMPTY, AnchorRules.state(true, true, true, 0));
        assertEquals(new int[] {0, 1, 2, 3, 4}.length, java.util.Set.of(AnchorRules.NOT_A_STATION, AnchorRules.HOLDING, AnchorRules.SWITCHED_OFF,
                AnchorRules.EMPTY, AnchorRules.NOT_ITS_STATION).size());
        assertEquals(0, AnchorRules.NOT_A_STATION);
        assertEquals(1, AnchorRules.HOLDING);
        assertEquals(2, AnchorRules.SWITCHED_OFF);
        assertEquals(3, AnchorRules.EMPTY);
        assertEquals(4, AnchorRules.NOT_ITS_STATION);
    }

    @Test
    void usingAnAnchorSaysWhichOfThreeThingsItIs() {
        assertEquals("message.void_reclaimer.station_anchor.status_not_its_station", AnchorRules.statusKey(AnchorRules.NOT_ITS_STATION));
        assertEquals("message.void_reclaimer.station_anchor.status_unassembled", AnchorRules.statusKey(AnchorRules.NOT_A_STATION));
        for (int state : new int[] {AnchorRules.HOLDING, AnchorRules.SWITCHED_OFF, AnchorRules.EMPTY}) {
            assertEquals("message.void_reclaimer.station_anchor.status_assembled", AnchorRules.statusKey(state), "a station reads as assembled in state " + state);
        }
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
    void theTimeLeftCountsWhatHoldingHasCostBeyondTheUpkeep() {
        // A black hole's pull costing 990 FE a tick on top of an upkeep of 10: 100,000 FE lasts 5 seconds, not the upkeep's 500.
        assertEquals(5, AnchorRules.secondsLeft(100_000, 10, 990.0));
        assertEquals(500, AnchorRules.secondsLeft(100_000, 10, 0.0));
        // Stops alone drain a reserve whose upkeep is nothing; a fraction of a unit a tick counts.
        assertEquals(1000, AnchorRules.secondsLeft(10_000, 0, 0.5));
        assertEquals(-1, AnchorRules.secondsLeft(100_000, 0, 0.0));
        // A cost that came out below nothing is no gain.
        assertEquals(500, AnchorRules.secondsLeft(100_000, 10, -50.0));
        assertEquals(0, AnchorRules.secondsLeft(-5, 10, 990.0));
        assertEquals(Integer.MAX_VALUE, AnchorRules.secondsLeft(Integer.MAX_VALUE, 0, 1.0e-9));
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
