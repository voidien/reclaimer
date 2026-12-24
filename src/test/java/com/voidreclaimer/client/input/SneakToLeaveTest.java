package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Getting up by sneaking from a chair whose sitter does not fly ({@link SneakToLeave}). */
class SneakToLeaveTest {
    /** The tick (from 1) at which {@code keys} gets the player up, or 0 for never: '-' no key, 's' Shift, 'k' Shift with a binding's key. */
    private static int leaves(SneakToLeave from, String keys) {
        SneakToLeave now = from;
        for (int i = 0; i < keys.length(); i++) {
            char key = keys.charAt(i);
            now = now.next(key != '-', key == 'k');
            if (now.leaves()) {
                return i + 1;
            }
        }
        return 0;
    }

    @Test
    void aShortPressGetsUpAsItIsLetGoAndALongOneSoon() {
        assertEquals(4, leaves(SneakToLeave.IDLE, "sss--"));
        assertEquals(ShiftThrust.CHORD_TICKS, leaves(SneakToLeave.IDLE, "s".repeat(40)));
    }

    @Test
    void aShiftAndAKeyIsNoSneak() {
        assertEquals(0, leaves(SneakToLeave.IDLE, "ssskks----"));
        assertEquals(0, leaves(SneakToLeave.IDLE, "kkkkkkkkkkkkkkk-"));
    }

    @Test
    void aShiftHeldSinceTheyFlewIsNoSneakUntilPressedAgain() {
        assertEquals(0, leaves(SneakToLeave.SPENT, "s".repeat(40) + "---"));
        assertEquals(5, leaves(SneakToLeave.SPENT, "ss-s-"));
    }

    @Test
    void aLongPressGetsUpOnce() {
        SneakToLeave now = SneakToLeave.IDLE;
        int times = 0;
        for (char key : ("s".repeat(40) + "---").toCharArray()) {
            now = now.next(key != '-', false);
            times += now.leaves() ? 1 : 0;
        }
        assertEquals(1, times);
    }
}
