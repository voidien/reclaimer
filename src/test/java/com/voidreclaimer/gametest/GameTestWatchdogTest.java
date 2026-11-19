package com.voidreclaimer.gametest;

import java.time.LocalTime;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The part of {@link GameTestWatchdog} that decides when a run is over its limit; the halt itself is checked by a run (docs/testing.md). */
class GameTestWatchdogTest {
    private static final long SECOND = 1_000_000_000L;

    @Test
    void noLimitGivenIsNoLimit() {
        assertEquals(0L, GameTestWatchdog.limitSeconds(null), "a run the build gave no limit");
        assertEquals(0L, GameTestWatchdog.limitSeconds(""));
        assertEquals(0L, GameTestWatchdog.limitSeconds("  "));
        assertEquals(0L, GameTestWatchdog.limitSeconds("0"), "0 is none, as the build says");
    }

    @Test
    void aLimitIsInSeconds() {
        assertEquals(1200L, GameTestWatchdog.limitSeconds("1200"));
        assertEquals(1800L, GameTestWatchdog.limitSeconds(" 1800 "));
    }

    @Test
    void aLimitNobodyMeantStopsTheRun() {
        assertThrows(IllegalArgumentException.class, () -> GameTestWatchdog.limitSeconds("-5"));
        assertThrows(IllegalArgumentException.class, () -> GameTestWatchdog.limitSeconds("soon"));
    }

    @Test
    void aRunIsOverAtItsLimitAndNotBefore() {
        assertFalse(GameTestWatchdog.expired(0, 99 * SECOND, 100), "a second short");
        assertTrue(GameTestWatchdog.expired(0, 100 * SECOND, 100), "exactly at the limit");
        assertTrue(GameTestWatchdog.expired(5 * SECOND, 105 * SECOND, 100), "counted from where it began");
        assertFalse(GameTestWatchdog.expired(5 * SECOND, 104 * SECOND, 100), "and not before that");
        assertFalse(GameTestWatchdog.expired(0, 1_000_000 * SECOND, 0), "no limit never ends a run");
    }

    /** A sleep that moves the clock on by a second, and fails the test, rather than looping for ever, if the watch never ends. */
    private static BooleanSupplier second(long[] clock, int[] sleeps) {
        return () -> {
            assertTrue(++sleeps[0] <= 100, "the watch never ended");
            clock[0] += SECOND;
            return true;
        };
    }

    @Test
    void theWatchEndsOnlyOncePastTheLimit() {
        long[] clock = {0};
        int[] sleeps = {0};
        assertTrue(GameTestWatchdog.watch(0, 5, () -> clock[0], second(clock, sleeps)));
        assertEquals(5, sleeps[0], "it slept up to the fifth second and no longer");
    }

    @Test
    void aWatchThatIsInterruptedGivesUpAtOnceAndReportsNoLimit() {
        int[] sleeps = {0};
        boolean over = GameTestWatchdog.watch(0, 5, () -> 0L, () -> {
            assertTrue(++sleeps[0] <= 100, "the watch spun on sleeps that fail at once");
            return false;
        });
        assertFalse(over, "it did not reach the limit");
        assertEquals(1, sleeps[0], "and it did not try again");
    }

    @Test
    void theClockStartsWhenTheJvmBeganNotWhenTheModLoaded() {
        long now = 500 * SECOND;
        long nowMillis = 1_800_000_000_000L;
        assertEquals(now - 18 * SECOND, GameTestWatchdog.startNanos(now, nowMillis, nowMillis - 18_000), "a JVM that began 18 s before the mod loaded");
        assertEquals(now, GameTestWatchdog.startNanos(now, nowMillis, 0), "a start the runtime can't give counts from now");
        assertEquals(now, GameTestWatchdog.startNanos(now, nowMillis, nowMillis + 5_000), "and so does one in the future");
    }

    @Test
    void aJvmThatBeganTwentySecondsAgoHasFiveLeftOfTwentyFive() {
        long[] clock = {100 * SECOND};
        int[] sleeps = {0};
        long began = GameTestWatchdog.startNanos(clock[0], 1_800_000_020_000L, 1_800_000_000_000L);
        assertTrue(GameTestWatchdog.watch(began, 25, () -> clock[0], second(clock, sleeps)));
        assertEquals(5, sleeps[0], "the 20 s before the mod loaded count");
    }

    @Test
    void theDumpSaysWhenItFiredAndWhenTheJvmBegan() {
        String header = GameTestWatchdog.header(1200, LocalTime.of(13, 45, 12), LocalTime.of(13, 25, 9));
        assertTrue(header.startsWith("VR_WATCHDOG at 13:45:12: "), header);
        assertTrue(header.contains("ran 1200 s"), header);
        assertTrue(header.contains("began at 13:25:09"), header);
    }

    @Test
    void aWatchWithNoLimitNeverSleeps() {
        long[] clock = {0};
        int[] sleeps = {0};
        assertFalse(GameTestWatchdog.watch(0, 0, () -> clock[0], second(clock, sleeps)));
        assertEquals(0, sleeps[0]);
    }
}
