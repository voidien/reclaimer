package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class LightningBodyTest {
    @Test
    void aStrikeTakesAQuarterOfAFullStore() {
        assertEquals(75f, Lightning.afterHit(100f, 100f, 0.25f), 1e-4);
        assertEquals(25f, Lightning.afterHit(50f, 100f, 0.25f), 1e-4);
    }

    @Test
    void aStrikeNeverTakesAStoreBelowTheLastTenth() {
        assertEquals(10f, Lightning.afterHit(30f, 100f, 0.25f), 1e-4);
        assertEquals(10f, Lightning.afterHit(10f, 100f, 0.25f), 1e-4);
        assertEquals(4f, Lightning.afterHit(4f, 100f, 0.25f), 1e-4, "a store already below the last tenth keeps what it has");
        assertEquals(10f, Lightning.afterHit(100f, 100f, 1f), 1e-4, "even a strike set to take all of it");
    }

    @Test
    void noShareOrNoStoreTakesNothing() {
        assertEquals(60f, Lightning.afterHit(60f, 100f, 0f), 1e-4);
        assertEquals(0f, Lightning.afterHit(0f, 0f, 0.25f), 1e-4);
        assertEquals(60f, Lightning.afterHit(60f, 100f, Float.NaN), 1e-4);
    }
}
