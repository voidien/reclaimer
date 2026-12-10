package com.voidreclaimer.gametest.perf;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A bench warms its work before timing it (row n1202a-bench-time-warmup), so its first logged round reads the code, not the JIT. */
class BenchWarmTest {
    @Test
    void quickWorkIsWarmedTenTimesAsOftenAsItIsTimed() {
        int[] runs = {0};
        assertEquals(200, BenchWarm.warm(20, () -> runs[0]++));
        assertEquals(200, runs[0]);
        assertEquals(50, BenchWarm.warm(3, () -> { }), "five runs at the least, so fifty for quick work");
    }

    @Test
    void slowWorkStopsAtItsLeastRunsOnceTheWarmTimeHasGone() {
        long each = BenchWarm.WARM_MS / 3;
        assertEquals(5, BenchWarm.warm(2, () -> {
            try {
                Thread.sleep(each);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }));
    }
}
