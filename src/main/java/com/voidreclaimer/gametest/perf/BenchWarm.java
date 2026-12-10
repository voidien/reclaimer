package com.voidreclaimer.gametest.perf;

/** The warm-up every bench timing ({@link TickCostBench#time}) runs first; plain Java, so a unit test reads it. */
public final class BenchWarm {
    /** How long {@link #warm} keeps warming once its least runs are done, at most: in milliseconds. */
    static final long WARM_MS = 200;

    private BenchWarm() {
    }

    /**
     * Runs {@code work} as many times as it will be timed (five at the least), then on until {@value #WARM_MS} ms have gone by or ten
     * times as many runs: five runs alone left an energy bench's first round up to ten times slower than the rest, a reading of the
     * JIT, not of the code (row n1202a-bench-time-warmup). Returns the runs made.
     */
    static int warm(int times, Runnable work) {
        int least = Math.max(5, times);
        int most = 10 * least;
        long until = System.nanoTime() + WARM_MS * 1_000_000L;
        int runs = 0;
        while (runs < least || (runs < most && System.nanoTime() < until)) {
            work.run();
            runs++;
        }
        return runs;
    }
}
