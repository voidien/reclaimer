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

    private static final int PLATE = 2_000;
    private static final int BATTERY = 100_000;

    @Test
    void byFillEvensTwoStoresOfAnySizeToTheSameShare() {
        assertEquals(980, WirePower.byFill(50_000, BATTERY, 0, PLATE, 10_000), "a half-full battery fills an empty plate to just under half");
        assertEquals(1960, WirePower.byFill(PLATE, PLATE, 0, BATTERY, 10_000), "a full plate gives an empty battery nearly all it has");
        assertEquals(500, WirePower.byFill(1200, PLATE, 200, PLATE, 10_000), "between two of one size it is half the difference");
    }

    @Test
    void byFillRunsDownhillOnlyAndNeverHandsBack() {
        assertEquals(0, WirePower.byFill(100, PLATE, 50_000, BATTERY, 10_000), "a plate a twentieth full gives a half-full battery nothing");
        assertEquals(0, WirePower.byFill(1000, PLATE, 50_000, BATTERY, 10_000), "an even pair trades nothing");
        int moved = WirePower.byFill(50_000, BATTERY, 0, PLATE, 10_000);
        assertEquals(0, WirePower.byFill(moved, PLATE, 50_000 - moved, BATTERY, 10_000), "what was handed over is never handed back");
    }

    @Test
    void byFillIsHeldByTheRateWhatItHasAndTheRoom() {
        assertEquals(500, WirePower.byFill(PLATE, PLATE, 0, BATTERY, 500), "at most the rate");
        assertEquals(1, WirePower.byFill(5000, PLATE, 1999, PLATE, 10_000), "at most the other's room, even from a store over its size");
        assertEquals(0, WirePower.byFill(0, PLATE, 0, BATTERY, 500), "nothing from nothing");
        assertEquals(0, WirePower.byFill(500, 0, 0, BATTERY, 500), "nothing from a store of no size");
        assertEquals(50_000_000, WirePower.byFill(100_000_000, 100_000_000, 0, 100_000_000, Integer.MAX_VALUE), "no overflow at the largest sizes");
    }

    @Test
    void aBatteryAndAPlateSettleAndThenTradeNothing() {
        int battery = 50_000;
        int plate = 0;
        int lastRound = -1;
        for (int round = 0; round < 50; round++) {
            int out = WirePower.byFill(battery, BATTERY, plate, PLATE, 1000);
            battery -= out;
            plate += out;
            int back = WirePower.byFill(plate, PLATE, battery, BATTERY, 500);
            plate -= back;
            battery += back;
            if (out > 0 || back > 0) {
                lastRound = round;
            }
        }
        assertEquals(0, lastRound, "only the first round moves anything: battery " + battery + ", plate " + plate);
        assertEquals(50_000, battery + plate, "nothing is lost");
    }
}
