package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The two switches of a Fabricator: where it pays from and where it puts its output (pure: no game needed). */
class FabricatorModesTest {
    @Test
    void thePayModesSaySideBySideWhichSideTheyUse() {
        assertTrue(PayFrom.BOTH.usesStorage() && PayFrom.BOTH.usesBody());
        assertTrue(PayFrom.STORAGE.usesStorage() && !PayFrom.STORAGE.usesBody());
        assertFalse(PayFrom.BODY.usesStorage());
        assertTrue(PayFrom.BODY.usesBody());
    }

    @Test
    void aButtonStepsThroughEveryModeAndBack() {
        assertEquals(PayFrom.STORAGE, PayFrom.BOTH.next());
        assertEquals(PayFrom.BODY, PayFrom.STORAGE.next());
        assertEquals(PayFrom.BOTH, PayFrom.BODY.next());
        assertEquals(OutputTo.STORAGE, OutputTo.SLOTS.next());
        assertEquals(OutputTo.SLOTS, OutputTo.STORAGE.next());
    }

    @Test
    void aSavedNameReadsBackAndAnUnknownOneIsTheDefault() {
        for (PayFrom mode : PayFrom.values()) {
            assertEquals(mode, PayFrom.byName(mode.getSerializedName()));
            assertEquals(mode, PayFrom.byIndex(mode.ordinal()));
        }
        for (OutputTo mode : OutputTo.values()) {
            assertEquals(mode, OutputTo.byName(mode.getSerializedName()));
            assertEquals(mode, OutputTo.byIndex(mode.ordinal()));
        }
        assertEquals(PayFrom.BOTH, PayFrom.byName(""));
        assertEquals(PayFrom.BOTH, PayFrom.byName("nonsense"));
        assertEquals(PayFrom.BOTH, PayFrom.byIndex(-1));
        assertEquals(PayFrom.BOTH, PayFrom.byIndex(3));
        assertEquals(OutputTo.SLOTS, OutputTo.byName("nonsense"));
        assertEquals(OutputTo.SLOTS, OutputTo.byIndex(2));
    }
}
