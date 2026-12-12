package com.voidreclaimer.flight;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** What {@code debug speedcheck} says ({@link SpeedCheckStats}): the counts, the closest pass, the last pull back, and how long ago. */
class SpeedCheckStatsTest {
    @Test
    void aNewTrackerSaysNothingHappenedYet() {
        SpeedCheckStats stats = new SpeedCheckStats();
        assertEquals(0L, stats.checks());
        assertEquals(0L, stats.pullBacks());
        assertNull(stats.closest());
        assertNull(stats.lastPullBack());
        assertEquals(List.of("Speed check for Dev (since login or respawn): 0 checks, 0 pulled back",
                "  closest pass: none yet (a check needs a second of thruster flight)",
                "  last pull back: none",
                "  vanilla pull backs: none"), stats.lines("Dev", 1000));
    }

    @Test
    void passesAreCountedAndTheClosestIsKept() {
        SpeedCheckStats stats = new SpeedCheckStats();
        stats.record(5, 20, 20, 100, false);
        stats.record(15, 20, 20, 200, false);
        stats.record(10, 20, 20, 300, false);
        assertEquals(3L, stats.checks());
        assertEquals(0L, stats.pullBacks());
        assertEquals(15.0, stats.closest().moved(), 1.0E-9);
        assertEquals(200L, stats.closest().at());
        assertEquals(List.of("Speed check for Dev (since login or respawn): 3 checks, 0 pulled back",
                "  closest pass: 75% of the distance allowed (moved 15.0 of 20.0 blocks in 20 ticks), 7 s ago",
                "  last pull back: none",
                "  vanilla pull backs: none"), stats.lines("Dev", 340));
    }

    @Test
    void aPullBackIsCountedAndRememberedButIsNeverTheClosestPass() {
        SpeedCheckStats stats = new SpeedCheckStats();
        stats.record(10, 20, 20, 100, false);
        stats.record(30, 20, 20, 160, true);
        assertEquals(2L, stats.checks());
        assertEquals(1L, stats.pullBacks());
        assertEquals(10.0, stats.closest().moved(), 1.0E-9, "a pull back is not a pass");
        assertEquals(List.of("Speed check for Dev (since login or respawn): 2 checks, 1 pulled back",
                "  closest pass: 50% of the distance allowed (moved 10.0 of 20.0 blocks in 20 ticks), 5 s ago",
                "  last pull back: moved 30.0 of 20.0 blocks allowed in 20 ticks (150%), 2 s ago",
                "  vanilla pull backs: none"), stats.lines("Dev", 200));
    }

    @Test
    void aLaterPullBackReplacesTheLastOne() {
        SpeedCheckStats stats = new SpeedCheckStats();
        stats.record(30, 20, 20, 100, true);
        stats.record(25, 20, 20, 400, true);
        assertEquals(2L, stats.pullBacks());
        assertEquals(25.0, stats.lastPullBack().moved(), 1.0E-9);
        assertEquals(400L, stats.lastPullBack().at());
    }

    @Test
    void timeIsInSecondsThenMinutes() {
        SpeedCheckStats stats = new SpeedCheckStats();
        stats.record(10, 20, 20, 0, false);
        assertEquals("  closest pass: 50% of the distance allowed (moved 10.0 of 20.0 blocks in 20 ticks), 0 s ago", stats.lines("Dev", 19).get(1));
        assertEquals("  closest pass: 50% of the distance allowed (moved 10.0 of 20.0 blocks in 20 ticks), 119 s ago", stats.lines("Dev", 119 * 20).get(1));
        assertEquals("  closest pass: 50% of the distance allowed (moved 10.0 of 20.0 blocks in 20 ticks), 2 min ago", stats.lines("Dev", 120 * 20).get(1));
        assertEquals("  closest pass: 50% of the distance allowed (moved 10.0 of 20.0 blocks in 20 ticks), 0 s ago", stats.lines("Dev", -100).get(1), "a clock gone back is no negative time");
    }

