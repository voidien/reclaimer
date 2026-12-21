package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class DensityReadoutTest {
    @Test
    void theRatesFollowTheDensityAsTheTickerGivesThem() {
        // Density 0.65, trickle 0.1 a second, scoop 0.1 a block: still 0.065 a second = 3.90 a minute; at 10 b/s 0.65 x (0.1 + 1.0) x 60 = 42.90.
        List<String> lines = DensityReadout.lines(true, "Ice", 0.65, 0.1, 0.1, 1.0, 50.0);
        assertEquals(List.of(
                "Ice cloud, density 0.65 here.",
                "  still: 3.90 a minute; flying at 10 b/s: 42.90 a minute",
                "  a collecting drone here: 3.90 a minute, a 50.00 tank every 12.82 min"), lines);
    }

    @Test
    void aDronesShareAndTankComeFromTheConfig() {
        List<String> lines = DensityReadout.lines(true, "Carbon", 1.0, 0.1, 0.1, 2.0, 30.0);
        assertEquals("  a collecting drone here: 12.00 a minute, a 30.00 tank every 2.50 min", lines.get(2));
    }

    @Test
    void outsideEveryCloudItSaysSo() {
        assertEquals(List.of("No dust cloud here (`dust locate` finds the nearest)."), DensityReadout.lines(false, "", 0.0, 0.1, 0.1, 1.0, 50.0));
    }
}
