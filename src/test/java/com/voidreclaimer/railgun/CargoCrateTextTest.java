package com.voidreclaimer.railgun;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** A take from a Railgun Crate reads "You took 1 stack", not "1 stacks". */
class CargoCrateTextTest {
    private static TranslatableContents taken(int taken, int left) {
        return (TranslatableContents) CargoCrateText.taken(taken, left).getContents();
    }

    @Test
    void oneStackTakenSaysOneAndNoneOrManySayHowMany() {
        assertEquals("message.void_reclaimer.crate.taken_one", taken(1, 4).getKey());
        assertEquals("message.void_reclaimer.crate.taken", taken(0, 4).getKey());
        assertEquals("message.void_reclaimer.crate.taken", taken(5, 0).getKey());
        // Both lines are given the count taken and the count left, in that order: the singular leaves the first out and reads the second as %2$s.
        assertArrayEquals(new Object[] {1, 4}, taken(1, 4).getArgs());
        assertArrayEquals(new Object[] {5, 0}, taken(5, 0).getArgs());
    }
}
