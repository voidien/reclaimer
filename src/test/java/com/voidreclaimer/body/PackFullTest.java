package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** When "PACK FULL" is looked for: once every three seconds, so the action bar's line (it keeps one for three seconds) never has a gap or a flood. */
class PackFullTest {
    @Test
    void itLooksOnceEveryThreeSeconds() {
        assertEquals(60, PackFull.EVERY, "three seconds of ticks, as long as the action bar keeps a line");
        int looks = 0;
        for (int tick = 0; tick < 6000; tick++) {
            if (PackFull.looks(tick)) {
                looks++;
            }
        }
        assertEquals(100, looks, "100 looks in 5 minutes");
        assertTrue(PackFull.looks(0) && PackFull.looks(60) && PackFull.looks(120));
        assertFalse(PackFull.looks(1) || PackFull.looks(59) || PackFull.looks(61));
    }
}
