package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.ship.ClosingWarning;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClosingToldTest {
    @Test
    void nothingAheadIsNoneAndIsNotToldTwice() {
        assertEquals(ClosingTold.NONE, ClosingTold.of(Double.NaN, true));
        assertFalse(ClosingTold.NONE.tellsAfter(ClosingTold.NONE));
    }

    @Test
    void comingIntoTheLookAndLeavingItAreTold() {
        assertTrue(ClosingTold.of(8.0, false).tellsAfter(ClosingTold.NONE));
        assertTrue(ClosingTold.NONE.tellsAfter(ClosingTold.of(8.0, false)));
    }

    @Test
    void overThreeSecondsOnlyAChangeOfBreakingIsTold() {
        assertFalse(ClosingTold.of(7.2, true).tellsAfter(ClosingTold.of(8.4, true)));
        assertTrue(ClosingTold.of(7.2, true).tellsAfter(ClosingTold.of(7.4, false)));
    }

    @Test
    void underThreeSecondsEachWholeSecondIsTold() {
        assertTrue(ClosingTold.of(2.9, true).tellsAfter(ClosingTold.of(3.4, true)));
        assertFalse(ClosingTold.of(2.4, true).tellsAfter(ClosingTold.of(2.9, true)));
        assertTrue(ClosingTold.of(1.9, true).tellsAfter(ClosingTold.of(2.1, true)));
        assertEquals(1, ClosingTold.of(0.2, true).seconds());
    }

    @Test
    void theHelmsTableNamesEveryValueAndWhetherItBreaks() {
        Map<String, Object> table = ClosingTold.table(new ClosingWarning.Closing(1.5, 40.0, 12.0, "minecraft:glass"));
        assertEquals(1.5, table.get("timeToImpact"));
        assertEquals(40.0, table.get("closing"));
        assertEquals(12.0, table.get("breakSpeed"));
        assertEquals(true, table.get("willBreak"));
        assertEquals("minecraft:glass", table.get("block"));
        assertEquals(false, ClosingTold.table(new ClosingWarning.Closing(1.5, 10.0, 12.0, "minecraft:stone")).get("willBreak"));
    }
}
