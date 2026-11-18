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

    @Test
    void noStagesOrFewerWearNothing() {
        assertEquals(BlockWearStage.DAMAGED, BlockWear.after(BlockWearStage.DAMAGED, 0));
        assertEquals(BlockWearStage.DAMAGED, BlockWear.after(BlockWearStage.DAMAGED, -2));
        assertEquals(BlockWearStage.WHOLE, BlockWear.after(BlockWearStage.WHOLE, Integer.MIN_VALUE));
    }
}
