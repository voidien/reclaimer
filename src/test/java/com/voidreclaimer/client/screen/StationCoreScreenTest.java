package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StationCoreScreenTest {
    @Test
    void thePageButtonsTurnOnlyWhereThereIsAPage() {
        assertFalse(StationCoreScreen.canTurn(false, 0, 3, false), "no page before the first");
        assertTrue(StationCoreScreen.canTurn(false, 0, 3, true));
        assertTrue(StationCoreScreen.canTurn(false, 2, 3, false));
        assertFalse(StationCoreScreen.canTurn(false, 2, 3, true), "no page after the last");
    }

    @Test
    void aSpectatorsPageButtonsDrawAsOffForTheServerDropsTheirPresses() {
        assertFalse(StationCoreScreen.canTurn(true, 0, 3, true));
        assertFalse(StationCoreScreen.canTurn(true, 1, 3, false));
    }
}
