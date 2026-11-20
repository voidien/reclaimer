package com.voidreclaimer.blockwear;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.api.blockwear.BlockWearStage;
import org.junit.jupiter.api.Test;

/** {@link BlockWear#after}: the stage a block wears to, and when it breaks. */
class BlockWearTest {
    @Test
    void eachStageWornGoesOneOn() {
        assertEquals(BlockWearStage.WORN, BlockWear.after(BlockWearStage.WHOLE, 1));
        assertEquals(BlockWearStage.DAMAGED, BlockWear.after(BlockWearStage.WORN, 1));
        assertEquals(BlockWearStage.FAILING, BlockWear.after(BlockWearStage.WHOLE, 3));
    }

    @Test
    void pastFailingItBreaks() {
        assertEquals(BlockWearStage.BROKEN, BlockWear.after(BlockWearStage.FAILING, 1));
        assertEquals(BlockWearStage.BROKEN, BlockWear.after(BlockWearStage.WHOLE, 4));
        assertEquals(BlockWearStage.BROKEN, BlockWear.after(BlockWearStage.WORN, Integer.MAX_VALUE));
    }

    @Test
    void eachStageIsAQuarterSofter() {
        assertEquals(2.0, BlockWear.softened(2.0, BlockWearStage.WHOLE, 0.25), 1e-9);
        assertEquals(1.0, BlockWear.softened(2.0, BlockWearStage.DAMAGED, 0.25), 1e-9);
        assertEquals(0.5, BlockWear.softened(2.0, BlockWearStage.FAILING, 0.25), 1e-9);
        assertEquals(-1.0, BlockWear.softened(-1.0, BlockWearStage.FAILING, 0.25), 1e-9);
        assertEquals(0.0, BlockWear.softened(2.0, BlockWearStage.FAILING, 0.5), 1e-9);
    }

    @Test
    void aCrashWearsOneStageAndOneMoreForEachFurtherTenth() {
        assertEquals(0, BlockWear.crashStages(1.4, 1.5, 0.1));
        assertEquals(1, BlockWear.crashStages(1.5, 1.5, 0.1));
        assertEquals(1, BlockWear.crashStages(1.6, 1.5, 0.1));
        assertEquals(2, BlockWear.crashStages(1.66, 1.5, 0.1));
        assertEquals(3, BlockWear.crashStages(1.9, 1.5, 0.1));
        assertEquals(BlockWearStage.FAILING + 1, BlockWear.crashStages(3.0, 1.5, 0.1));
        assertEquals(BlockWearStage.FAILING + 1, BlockWear.crashStages(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, 0.1));
        assertEquals(BlockWearStage.FAILING + 1, BlockWear.crashStages(Double.POSITIVE_INFINITY, 1.5, 0.1));
        assertEquals(BlockWearStage.FAILING + 1, BlockWear.crashStages(0.1, 0.0, 0.1));
        assertEquals(0, BlockWear.crashStages(5.0, -1.0, 0.1));
    }

    /**
     * At the step of 0.5 (the owner's answer of 2026-11-18, {@code n1117k-crash-step}) a whole block wears a stage for each further half of
     * its hardness, and breaks from two and a half times it; in speed past the safe speed, its band is the square root of that, about 58%
     * wider than where a crash first reaches it (10.13 to 13.11 blocks a second for the test deck, which broke from 10.85 at 0.1).
     */
    @Test
    void atAHalfAWholeBlockWearsOverAboutThreeFifthsMoreSpeed() {
        double hardness = 1.5;
        assertEquals(1, BlockWear.crashStages(hardness, hardness, 0.5));
        assertEquals(2, BlockWear.crashStages(hardness * 1.5, hardness, 0.5));
        assertEquals(3, BlockWear.crashStages(hardness * 2.49, hardness, 0.5));
        assertEquals(BlockWearStage.FAILING + 1, BlockWear.crashStages(hardness * 2.5, hardness, 0.5));
        double safe = 5.0;
        double mass = 1000.0;
        double wears = com.voidreclaimer.body.CrashRules.speedFor(hardness, mass, safe);
        double breaks = com.voidreclaimer.body.CrashRules.speedFor(hardness * 2.5, mass, safe);
        assertEquals(Math.sqrt(2.5), (breaks - safe) / (wears - safe), 1e-9);
    }

    @Test
    void noStagesOrFewerWearNothing() {
        assertEquals(BlockWearStage.DAMAGED, BlockWear.after(BlockWearStage.DAMAGED, 0));
        assertEquals(BlockWearStage.DAMAGED, BlockWear.after(BlockWearStage.DAMAGED, -2));
        assertEquals(BlockWearStage.WHOLE, BlockWear.after(BlockWearStage.WHOLE, Integer.MIN_VALUE));
    }

    /**
     * {@code debug blockwear}'s ladder (the owner's idea n1117k-blockwear-hit): how hard a crash must be to wear a block one stage, two,
     * and so on, the last breaking it. Each rung wears it by exactly its count, and just under a rung by one fewer.
     */
    @Test
    void theLadderSaysHowHardACrashWearsABlockEachStageUntilItBreaks() {
        double[] whole = BlockWear.crashLadder(1.5, BlockWearStage.WHOLE, 0.5);
        assertEquals(4, whole.length, "a whole block breaks on the fourth stage");
        assertEquals(1.5, whole[0], 1e-9);
        assertEquals(2.25, whole[1], 1e-9);
        assertEquals(3.75, whole[3], 1e-9);
        for (int rung = 0; rung < whole.length; rung++) {
            assertEquals(rung + 1, BlockWear.crashStages(whole[rung], 1.5, 0.5), "rung " + rung);
            assertEquals(rung, BlockWear.crashStages(whole[rung] - 0.01, 1.5, 0.5), "just under rung " + rung);
        }
        double[] damaged = BlockWear.crashLadder(BlockWear.softened(4.0, BlockWearStage.DAMAGED, 0.25), BlockWearStage.DAMAGED, 0.5);
        assertEquals(2, damaged.length, "a damaged block breaks on its second stage");
        assertEquals(2.0, damaged[0], 1e-9);
        assertEquals(3.0, damaged[1], 1e-9);
        assertEquals(0, BlockWear.crashLadder(-1.0, BlockWearStage.WHOLE, 0.5).length, "no crash breaks an unbreakable block");
    }
}
