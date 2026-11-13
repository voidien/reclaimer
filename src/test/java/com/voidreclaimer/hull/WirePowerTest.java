package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class WirePowerTest {
    private static final int RATE = 500;

    @Test
    void aPlateHandsOnHalfTheDifferenceDownhillOnly() {
        assertEquals(500, WirePower.share(1200, 200, 1800, 10_000), "half of 1000");
        assertEquals(0, WirePower.share(200, 1200, 800, RATE), "never uphill");
        assertEquals(0, WirePower.share(300, 300, 1700, RATE), "an even pair trades nothing");
        assertEquals(0, WirePower.share(301, 300, 1700, RATE), "a difference of one is left alone, so a pair does not trade a point back and forth");
    }

    @Test
    void whatItHandsOnIsHeldByTheRateAndTheRoom() {
        assertEquals(RATE, WirePower.share(2000, 0, 2000, RATE), "at most the rate a step");
        assertEquals(40, WirePower.share(2000, 0, 40, RATE), "at most what the next has room for");
    }

    @Test
    void aNeighbourThatTakesPowerIsOfferedAllItHasUpToTheRate() {
        assertEquals(30, WirePower.offer(30, RATE));
        assertEquals(RATE, WirePower.offer(2000, RATE));
        assertEquals(0, WirePower.offer(0, RATE));
        assertEquals(0, WirePower.offer(-5, RATE), "never a negative offer");
    }

    @Test
    void aRunOfPlatesEvensOutFromTheEndItIsFedAt() {
        int[] run = new int[6];
        for (int step = 0; step < 200; step++) {
            run[0] = Math.min(2000, run[0] + 2000);
            for (int i = 0; i < run.length - 1; i++) {
                int moved = WirePower.share(run[i], run[i + 1], 2000 - run[i + 1], RATE);
                run[i] -= moved;
                run[i + 1] += moved;
            }
        }
        for (int i = 0; i < run.length - 1; i++) {
            assertEquals(true, run[i] >= run[i + 1], "power runs down the run: " + java.util.Arrays.toString(run));
        }
        assertEquals(true, run[run.length - 1] > 1000, "the far end fills: " + java.util.Arrays.toString(run));
    }
}
