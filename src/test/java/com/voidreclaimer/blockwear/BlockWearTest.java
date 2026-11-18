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
    void noStagesOrFewerWearNothing() {
        assertEquals(BlockWearStage.DAMAGED, BlockWear.after(BlockWearStage.DAMAGED, 0));
        assertEquals(BlockWearStage.DAMAGED, BlockWear.after(BlockWearStage.DAMAGED, -2));
        assertEquals(BlockWearStage.WHOLE, BlockWear.after(BlockWearStage.WHOLE, Integer.MIN_VALUE));
    }
}
