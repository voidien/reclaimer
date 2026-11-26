package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A give-only slot is a locked one that still holds items ({@link InventoryLock#giveOnly}). */
class InventoryLockGiveOnlyTest {
    @Test
    void onlyALockedSlotWithItemsIsGiveOnly() {
        assertTrue(InventoryLock.giveOnly(true, true), "locked, with a stack: it can only be emptied");
        assertFalse(InventoryLock.giveOnly(true, false), "locked and empty: the plain locked slot, with its own tooltip");
        assertFalse(InventoryLock.giveOnly(false, true), "an open slot takes items as usual");
        assertFalse(InventoryLock.giveOnly(false, false));
    }
}
