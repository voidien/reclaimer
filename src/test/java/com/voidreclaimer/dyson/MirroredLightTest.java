package com.voidreclaimer.dyson;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Mirrored light on Ruined Earth (row n1206f-swarm-earth-speed): up to +50% at 500 light satellites, rising evenly from none. */
class MirroredLightTest {
    @Test
    void itRisesEvenlyToHalfAgainAtAFullSwarm() {
        assertEquals(1.0, MirroredLight.factor(0, 0.5), 1e-9);
        assertEquals(1.25, MirroredLight.factor(250, 0.5), 1e-9);
        assertEquals(1.5, MirroredLight.factor(500, 0.5), 1e-9);
        assertEquals(1.5, MirroredLight.factor(10_000, 0.5), 1e-9, "past a full swarm adds nothing more");
        assertEquals(1.0, MirroredLight.factor(-5, 0.5), 1e-9);
        assertEquals(1.0, MirroredLight.factor(500, -1.0), 1e-9, "a bonus below none is none");
    }
}
