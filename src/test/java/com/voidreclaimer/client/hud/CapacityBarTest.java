package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The capacity bar in the experience bar's slot (docs/design/ui.md, the UI redo's step 16): how far it fills, and red from 90%. */
class CapacityBarTest {
    @Test
    void itFillsWithTheShareOfOpenSlotsInUse() {
        assertEquals(0, CapacityBar.filled(0, 36), "empty: unlit");
        assertEquals(CapacityBar.WIDTH, CapacityBar.filled(36, 36), "full: all of it");
        assertEquals(CapacityBar.WIDTH / 2, CapacityBar.filled(18, 36));
        assertEquals(1, CapacityBar.filled(1, 1000), "one slot in use always shows");
        assertEquals(CapacityBar.WIDTH - 1, CapacityBar.filled(999, 1000), "only full fills it all");
        assertEquals(0, CapacityBar.filled(3, 0), "no open slots: unlit");
        assertEquals(CapacityBar.WIDTH, CapacityBar.filled(1, 1), "a drone's one slot, in use");
        for (int open = 1; open <= 36; open++) {
            int last = -1;
            for (int used = 0; used <= open; used++) {
                int lit = CapacityBar.filled(used, open);
                assertTrue(lit > last, "more slots in use light more at " + used + " of " + open);
                last = lit;
            }
        }
    }

    @Test
    void itTurnsRedFromNinetyPercent() {
        assertFalse(CapacityBar.red(32, 36), "89%");
        assertTrue(CapacityBar.red(33, 36), "92%");
        assertTrue(CapacityBar.red(9, 10), "90% exactly");
        assertFalse(CapacityBar.red(8, 9), "the hotbar alone, one free");
        assertTrue(CapacityBar.red(9, 9));
        assertFalse(CapacityBar.red(0, 0), "no open slots");
    }
}
