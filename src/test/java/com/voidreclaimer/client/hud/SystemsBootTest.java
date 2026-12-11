package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class SystemsBootTest {
    private static final double EPS = 1e-9;

    private static final java.util.function.Predicate<String> FRAME = entry -> entry.startsWith("frame:");

    @Test
    void nothingBootsAtTheFirstLook() {
        assertEquals(null, SystemsBoot.grown(-1, List.of("frame:mech", "dust_sensor"), FRAME), "the whole log arrives at joining");
    }

    @Test
    void aLogThatDidNotGrowBootsNothing() {
        assertEquals(null, SystemsBoot.grown(2, List.of("frame:mech", "dust_sensor"), FRAME), "a sensor fitted again is not logged again");
        assertEquals(null, SystemsBoot.grown(3, List.of("frame:mech", "dust_sensor"), FRAME), "a log that lost an entry (a gone mod's) grew nothing");
    }

    @Test
    void eachNewEntryBootsOnceAndAFrameWinsOverItsParts() {
        assertEquals("wreck_finder", SystemsBoot.grown(1, List.of("frame:drone", "wreck_finder"), FRAME));
        assertEquals("frame:mech", SystemsBoot.grown(1, List.of("frame:drone", "frame:mech", "wreck_finder"), FRAME), "a new frame brings its parts");
        assertEquals("frame:mech", SystemsBoot.grown(1, List.of("frame:drone", "wreck_finder", "frame:mech"), FRAME));
        assertEquals("ore_prospector", SystemsBoot.grown(1, List.of("frame:drone", "wreck_finder", "ore_prospector"), FRAME), "two sensors: the newest");
    }

    @Test
    void aDockBootsEachTimeButNotAtTheFirstLook() {
        assertTrue(SystemsBoot.docked(false, true), "a dock boots the frame");
        assertFalse(SystemsBoot.docked(null, true), "a player who joins already docked");
        assertFalse(SystemsBoot.docked(true, true), "still docked boots once");
        assertFalse(SystemsBoot.docked(true, false), "an undock boots nothing");
        assertFalse(SystemsBoot.docked(false, false));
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

    /**
     * A cluster switches on as the scan line reaches its top and stays lit while the line runs on, a cluster higher up first; after the
     * sweep, and with flashing reduced, it fades with the words, so it never flashes on its own.
     */
    @Test
    void theClustersLightAsTheScanLineReachesThem() {
        double low = 0.85;
        double high = 0.6;
        assertEquals(0.0, SystemsBoot.clusterLight(SystemsBoot.at(0.1, false, 2), low), EPS, "the line still over it");
        for (int tick = 0; tick < SystemsBoot.TICKS; tick++) {
            double t = tick / (double) SystemsBoot.TICKS;
            SystemsBoot.Look look = SystemsBoot.at(t, false, tick);
            if (look.scan() >= 0) {
                assertTrue(SystemsBoot.clusterLight(look, high) >= SystemsBoot.clusterLight(look, low), "higher lights first at " + t);
                assertEquals(look.scan() >= low ? 1.0 : 0.0, SystemsBoot.clusterLight(look, low), EPS, "on from the line, at " + t);
            } else {
                assertEquals(look.text(), SystemsBoot.clusterLight(look, low), EPS, "fades with the words at " + t);
            }
            SystemsBoot.Look calm = SystemsBoot.at(t, true, tick);
            assertEquals(calm.text(), SystemsBoot.clusterLight(calm, low), EPS, "reduced flashing: with the words at " + t);
        }
        assertEquals(1.0, SystemsBoot.clusterLight(SystemsBoot.at(0.45, false, 9), low), EPS, "lit once the line is past it");
    }
}
