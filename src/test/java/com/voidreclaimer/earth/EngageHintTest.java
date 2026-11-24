package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Who is shown "Hold Space to engage your thrusters" as it arrives over Earth (row n1123m-arrival-names-space). */
class EngageHintTest {
    @Test
    void aWalkingBodyIsToldAsItArrivesUnlessAModuleLandsIt() {
        assertTrue(EngageHint.onArrival(true, false), "a body that walks until it engages was not told");
        assertFalse(EngageHint.onArrival(false, false), "a body that always flies was told");
        assertFalse(EngageHint.onArrival(true, true), "a body with a Landing Module was told");
    }
}
