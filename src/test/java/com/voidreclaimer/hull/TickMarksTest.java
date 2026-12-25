package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** A patch of Engine Bells is cut once a tick, and again in the next one or in another level. */
class TickMarksTest {
    @Test
    void aMarkLastsItsTickInItsLevel() {
        TickMarks marks = new TickMarks();
        Object space = new Object(), earth = new Object();
        BlockPos a = new BlockPos(3, -4, 5), b = a.above();
        assertFalse(marks.has(space, 0, a));
        marks.add(space, 7, a);
        marks.add(space, 7, b);
        assertTrue(marks.has(space, 7, a) && marks.has(space, 7, b));
        assertFalse(marks.has(space, 7, a.below()), "a block nothing was done for");
        assertFalse(marks.has(space, 8, a), "the next tick");
        assertFalse(marks.has(earth, 7, a), "another level at the same tick");
        marks.add(space, 8, b);
        assertTrue(marks.has(space, 8, b));
        assertFalse(marks.has(space, 8, a), "a mark of the tick before came back");
    }
}
