package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.ControlRowsPayload;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The caps a Control rows answer holds to (the review of control-setting-rows): past them the payload's constructor throws. */
class ControlRowsCapsTest {
    @Test
    void aRowsSettingsAreTakenWholeOrNotAtAll() {
        int[] left = {5};
        assertEquals(List.of("a", "b", "c"), ControlRows.whole(List.of("a", "b", "c"), left));
        assertEquals(2, left[0]);
        assertEquals(List.of(), ControlRows.whole(List.of("d", "e", "f"), left), "a row that no longer fits whole carries none");
        assertEquals(2, left[0], "a row left out takes nothing from the answer");
        assertEquals(List.of("g", "h"), ControlRows.whole(List.of("g", "h"), left), "a later row that fits whole is carried");
        assertEquals(0, left[0]);
    }

    @Test
    void anAnswerNeverTakesMoreThanItsCap() {
        int[] left = {ControlRowsPayload.MOST_SETTINGS};
        int taken = 0;
        List<Integer> row = Collections.nCopies(ControlRowsPayload.MOST_ROW_SETTINGS - 1, 0);
        for (int i = 0; i < 100; i++) {
            taken += ControlRows.whole(row, left).size();
        }
        assertTrue(taken <= ControlRowsPayload.MOST_SETTINGS, "taken " + taken);
        assertEquals(ControlRowsPayload.MOST_SETTINGS - taken, left[0]);
    }

    @Test
    void aChoiceIsCarriedOnlyWithinTheOptionCaps() {
        assertTrue(ControlRows.carried(List.of("point", "plane")));
        assertTrue(ControlRows.carried(Collections.nCopies(ControlRowsPayload.MOST_OPTIONS, "x".repeat(ControlRowsPayload.OPTION_CHARS))));
        assertFalse(ControlRows.carried(Collections.nCopies(ControlRowsPayload.MOST_OPTIONS + 1, "x")), "one option too many");
        assertFalse(ControlRows.carried(List.of("x".repeat(ControlRowsPayload.OPTION_CHARS + 1))), "one option too long");
    }
}
