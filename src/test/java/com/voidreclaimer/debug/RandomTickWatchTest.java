package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The sums and the words of {@code debug randomtick watch}: the count expected, and the lines when a watch ends. */
class RandomTickWatchTest {
    @Test
    void theExpectedCountIsTheSpeedsOverTheSectionsBlocksAndAFrozenTickAddsNothing() {
        long sum = 0;
        for (int tick = 0; tick < 300; tick++) {
            sum = RandomTickWatch.addTick(sum, 3, false);
        }
        assertEquals(900, sum);
        assertEquals(900 / 4096.0, RandomTickWatch.expected(sum), 1e-12);
        assertEquals(900, RandomTickWatch.addTick(900, 3, true), "a frozen tick picks no block");
        assertEquals(900, RandomTickWatch.addTick(900, 0, false), "a speed of 0 picks no block");
        assertEquals(1_924, RandomTickWatch.addTick(900, 1_024, false));
        assertEquals(1.0, RandomTickWatch.expected(4_096), 1e-12);
    }

    @Test
    void theEndOfAWatchSaysTheCountTheExpectedCountAndTheSection() {
        RandomTickWatch.Result r = new RandomTickWatch.Result("minecraft:farmland", 20, 64, -3, "in the world", 40, 40L * 1_024, 9, 1, true,
                "yes, about once every 0.20 seconds");
        assertEquals(10, r.count());
        assertEquals(List.of(
                "Random tick watch ended after 40 ticks: minecraft:farmland at 20 64 -3, in the world",
                "  random ticks received: 10 (its state 9, its fluid 1); expected 10.00 (randomTickSpeed 1024 x 40 ticks / 4,096 blocks of a section)",
                "  chunk 1 -1, section 4 (y 64 to 79): counts a randomly ticking block",
                "  random ticks now: yes, about once every 0.20 seconds"), RandomTickWatch.lines(r));
        RandomTickWatch.Result mixed = new RandomTickWatch.Result("minecraft:stone", -1, -17, 0, "in the world", 2, 5, 0, 0, false, "no: x");
        assertEquals("  random ticks received: 0 (its state 0, its fluid 0); expected 0.00 (randomTickSpeed 2.5 on average x 2 ticks / 4,096 blocks of a section)",
                RandomTickWatch.lines(mixed).get(1));
        assertEquals("  chunk -1 0, section -2 (y -32 to -17): counts no randomly ticking block", RandomTickWatch.lines(mixed).get(2));
        assertEquals("Random tick watch ended after 2 ticks: minecraft:stone at -1 -17 0, in the world", RandomTickWatch.lines(mixed).get(0));
    }
}
