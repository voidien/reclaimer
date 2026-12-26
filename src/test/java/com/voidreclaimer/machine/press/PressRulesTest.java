package com.voidreclaimer.machine.press;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.List;
import org.junit.jupiter.api.Test;

class PressRulesTest {
    @Test
    void oneDustPaysForFourThings() {
        assertEquals(4, PressRules.affordable(0, 1f, 4));
        assertEquals(0, PressRules.affordable(0, 0.9f, 4), "part of a dust pays for nothing");
        assertEquals(3 + 8, PressRules.affordable(3, 2.5f, 4));
        assertEquals(1, PressRules.dustDue(1, 0, 4), "paid before the first of them");
        assertEquals(3, PressRules.paidAfter(1, 0, 4));
        assertEquals(0, PressRules.dustDue(3, 3, 4));
        assertEquals(0, PressRules.paidAfter(3, 3, 4));
        assertEquals(1, PressRules.dustDue(4, 1, 4));
        assertEquals(1, PressRules.paidAfter(4, 1, 4));
    }

    @Test
    void aHundredThingsTakeTwentyFiveDustHoweverTheyCome() {
        for (int size = 1; size <= PressRules.PADS; size++) {
            int paid = 0, dust = 0, done = 0;
            while (done < 100) {
                int now = Math.min(size, 100 - done);
                dust += PressRules.dustDue(now, paid, 4);
                paid = PressRules.paidAfter(now, paid, 4);
                done += now;
            }
            assertEquals(25, dust, size + " at a time");
            assertEquals(0, paid, size + " at a time");
        }
    }

    @Test
    void itDrawsWholeDustAndNoMoreThanItHasRoomFor() {
        assertEquals(16f, PressRules.toDraw(0f, 3000f), "all it has room for");
        assertEquals(1f, PressRules.toDraw(15f, 3000f));
        assertEquals(0f, PressRules.toDraw(16f, 3000f), "full");
        assertEquals(2f, PressRules.toDraw(0f, 2.5f), "the part of a dust stays in the tank");
        assertEquals(0f, PressRules.toDraw(0f, 0.9f));
        assertEquals(0f, PressRules.toDraw(3f, 0f));
        assertEquals(0.5f, PressRules.toDraw(0.5f, 0.75f), "two parts that make a whole one");
        assertEquals(15.5f, PressRules.toDraw(0.5f, 3000f));
        assertEquals(0f, PressRules.toDraw(15.5f, 0.25f));
        for (float there = 0f; there < 20f; there += 0.37f) {
            assertEquals(true, PressRules.toDraw(0.3f, there) <= there, "more than the tank holds, of " + there);
        }
    }

    @Test
    void withNoDustAskedPressingIsFreeOfIt() {
        assertEquals(Integer.MAX_VALUE, PressRules.affordable(0, 0f, 0));
        assertEquals(0, PressRules.dustDue(4, 0, 0));
        assertEquals(2, PressRules.paidAfter(4, 2, 0), "what was paid for stays paid for");
    }

    @Test
    void aStrokePressesTheReadyPadsAsFarAsTheDustGoes() {
        boolean[] ready = {true, false, true, true};
        assertEquals(List.of(0, 2, 3), PressRules.going(ready, Integer.MAX_VALUE));
        assertEquals(List.of(0, 2), PressRules.going(ready, 2));
        assertEquals(List.of(), PressRules.going(ready, 0));
    }

    @Test
    void theBufferHoldsFortyStrokes() {
        assertEquals(192_000, PressRules.capacity(120, 40));
        assertEquals(Integer.MAX_VALUE, PressRules.capacity(1_000_000, 72_000));
    }

    @Test
    void itSaysTheFirstThingThatStopsIt() {
        assertEquals(PressRules.PRESSING, PressRules.status(true, true, false, true, () -> false, 1, true));
        assertEquals(PressRules.NO_POWER, PressRules.status(true, true, false, true, () -> false, 1, false));
        assertEquals(PressRules.NO_DUST, PressRules.status(true, true, false, true, () -> false, 0, false));
        assertEquals(PressRules.REDSTONE, PressRules.status(true, true, false, true, () -> true, 0, false));
        assertEquals(PressRules.FULL, PressRules.status(true, true, true, false, () -> true, 0, false));
        assertEquals(PressRules.SWITCHED_OFF, PressRules.status(true, false, true, true, () -> true, 0, false));
        assertEquals(PressRules.DISABLED, PressRules.status(false, false, true, true, () -> true, 0, false));
    }

    @Test
    void anIdlePressDoesNotLookForASignal() {
        boolean[] asked = {false};
        assertEquals(PressRules.EMPTY, PressRules.status(true, true, false, false, () -> asked[0] = true, 1, true));
        assertFalse(asked[0]);
    }
}
