package com.voidreclaimer.machine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SolarWingRulesTest {
    /** Folded, the sheets stay in the root's own block; out, they end a sixteenth before the last block does; the end moves evenly between. */
    @Test
    void theSheetsFillTheirBlocksAndNoMore() {
        assertTrue(SolarWingRules.reach(0) < 1, "folded, it reaches " + SolarWingRules.reach(0));
        assertEquals(SolarWingRules.LENGTH + 1 - 1 / 16.0, SolarWingRules.reach(1), 1e-9);
        assertEquals((SolarWingRules.reach(0) + SolarWingRules.reach(1)) / 2, SolarWingRules.reach(0.5), 1e-9);
        assertTrue(SolarWingRules.SHEET < 1, "a sheet stands higher than a block");
    }
}
