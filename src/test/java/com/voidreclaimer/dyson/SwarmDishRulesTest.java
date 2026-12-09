package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The Swarm Dish's power (the owner's answers of 2026-12-06, row n1206f-swarm-dish-power): 2 FE a tick per light satellite, x1.5 a tier. */
class SwarmDishRulesTest {
    @Test
    void eachTierAboveTheFirstBeamsHalfAsMuchAgain() {
        assertEquals(0.0, SwarmDishRules.perSatellite(0, 2.0), 1e-9, "no tier, no power");
        assertEquals(2.0, SwarmDishRules.perSatellite(1, 2.0), 1e-9);
        assertEquals(3.0, SwarmDishRules.perSatellite(2, 2.0), 1e-9);
        assertEquals(4.5, SwarmDishRules.perSatellite(3, 2.0), 1e-9);
        assertEquals(6.75, SwarmDishRules.perSatellite(4, 2.0), 1e-9);
    }

    /** The design's own sums: 51 at tier 2 give 153 FE a tick, 500 at tier 4 about 3,400. */
    @Test
    void theSwarmsPowerIsEverySatelliteAtItsTiersRate() {
        assertEquals(153, SwarmDishRules.swarmPower(51, 2, 2.0));
        assertEquals(3375, SwarmDishRules.swarmPower(500, 4, 2.0));
        assertEquals(0, SwarmDishRules.swarmPower(0, 4, 2.0));
        assertEquals(Integer.MAX_VALUE, SwarmDishRules.swarmPower(Long.MAX_VALUE, 4, 2.0), "capped at what an int holds");
    }

    @Test
    void theDishesShareItEvenly() {
        assertEquals(153, SwarmDishRules.share(153, 1));
        assertEquals(76, SwarmDishRules.share(153, 2));
        assertEquals(0, SwarmDishRules.share(153, 0), "a dish that is not counted takes nothing");
    }

    @Test
    void theBufferNeverOverfills() {
        assertEquals(150, SwarmDishRules.charge(100, 50, 1000));
        assertEquals(1000, SwarmDishRules.charge(990, 50, 1000));
        assertEquals(100, SwarmDishRules.charge(100, -5, 1000));
    }
}
