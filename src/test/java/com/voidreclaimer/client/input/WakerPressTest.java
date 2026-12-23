package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.input.WakerPress.Word;
import org.junit.jupiter.api.Test;

/** Whose a press of the use key is: the Waker's only if its first click was free for it, and then to its end. */
class WakerPressTest {
    private final WakerPress press = new WakerPress();

    private Word hold(int ticks) {
        Word last = Word.NOTHING;
        for (int tick = 0; tick < ticks; tick++) {
            Word word = press.tick(true, true);
            last = word == Word.NOTHING ? last : word;
        }
        return last;
    }

    @Test
    void aPressThatBeganOnADoorStaysTheDoors() {
        assertFalse(press.click(false));
        assertEquals(Word.NOTHING, hold(3));
        assertFalse(press.click(true), "swept off the door, it became the Waker's");
        assertEquals(Word.NOTHING, hold(60));
        assertEquals(Word.NOTHING, press.tick(false, true));
        assertTrue(press.click(true), "the next press is its own");
    }

    @Test
    void aPressOfTheWakersOpensNothingItSweepsOver() {
        assertTrue(press.click(true));
        hold(10);
        assertTrue(press.click(false), "swept over a locker, it opened that");
        assertTrue(press.mine());
        assertEquals(Word.LET_GO, press.tick(false, true));
        assertFalse(press.mine());
    }

    @Test
    void aTapIsNeverHeardOf() {
        press.click(true);
        assertEquals(Word.NOTHING, hold(WakerPress.HOLD_TICKS - 1));
        assertEquals(Word.NOTHING, press.tick(false, true));
        press.click(true);
        assertEquals(Word.NOTHING, hold(WakerPress.HOLD_TICKS - 1), "two taps add up to a hold");
        assertEquals(Word.HELD, hold(1));
        assertEquals(Word.NOTHING, hold(200), "it is said once");
    }

    @Test
    void thePackComingOffEndsThePress() {
        press.click(true);
        assertEquals(Word.HELD, hold(WakerPress.HOLD_TICKS));
        assertEquals(Word.LET_GO, press.tick(true, false));
        assertFalse(press.click(true), "the key was never let go");
        assertEquals(Word.NOTHING, hold(60));
    }

    @Test
    void anotherWorldHasHeardNothing() {
        press.click(true);
        hold(20);
        press.reset();
        assertFalse(press.mine());
        assertEquals(Word.NOTHING, press.tick(false, true));
    }
}
