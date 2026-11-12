package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
