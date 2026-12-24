package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Shift is thrust down unless it is a Shift+key binding's modifier, such as the Ore Prospector's Shift+K (c1 of the 12-03 audit,
 * n1203s-da-prospector-shift-thrust).
 */
class ShiftThrustTest {
    /** Steps through ticks, each "s" (Shift alone), "k" (Shift with the key down) or "-" (neither), and gives whether each thrust down. */
    private static List<Boolean> run(String ticks) {
        ShiftThrust state = ShiftThrust.IDLE;
        List<Boolean> down = new ArrayList<>();
        for (char tick : ticks.toCharArray()) {
            state = state.next(tick != '-', tick == 'k');
            down.add(state.down());
        }
        return down;
    }

    private static long thrustTicks(String ticks) {
        return run(ticks).stream().filter(d -> d).count();
    }

    @Test
    void shiftAloneThrustsDownEveryTick() {
        assertEquals(List.of(true, true, true, true), run("ssss"));
        assertFalse(ShiftThrust.IDLE.next(false, false).down());
    }

    @Test
    void shiftPressedOverABlockWithASneakingItemIsTheSneakUntilLetGo() {
        ShiftThrust state = ShiftThrust.IDLE.next(true, false, true);
        assertTrue(state.sneak() && !state.down(), "pressed over the block: " + state);
        state = state.next(true, false, false);
        assertTrue(state.sneak() && !state.down(), "the aim slipped off the block: " + state);
        state = state.next(false, false, true);
        assertEquals(ShiftThrust.IDLE, state);
        assertTrue(state.next(true, false, false).down(), "pressed again, aimed away, it thrusts");
    }

    @Test
    void theShiftThatGetsABodyUpFromASeatDoesNotThrustUntilLetGo() {
        ShiftThrust state = ShiftThrust.seated(true);
        for (int tick = 0; tick < 2 * ShiftThrust.CHORD_TICKS; tick++) {
            state = state.next(true, false, false);
            assertFalse(state.down() || state.sneak(), "out of the seat, Shift still held, tick " + tick + ": " + state);
        }
        state = state.next(false, false, false);
        assertTrue(state.next(true, false, false).down(), "pressed again, it thrusts down");
        assertTrue(ShiftThrust.seated(false).next(true, false, false).down(), "pressed first out of the seat, it thrusts down");
    }

    @Test
    void aDescentThatPassesABlockStaysADescent() {
        ShiftThrust state = ShiftThrust.IDLE.next(true, false, false).next(true, false, true);
        assertTrue(state.down() && !state.sneak(), "a descent past a block: " + state);
        ShiftThrust chord = ShiftThrust.IDLE.next(true, true, true);
        assertFalse(chord.sneak() || chord.down(), "Shift+K over a block is the key's: " + chord);
    }

    @Test
    void shiftIsNeverThrustWhileTheKeyIsDown() {
        assertEquals(List.of(false, false, false), run("kkk"), "Shift and K together: no nudge at all");
        assertFalse(run("s".repeat(40) + "k").get(40), "even in the middle of a long descent");
    }

    @Test
    void aChordDoesNotThrustAfterTheKeyGoesUpUntilShiftIsLetGo() {
        // Shift, then K two ticks later, K let go, Shift held three ticks more: only the two ticks before K thrust.
        assertEquals(List.of(true, true, false, false, false, false, false), run("sskksss"));
        assertEquals(2, thrustTicks("sskksss"));
    }

    @Test
    void aChordStartedAtTheLimitStillCounts() {
        String lead = "s".repeat(ShiftThrust.CHORD_TICKS);
        assertEquals(ShiftThrust.CHORD_TICKS, thrustTicks(lead + "k" + "sss"), "the lead's ticks only, none after the key");
    }

    @Test
    void aLongDescentThrustsAgainOnceTheKeyIsLetGo() {
        String lead = "s".repeat(ShiftThrust.CHORD_TICKS + 1);
        List<Boolean> down = run(lead + "k" + "ss");
        assertFalse(down.get(lead.length()), "not while the key is down");
        assertTrue(down.get(lead.length() + 1), "Shift held for a descent goes on descending");
        assertTrue(down.get(lead.length() + 2));
    }

    @Test
    void lettingGoOfShiftEndsTheChord() {
        assertEquals(List.of(false, false, false, true, true), run("ks-ss"), "a fresh Shift press after a chord thrusts at once");
    }
}
