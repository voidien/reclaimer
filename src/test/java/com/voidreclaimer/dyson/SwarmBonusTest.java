package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.energy.EnergyRules;
import com.voidreclaimer.link.SignalMath;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Each satellite past 51 adds a little solar and range, all of it at 500 live (the owner's answers of 2026-12-06, rows
 * n1206d-swarm-past-51 and n1206f-swarm-bonus-numbers: +25% solar and +16,384 blocks at 500, rising evenly from 51).
 */
class SwarmBonusTest {
    private static final float SOLAR_AT_FULL = 0.25f;
    private static final double RANGE_AT_FULL = 16_384.0;
    private static final SignalMath SIGNAL = new SignalMath(1000, 2000, List.of(10.0, 200.0, 3000.0, 40000.0), 0.25, 1.5, 0.1);

    @Test
    void theBonusRisesEvenlyFromFiftyOneToFiveHundred() {
        assertEquals(0f, DysonTiers.swarmBonus(0), 1e-6f);
        assertEquals(0f, DysonTiers.swarmBonus(51), 1e-6f, "tier 2's own 51 give no bonus");
        assertEquals(1f / 449f, DysonTiers.swarmBonus(52), 1e-6f, "the 52nd gives a little");
        assertEquals(224f / 449f, DysonTiers.swarmBonus(275), 1e-6f);
        assertEquals(1f, DysonTiers.swarmBonus(500), 1e-6f);
        assertEquals(1f, DysonTiers.swarmBonus(100_000), 1e-6f, "past 500 adds nothing more");
    }

    /** Live satellites only: a sphere with 500 launched and 300 worn gives the bonus of 200. */
    @Test
    void wornSatellitesGiveNoBonus() {
        DysonSphereData sphere = new DysonSphereData(List.of(new DysonSphereData.Launch(0, 200)), 300, 0, 50, 2000, 2);
        assertEquals(DysonTiers.swarmBonus(200), sphere.swarmBonus(), 1e-6f);
    }

    /** A Solar Core (a quarter more a tier) at tier 2: 1.5 times with 51 live, then +25% of that at 500, and an even share between. */
    @Test
    void aSolarCoreGainsAQuarterMoreAtFiveHundred() {
        float tierTwo = 1f + 0.25f * 2;
        assertEquals(tierTwo, EnergyRules.solarMultiplier(0.25f, 2, DysonTiers.swarmBonus(51) * SOLAR_AT_FULL), 1e-6f);
        assertEquals(tierTwo * (1f + SOLAR_AT_FULL * 224f / 449f), EnergyRules.solarMultiplier(0.25f, 2, DysonTiers.swarmBonus(275) * SOLAR_AT_FULL), 1e-6f);
        assertEquals(tierTwo * 1.25f, EnergyRules.solarMultiplier(0.25f, 2, DysonTiers.swarmBonus(500) * SOLAR_AT_FULL), 1e-6f);
    }

    /** A body whose cores take no Dyson light gains nothing from the swarm, as it gains nothing from the tiers. */
    @Test
    void aBodyWithNoSolarCoreGainsNothing() {
        assertEquals(1f, EnergyRules.solarMultiplier(0f, 4, SOLAR_AT_FULL), 1e-6f);
    }

    /** Relays and seats gain the swarm's blocks on top of the tiers, a station's seat its perk on them too. */
    @Test
    void relaysAndSeatsReachFurtherPastFiftyOne() {
        assertEquals(SIGNAL.relayRange(2), SIGNAL.relayRange(2, DysonTiers.swarmBonus(51) * RANGE_AT_FULL), 1e-9);
        assertEquals(SIGNAL.relayRange(2) + RANGE_AT_FULL * 224.0 / 449.0, SIGNAL.relayRange(2, DysonTiers.swarmBonus(275) * RANGE_AT_FULL), 1e-3);
        assertEquals(SIGNAL.relayRange(2) + RANGE_AT_FULL, SIGNAL.relayRange(2, DysonTiers.swarmBonus(500) * RANGE_AT_FULL), 1e-9);
        assertEquals(SIGNAL.seatRange(2, 0.0) + RANGE_AT_FULL, SIGNAL.seatRange(2, RANGE_AT_FULL, 0.0), 1e-9);
        assertEquals((SIGNAL.seatRange(2, 0.0) + RANGE_AT_FULL) * 1.5, SIGNAL.seatRange(2, RANGE_AT_FULL, 1.0), 1e-9);
    }
}
