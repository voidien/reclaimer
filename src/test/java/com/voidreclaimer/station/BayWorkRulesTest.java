package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BayWorkRulesTest {
    @Test
    void aBlockCostsTheBaseUpTo32ASideThenInStepWithTheLongestSide() {
        assertEquals(200, BayWorkRules.fePerBlock(200, 3), "the smallest bay");
        assertEquals(200, BayWorkRules.fePerBlock(200, 16));
        assertEquals(200, BayWorkRules.fePerBlock(200, 32));
        assertEquals(300, BayWorkRules.fePerBlock(200, 48));
        assertEquals(800, BayWorkRules.fePerBlock(200, 128));
        assertEquals(1_600, BayWorkRules.fePerBlock(200, 256), "the plan: 1,600 FE at 256");
        assertEquals(800, BayWorkRules.fePerBlock(100, 256), "in step with the base");
        assertEquals(0, BayWorkRules.fePerBlock(0, 256), "a base of nought is free");
    }

    @Test
    void theLongestSideIsTheOneThatCounts() {
        BayShape.Box box = new BayShape.Box(new net.minecraft.core.BlockPos(0, 0, 0), new net.minecraft.core.BlockPos(9, 63, 4));
        assertEquals(64, box.longestSide());
        assertEquals(400, BayWorkRules.fePerBlock(200, box.longestSide()));
    }

    /** Runs {@code ticks} ticks at {@code perSecond}, working every block owed when {@code working}; how many it worked. */
    private static int run(BayWorkRules.Pace pace, double perSecond, int ticks, boolean working) {
        int worked = 0;
        for (int i = 0; i < ticks; i++) {
            pace.tick(perSecond);
            while (working && pace.ready()) {
                pace.take();
                worked++;
            }
        }
        return worked;
    }

    @Test
    void eightBlocksASecondIsEightInTwentyTicksAndNoMore() {
        BayWorkRules.Pace pace = new BayWorkRules.Pace();
        assertEquals(8, run(pace, 8, 20, true));
        assertEquals(80, run(pace, 8, 200, true), "steady over ten seconds");
        BayWorkRules.Pace fast = new BayWorkRules.Pace();
        assertEquals(60, run(fast, 60, 20, true), "faster than one a tick works several a tick");
    }

    @Test
    void theFirstBlockWaitsItsTurnAndAWaitDoesNotSaveUpARush() {
        BayWorkRules.Pace pace = new BayWorkRules.Pace();
        pace.tick(8);
        pace.tick(8);
        assertFalse(pace.ready(), "two ticks at 8 a second owe less than a block");
        pace.tick(8);
        assertTrue(pace.ready());
        BayWorkRules.Pace waited = new BayWorkRules.Pace();
        run(waited, 8, 200, false);
        assertEquals(1, run(waited, 8, 1, true), "ten seconds with nothing to do owe one block, not eighty");
        assertEquals(0, run(waited, 8, 1, true), "and then the pace goes on as before");
        assertEquals(1, run(waited, 8, 1, true));
    }
}
