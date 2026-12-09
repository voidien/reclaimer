package com.voidreclaimer.shield;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** {@link PylonSwarm} (swarm-shield-power): the swarm carries up to a quarter of a pylon's stress, by the Forge Energy it is fed. */
class PylonSwarmTest {
    @Test
    void noEnergyCarriesNothing() {
        assertEquals(0.0, PylonSwarm.carried(0, 256, 0.25));
        assertEquals(0.0, PylonSwarm.carried(-5, 256, 0.25));
        assertEquals(0.0, PylonSwarm.carried(100, 0, 0.25), "a full need of 0 carries nothing, not everything");
        assertEquals(0.0, PylonSwarm.carried(100, 256, 0.0));
        assertEquals(512.0, PylonSwarm.stress(512, 0.0));
    }

    @Test
    void theShareRisesWithTheEnergyToItsMostAndNoFurther() {
        assertEquals(0.125, PylonSwarm.carried(128, 256, 0.25), 1e-12, "half the energy, half the quarter");
        assertEquals(0.25, PylonSwarm.carried(256, 256, 0.25), 1e-12);
        assertEquals(0.25, PylonSwarm.carried(10_000, 256, 0.25), 1e-12, "more energy carries no more than the quarter");
        assertEquals(384.0, PylonSwarm.stress(512, PylonSwarm.carried(10_000, 256, 0.25)), 1e-9, "never below three quarters of 512");
        for (int fe = 0; fe <= 600; fe += 7) {
            double stress = PylonSwarm.stress(512, PylonSwarm.carried(fe, 256, 0.25));
            assertTrue(stress >= 512 * 0.75 - 1e-9 && stress <= 512, fe + " FE a tick: " + stress);
        }
    }

    @Test
    void aShareSetPastOneCarriesAtMostAll() {
        assertEquals(1.0, PylonSwarm.carried(256, 256, 3.0), 1e-12);
        assertEquals(0.0, PylonSwarm.stress(512, 1.0));
        assertEquals(512.0, PylonSwarm.stress(512, -1.0));
    }
}