    @Test
    void oneCheckIsSingularAndNoAllowanceIsNoShare() {
        SpeedCheckStats stats = new SpeedCheckStats();
        stats.record(1, 20, 20, 0, false);
        assertEquals("Speed check for Dev (since login or respawn): 1 check, 0 pulled back", stats.lines("Dev", 0).get(0));
        assertEquals(0.0, new SpeedCheckStats.Check(5, 0, 20, 0).share(), 0.0);
    }

    @Test
    void vanillasPullBacksAreCountedByKindAndHold() {
        SpeedCheckStats stats = new SpeedCheckStats();
        stats.recordVanilla(true, 15.2, false, 3, 100);
        stats.recordVanilla(false, 0.8, true, -1, 120);
        stats.recordVanilla(true, 12.0, false, -1, 140);
        assertEquals(2L, stats.tooQuick());
        assertEquals(1L, stats.wrongly());
        assertEquals(1L, stats.vanillaHeld());
        assertEquals(1L, stats.vanillaNearLetGo());
        assertEquals(0L, stats.pullBacks(), "vanilla's pull backs are not our speed check's");
        List<String> lines = stats.lines("Dev", 180);
        assertEquals(List.of("  vanilla pull backs: 3 (2 moved too quickly, 1 moved wrongly; 1 held, 1 within 40 ticks of a let-go)",
                "  last vanilla pull back: moved too quickly, 12.0 blocks off, never let go, 2 s ago"), lines.subList(3, 5));
    }

    @Test
    void theLastVanillaPullBackSaysHeldOrHowLongAfterALetGo() {
        SpeedCheckStats stats = new SpeedCheckStats();
        stats.recordVanilla(false, 0.83, true, 7, 100);
        assertEquals("  last vanilla pull back: moved wrongly, 0.8 blocks off, held, 0 s ago", stats.lines("Dev", 100).get(4));
        stats.recordVanilla(true, 15.24, false, 2, 100);
        assertEquals("  last vanilla pull back: moved too quickly, 15.2 blocks off, 2 ticks after a let-go, 0 s ago", stats.lines("Dev", 100).get(4));
        stats.recordVanilla(true, 11.0, false, 41, 100);
        assertEquals("  last vanilla pull back: moved too quickly, 11.0 blocks off, 41 ticks after a let-go, 0 s ago", stats.lines("Dev", 100).get(4));
        assertEquals(1L, stats.vanillaNearLetGo(), "41 ticks is past near a let-go");
        assertEquals(1L, stats.vanillaHeld());
    }

    @Test
    void nearALetGoIsUpToFortyTicksAndNotHeld() {
        assertEquals(true, new SpeedCheckStats.VanillaPullBack(true, 1, false, 0, 0).nearLetGo());
        assertEquals(true, new SpeedCheckStats.VanillaPullBack(true, 1, false, SpeedCheckStats.NEAR_LET_GO_TICKS, 0).nearLetGo());
        assertEquals(false, new SpeedCheckStats.VanillaPullBack(true, 1, false, SpeedCheckStats.NEAR_LET_GO_TICKS + 1, 0).nearLetGo());
        assertEquals(false, new SpeedCheckStats.VanillaPullBack(true, 1, false, -1, 0).nearLetGo());
        assertEquals(false, new SpeedCheckStats.VanillaPullBack(true, 1, true, 3, 0).nearLetGo(), "held is held, not let go");
    }

    @Test
    void windowsLetGoOffADriftAreCountedOnALineOfTheirOwn() {
        SpeedCheckStats stats = new SpeedCheckStats();
        assertFalse(stats.lines("Dev", 1000).stream().anyMatch(line -> line.contains("off a drift")), "no line before any");
        stats.recordExcused(400);
        stats.recordExcused(600);
        assertEquals(2, stats.excused());
        assertTrue(stats.lines("Dev", 1000).contains("  let go off a drift: 2 windows over the limit as the body slowed off a lost frame's speed"
                + " (the window restarted in the world), the last 20 s ago"));
    }
}
