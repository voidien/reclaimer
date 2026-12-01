package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class TickCostTest {
    private static final double EPS = 1.0E-9;

    /** Two ticks: "big" runs twice in the first and not at all in the second, "small" once in each. */
    private static TickCost.Tally twoTicks() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add("big", 3_000_000L);
        tally.add("big", 1_000_000L);
        tally.add("small", 500_000L);
        tally.endTick(10_000_000L);
        tally.add("small", 1_500_000L);
        tally.endTick(20_000_000L);
        return tally;
    }

    @Test
    void aHandlersMeanIsOverEveryTickAndItsWorstIsItsSlowestTick() {
        List<TickCost.Row> rows = twoTicks().rows();
        assertEquals(2, rows.size());
        TickCost.Row big = rows.get(0);
        assertEquals("big", big.name());
        assertEquals(2.0, big.meanMs(), EPS, "4 ms in two ticks");
        assertEquals(4.0, big.worstMs(), EPS, "both calls of the first tick");
        assertEquals(1.0, big.callsPerTick(), EPS);
        TickCost.Row small = rows.get(1);
        assertEquals(1.0, small.meanMs(), EPS);
        assertEquals(1.5, small.worstMs(), EPS);
    }

    @Test
    void theLargestMeanComesFirstThenTheWorstTickThenTheName() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add("c", 1_000_000L);
        tally.add("b", 1_000_000L);
        tally.add("a", 2_000_000L);
        tally.endTick(5_000_000L);
        tally.add("c", 1_000_000L);
        tally.add("b", 1_000_000L);
        tally.endTick(5_000_000L);
        tally.add("d", 2_000_000L);
        tally.endTick(5_000_000L);
        // a, b and c each have 2 ms in all; c's and b's worst tick is 1 ms, a's and d's 2 ms; d has the same mean as a.
        tally.add("e", 9_000_000L);
        tally.endTick(5_000_000L);
        assertEquals(List.of("e", "a", "d", "b", "c"), tally.rows().stream().map(TickCost.Row::name).toList());
    }

    @Test
    void theReportSaysTheWholeTickEachHandlerAndTheOnesThatDidNotRun() {
        List<String> lines = twoTicks().lines(List.of("small", "idle", "big", "asleep"));
        assertEquals(List.of(
                "Tick cost over 2 ticks: the whole tick 15.000 ms mean, 20.000 ms worst; the 2 handlers timed 3.000 ms mean",
                "  big: 2.000 ms mean, 4.000 ms worst, 1.0 calls a tick",
                "  small: 1.000 ms mean, 1.500 ms worst, 1.0 calls a tick",
                "Not run in these ticks: idle, asleep"), lines);
    }

    @Test
    void anEmptyTallySaysNothingRan() {
        assertEquals(List.of("Tick cost over 0 ticks: the whole tick 0.000 ms mean, 0.000 ms worst; the 0 handlers timed 0.000 ms mean",
                "Not run in these ticks: x"), new TickCost.Tally().lines(List.of("x")));
    }
}
