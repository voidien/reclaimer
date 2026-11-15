package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.station.AnchorRules;
import com.voidreclaimer.station.StationAnchorMenu;
import org.junit.jupiter.api.Test;

class StationAnchorScreenTest {
    @Test
    void anAmountUnderAMillionStaysWholeWithItsSeparators() {
        assertEquals("0", StationAnchorScreen.compact(0));
        assertEquals("100,000", StationAnchorScreen.compact(100_000));
        assertEquals("999,999", StationAnchorScreen.compact(999_999));
    }

    @Test
    void millionsGetOneDecimalUnderAHundredAndNoneOver() {
        assertEquals("1.0M", StationAnchorScreen.compact(1_000_000));
        assertEquals("98.8M", StationAnchorScreen.compact(98_765_432));
        assertEquals("99.9M", StationAnchorScreen.compact(99_940_000));
        assertEquals("100M", StationAnchorScreen.compact(100_000_000));
        assertEquals("2,147M", StationAnchorScreen.compact(Integer.MAX_VALUE));
    }

    @Test
    void anAmountJustUnderAHundredMillionRoundsUpToAHundredAndNotToOneHundredPointZero() {
        assertEquals("100M", StationAnchorScreen.compact(99_999_999));
        assertEquals("100M", StationAnchorScreen.compact(99_960_000));
    }

    @Test
    void theGroupedFormIsTheSameInEveryLocale() {
        assertEquals("98,765,432", StationAnchorScreen.grouped(98_765_432));
    }

    @Test
    void theBarTurnsAmberUnderTheShareTheServerWarnsAt() {
        assertEquals(Kit.CAUTION, StationAnchorScreen.colour(AnchorRules.HOLDING, 240, 1000, 0.25), "under a quarter, at the default share");
        assertEquals(Kit.OK, StationAnchorScreen.colour(AnchorRules.HOLDING, 240, 1000, 0.1), "a world whose config warns at a tenth is not low at 24%");
        assertEquals(Kit.CAUTION, StationAnchorScreen.colour(AnchorRules.HOLDING, 400, 1000, 0.5), "a world whose config warns at half is low at 40%");
        assertEquals(Kit.OK, StationAnchorScreen.colour(AnchorRules.HOLDING, 1, 1000, 0.0), "0 never warns, so the bar is never amber");
        assertEquals(Kit.CRITICAL, StationAnchorScreen.colour(AnchorRules.EMPTY, 0, 1000, 0.25));
    }

    @Test
    void theShareTravelsInWholeThousandths() {
        assertEquals(250, StationAnchorMenu.thousandths(0.25));
        assertEquals(0, StationAnchorMenu.thousandths(0.0));
        assertEquals(1000, StationAnchorMenu.thousandths(1.0));
        assertEquals(2, StationAnchorMenu.thousandths(0.0016), "rounded, not cut");
        assertEquals(1000, StationAnchorMenu.thousandths(2.0), "held to 1");
    }
}
