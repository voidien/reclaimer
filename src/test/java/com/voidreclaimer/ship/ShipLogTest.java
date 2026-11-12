package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ShipLogTest {
    private static final UUID SHIP = UUID.fromString("1a2b3c4d-0000-4000-8000-000000000001");

    /** The words tools and people grep for: "[ships]" and "in game tick", as the failure line says it. */
    @Test
    void anAddedShipIsNamedWithItsLevelAndTick() {
        assertEquals("[ships] ship 1a2b3c4d added to void_reclaimer:deep_space in game tick 4812",
                ShipLog.added(SHIP, "void_reclaimer:deep_space", 4812L));
    }

    @Test
    void aShipThatLeavesSaysWhetherItIsStillInTheSave() {
        assertEquals("[ships] ship 1a2b3c4d unloaded from void_reclaimer:deep_space in game tick 9",
                ShipLog.removed(SHIP, "void_reclaimer:deep_space", 9L, true));
        assertEquals("[ships] ship 1a2b3c4d removed from void_reclaimer:ruined_earth in game tick 10",
                ShipLog.removed(SHIP, "void_reclaimer:ruined_earth", 10L, false));
    }
}
