package com.voidreclaimer.compat.cc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The boot count a computer's holds are checked against: a reboot is a stop and a start, and either one ends the boot a hold was set in. */
class ComputerBootsTest {
    /** Ids of their own, so these tests share the count with no one. */
    private static final int REBOOTED = 9_214_001;
    private static final int BESIDE = 9_214_002;

    @Test
    void aComputerThatNeverStartedIsInItsFirstBoot() {
        assertEquals(0L, ComputerBoots.of(9_214_000));
        assertTrue(ComputerBoots.sameBoot(9_214_000, 0L));
    }

    @Test
    void aStopOrAStartEndsTheBootAHoldWasTakenInAndOnlyThatComputers() {
        long taken = ComputerBoots.of(REBOOTED);
        long beside = ComputerBoots.of(BESIDE);
        assertTrue(ComputerBoots.sameBoot(REBOOTED, taken));
        ComputerBoots.bump(REBOOTED);
        assertFalse(ComputerBoots.sameBoot(REBOOTED, taken), "a stop left the boot as it was");
        long afterStop = ComputerBoots.of(REBOOTED);
        ComputerBoots.bump(REBOOTED);
        assertFalse(ComputerBoots.sameBoot(REBOOTED, afterStop), "a start left the boot as it was");
        assertFalse(ComputerBoots.sameBoot(REBOOTED, taken), "a reboot came back to the boot a hold was set in");
        assertTrue(ComputerBoots.sameBoot(REBOOTED, ComputerBoots.of(REBOOTED)), "a count taken after the reboot is not its boot");
        assertTrue(ComputerBoots.sameBoot(BESIDE, beside), "another computer's reboot ended this one's boot");
    }
}
