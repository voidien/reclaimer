package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.client.input.UsePress;
import com.voidreclaimer.client.input.UsePress.Answer;
import org.junit.jupiter.api.Test;

/** One press of the use key climbs at most once, and only one that began on the parked body ({@link UsePress}). */
class UsePressTest {
    private final UsePress press = new UsePress();

    @Test
    void aPressHeldOnAfterAClimbDoesNothingMore() {
        assertEquals(Answer.BODY, press.click(true));
        assertEquals(Answer.SPENT, press.click(true));
        assertEquals(Answer.SPENT, press.click(false));
        press.released();
        assertEquals(Answer.BODY, press.click(true));
    }

    @Test
    void aToolHeldAndSweptOverABodyGoesOnAsATool() {
        assertEquals(Answer.AS_USUAL, press.click(false));
        assertEquals(Answer.AS_USUAL, press.click(true));
        press.released();
        assertEquals(Answer.BODY, press.click(true));
    }
}
