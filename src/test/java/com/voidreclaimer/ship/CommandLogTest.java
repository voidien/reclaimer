package com.voidreclaimer.ship;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** The Helm's numbers for its script's commands, and how the last one ended. */
class CommandLogTest {
    @Test
    void aNewCommandTakesTheNextNumberAndARenewalKeepsIt() {
        CommandLog log = new CommandLog();
        assertEquals(0, log.standing());
        assertEquals(1, log.give(false));
        assertEquals(1, log.give(true), "the same command given again is the same command");
        assertEquals(1, log.standing());
        assertEquals(2, log.give(false), "another command is a new number");
        assertEquals(2, log.give(true));
    }

    @Test
    void aRenewalWithNothingStandingIsANewCommand() {
        CommandLog log = new CommandLog();
        assertEquals(1, log.give(true));
        log.end(0, "faceVelocity", "cleared", true);
        assertEquals(2, log.give(true), "once a command ended, giving it again is a new one");
    }

    @Test
    void anEndIsRememberedAsTheLastAndNothingStandsAfterIt() {
        CommandLog log = new CommandLog();
        assertNull(log.last());
        log.give(false);
        CommandLog.End end = log.end(0, "approachDock", "docked", false);
        assertEquals(new CommandLog.End(1, "approachDock", "docked", false), end);
        assertEquals(end, log.last());
        assertEquals(0, log.standing());
    }

    @Test
    void anEndKeepsTheNumberOfTheCommandThatEndedWhenANewOneHasTakenItsPlace() {
        CommandLog log = new CommandLog();
        long first = log.give(false);
        long second = log.give(false);
        CommandLog.End end = log.end(first, "faceDirection", "replaced", true);
        assertEquals(1, end.serial());
        assertEquals(2, second);
        assertEquals(2, log.standing(), "the replaced command's end leaves the new command standing");
        assertEquals(end, log.last());
    }

    @Test
    void theLastEndIsTheMostRecent() {
        CommandLog log = new CommandLog();
        log.give(false);
        log.end(0, "faceDirection", "cleared", true);
        log.give(false);
        log.end(0, "matchVelocity", "out_of_range", false);
        assertEquals(new CommandLog.End(2, "matchVelocity", "out_of_range", false), log.last());
    }

    @Test
    void onlyAClearIsTheScriptsOwnByItsReasonAlone() {
        assertTrue(CommandLog.ownByReason("cleared"));
        for (String reason : new String[] {"replaced", "out_of_range", "docked", "pilot", "script_lost", "refused", "not_ready"}) {
            assertFalse(CommandLog.ownByReason(reason), reason);
        }
    }

    @Test
    void forgettingLeavesNoCommandAndNoEnd() {
        CommandLog log = new CommandLog();
        log.give(false);
        log.forget();
        assertEquals(0, log.standing());
        assertNull(log.last());
        assertEquals(2, log.give(true), "a forgotten command is gone: the next is new, and numbers never repeat");
    }
}
