package com.voidreclaimer.monolith;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TrustTest {
    @Test
    void itRisesWithSectorsHealedAndDaysStanding() {
        assertEquals(0, Trust.of(0, 0L, 5.0, 1.0));
        assertEquals(25, Trust.of(5, 0L, 5.0, 1.0));
        assertEquals(35, Trust.of(5, 10L, 5.0, 1.0));
    }

    @Test
    void itStopsAtTheTop() {
        assertEquals(Trust.MOST, Trust.of(16, 1000L, 5.0, 1.0));
    }

    @Test
    void housesRunFromThreeToEight() {
        assertEquals(3, Trust.scale(0, 3, 8));
        assertEquals(5, Trust.scale(50, 3, 8));
        assertEquals(8, Trust.scale(Trust.MOST, 3, 8));
    }

    @Test
    void wordsRiseEveryQuarterAndStopAtTheLast() {
        assertEquals(0, Trust.word(24));
        assertEquals(1, Trust.word(25));
        assertEquals(3, Trust.word(75));
        assertEquals(3, Trust.word(Trust.MOST));
    }

    @Test
    void theDaysForATrustAreTheFewestThatReachIt() {
        // Five a sector, one every two days.
        assertEquals(0L, Trust.daysFor(5, 1, 5.0, 0.5));
        assertEquals(0L, Trust.daysFor(3, 1, 5.0, 0.5));
        assertEquals(2L, Trust.daysFor(6, 1, 5.0, 0.5));
        assertEquals(190L, Trust.daysFor(100, 1, 5.0, 0.5));
        assertEquals(190L, Trust.daysFor(250, 1, 5.0, 0.5));
        for (int trust = 0; trust <= Trust.MOST; trust++) {
            long days = Trust.daysFor(trust, 3, 5.0, 0.3);
            assertEquals(true, Trust.of(3, days, 5.0, 0.3) >= trust);
            assertEquals(true, days == 0L || Trust.of(3, days - 1L, 5.0, 0.3) < trust);
        }
    }

    @Test
    void noDaysReachATrustWhenADayGivesNothing() {
        assertEquals(-1L, Trust.daysFor(50, 2, 5.0, 0.0));
        assertEquals(0L, Trust.daysFor(10, 2, 5.0, 0.0));
    }
}
