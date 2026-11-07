package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SystemsBootTest {
    private static final double EPS = 1e-9;

    @Test
    void nothingBootsAtTheFirstLook() {
        assertFalse(SystemsBoot.change(null, Set.of(), "mech", List.of("dust_sensor")).any(), "the body was already there at joining");
    }

    @Test
    void aNewFrameBootsAndWinsOverItsParts() {
        var change = SystemsBoot.change("drone", Set.of(), "mech", List.of("wreck_finder"));
        assertEquals("mech", change.frame());
        assertEquals(null, change.part());
        assertFalse(SystemsBoot.change("mech", Set.of(), "mech", List.of()).any(), "the same frame again is nothing new");
    }

    @Test
    void onlyAPartNotFittedBeforeThisSessionBoots() {
        assertEquals("wreck_finder", SystemsBoot.change("mech", Set.of("dust_sensor"), "mech", List.of("dust_sensor", "wreck_finder")).part());
        assertFalse(SystemsBoot.change("mech", Set.of("dust_sensor"), "mech", List.of("dust_sensor")).any(), "a sensor fitted again comes back quietly");
    }

    @Test
    void theScanLineCrossesTheScreenInTheFirstHalfWhileTheWordsBlink() {
        assertEquals(0.0, SystemsBoot.at(0.0, false, 0).scan(), EPS);
        assertEquals(0.5, SystemsBoot.at(0.25, false, 5).scan(), EPS);
        assertEquals(-1, SystemsBoot.at(0.6, false, 12).scan(), EPS);
        assertEquals(1.0, SystemsBoot.at(0.1, false, 0).text(), EPS);
        assertEquals(0.0, SystemsBoot.at(0.1, false, SystemsBoot.BLINK_HALF).text(), EPS, "off for the blink's second half");
        assertEquals(1.0, SystemsBoot.at(0.6, false, SystemsBoot.BLINK_HALF).text(), EPS, "steady once the line is done");
        assertEquals(0.0, SystemsBoot.at(1.0, false, SystemsBoot.TICKS).text(), EPS, "faded out at the end");
    }

    @Test
    void withFlashingReducedTheWordsOnlyFade() {
        for (int tick = 0; tick <= SystemsBoot.TICKS; tick++) {
            double t = tick / (double) SystemsBoot.TICKS;
            SystemsBoot.Look look = SystemsBoot.at(t, true, tick);
            assertEquals(-1, look.scan(), EPS, "no scan line at " + t);
            double next = SystemsBoot.at(Math.min(1.0, t + 0.05), true, tick + 1).text();
            assertTrue(t < 0.5 ? next >= look.text() : next <= look.text(), "the words rise then fall, never blink, at " + t);
        }
        assertEquals(0.0, SystemsBoot.at(0.0, true, 0).text(), EPS);
        assertEquals(1.0, SystemsBoot.at(0.5, true, 10).text(), EPS);
    }
}
