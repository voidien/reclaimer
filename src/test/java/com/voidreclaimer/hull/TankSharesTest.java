package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** The pieces of a Strapped Fuel Tank share evenly, and nothing is made or lost by it. */
class TankSharesTest {
    @Test
    void aTankIsSpreadEvenly() {
        assertArrayEquals(new int[] {4, 3, 3}, TankShares.even(10, 3));
        for (int total = 0; total < 60; total++) {
            for (int pieces = 1; pieces < 9; pieces++) {
                int[] shares = TankShares.even(total, pieces);
                assertEquals(total, Arrays.stream(shares).sum());
                assertTrue(Arrays.stream(shares).max().getAsInt() - Arrays.stream(shares).min().getAsInt() <= 1);
            }
        }
    }

    @Test
    void aBrokenPieceHandsHalfToEachSide() {
        assertArrayEquals(new int[] {500, 500}, TankShares.handOver(1000, 8000, 8000));
        assertArrayEquals(new int[] {900, 100}, TankShares.handOver(1000, 8000, 100), "what one side has no room for goes to the other");
        assertArrayEquals(new int[] {100, 900}, TankShares.handOver(1000, 100, 8000));
        assertArrayEquals(new int[] {0, 1000}, TankShares.handOver(1000, 0, 8000), "the end of a tank has one side only");
        assertArrayEquals(new int[] {1000, 0}, TankShares.handOver(1000, 8000, 0));
        assertArrayEquals(new int[] {100, 50}, TankShares.handOver(1000, 100, 50), "what neither has room for is lost");
        assertArrayEquals(new int[] {1, 0}, TankShares.handOver(1, 8000, 8000));
    }
}
