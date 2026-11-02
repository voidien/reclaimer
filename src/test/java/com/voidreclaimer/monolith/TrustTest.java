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
        assertEquals(3, Trust.houses(0, 3, 8));
        assertEquals(5, Trust.houses(50, 3, 8));
        assertEquals(8, Trust.houses(Trust.MOST, 3, 8));
    }

    @Test
    void wordsRiseEveryQuarterAndStopAtTheLast() {
        assertEquals(0, Trust.word(24));
        assertEquals(1, Trust.word(25));
        assertEquals(3, Trust.word(75));
        assertEquals(3, Trust.word(Trust.MOST));
    }
}
