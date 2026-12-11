package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The rest line of {@code debug held} ({@link HoldReadout#rest(int, int, String, String, long)}; the idea row n1201d-held-readout-rest). */
class HoldReadoutRestTest {
    @Test
    void aRestSaysItsAnswersAndWhenTheSafetySweepFalls() {
        assertEquals("  at rest: its sweep answered from its rest 37 times in a row, a safety sweep after 63 more (one in 100)",
                HoldReadout.rest(37, RestSweep.RECHECK, null, null, 0L));
        assertEquals("  at rest: its sweep answered from its rest 1 time in a row, a safety sweep after 99 more (one in 100)",
                HoldReadout.rest(1, RestSweep.RECHECK, null, null, 0L));
        assertEquals("  at rest: its sweep answered from its rest 100 times in a row, its next sweep is a safety sweep (one in 100)",
                HoldReadout.rest(RestSweep.RECHECK, RestSweep.RECHECK, null, null, 0L));
    }

    @Test
    void aFirstRestShortenedByItsIdSaysItsOwnLimit() {
        assertEquals("  at rest: its sweep answered from its rest 30 times in a row, a safety sweep after 7 more (one in 37)",
                HoldReadout.rest(30, 37, null, null, 0L));
        assertEquals("  at rest: its last sweep, made anew, moved it nowhere, so the next is answered from it; a safety sweep after 37 answers",
                HoldReadout.rest(0, 37, null, null, 0L));
        assertEquals("a safety sweep, after 37 answers in a row", RestSweep.endedSafety(37));
    }

    /**
     * n1210p-idea-held-stagger-safety: a rest not begun after a safety sweep gives as many answers, 1 to RECHECK, as bring its safety
     * sweep (the tick after its last answer) onto a game tick of the body's slot, its id modulo RECHECK, whenever it began; so 8 bodies
     * in a row, coming to rest on ticks a little apart, are swept anew on 8 ticks.
     */
    @Test
    void aRestNotBegunAfterASafetySweepEndsOnItsBodysSlot() {
        for (int id : new int[] {0, 37, 886, 887, -1, Integer.MAX_VALUE}) {
            for (long begun : new long[] {0L, 1L, 6L, 7L, 99L, 100L, 12_345_678L}) {
                int limit = RestSweep.slottedLimit(id, begun);
                org.junit.jupiter.api.Assertions.assertTrue(limit >= 1 && limit <= RestSweep.RECHECK, "limit " + limit + " for id " + id + " from " + begun);
                assertEquals(Math.floorMod(id, RestSweep.RECHECK), Math.floorMod(begun + limit + 1, RestSweep.RECHECK), "id " + id + " from " + begun);
            }
        }
        assertEquals(1, RestSweep.slottedLimit(2, 0L));
        assertEquals(RestSweep.RECHECK, RestSweep.slottedLimit(1, 0L));
        java.util.Set<Long> swept = new java.util.HashSet<>();
        java.util.Random random = new java.util.Random(1210);
        for (int id = 886; id < 886 + 8; id++) {
            long begun = 6 + random.nextInt(3);
            swept.add((begun + RestSweep.slottedLimit(id, begun) + 1) % RestSweep.RECHECK);
        }
        assertEquals(8, swept.size(), "8 bodies in a row shared a safety tick: " + swept);
    }

    @Test
    void aRestJustBegunIsAnsweredNext() {
        assertEquals("  at rest: its last sweep, made anew, moved it nowhere, so the next is answered from it; a safety sweep after 100 answers",
                HoldReadout.rest(0, RestSweep.RECHECK, null, null, 0L));
    }

    @Test
    void noRestSaysWhyAndHowTheLastOneEnded() {
        assertEquals("  not at rest, swept anew each move: " + Holds.NO_REST_MOVED, HoldReadout.rest(-1, RestSweep.RECHECK, Holds.NO_REST_MOVED, null, 0L));
        assertEquals("  not at rest, swept anew each move: " + Holds.NO_REST_MOVED + "; its last rest ended 12 ticks ago: " + RestSweep.ENDED_SPEED,
                HoldReadout.rest(-1, RestSweep.RECHECK, Holds.NO_REST_MOVED, RestSweep.ENDED_SPEED, 12L));
        assertEquals("  at rest: its sweep answered from its rest 3 times in a row, a safety sweep after 97 more (one in 100); its last rest ended 1 tick ago: "
                + RestSweep.ENDED_SAFETY, HoldReadout.rest(3, RestSweep.RECHECK, null, RestSweep.ENDED_SAFETY, 1L));
    }

    @Test
    void theSectionsARestReadsAreListedWithTheOneThatWokeTheLastMarked() {
        RestSweep.Woke woke = new RestSweep.Woke(true, 3, 14, -2, 7, 8);
        assertEquals(java.util.List.of("  sections its rest reads: 2 of its ship's blocks, 1 of the world's",
                "    ship's 3 14 -2: kept 8 sets, now 8 <- woke its last rest",
                "    ship's 3 15 -2: kept 0 sets, now 1",
                "    world's 3 14 -2: kept 5 sets, now loaded anew",
                "  its last rest woken by the ship's section 3 14 -2: kept 7 sets, 8 when it woke"),
                HoldReadout.sections(java.util.List.of(new RestSweep.Woke(true, 3, 14, -2, 8, 8), new RestSweep.Woke(true, 3, 15, -2, 0, 1),
                        new RestSweep.Woke(false, 3, 14, -2, 5, RestSweep.REPLACED)), woke));
    }

    @Test
    void noRestListsNoSectionsButStillTheOneThatWokeTheLast() {
        assertEquals(java.util.List.of(), HoldReadout.sections(null, null));
        assertEquals(java.util.List.of("  its last rest woken by the world's section 0 4 1: kept 2 sets, not loaded when it woke"),
                HoldReadout.sections(null, new RestSweep.Woke(false, 0, 4, 1, 2, RestSweep.NOT_LOADED)));
    }

    @Test
    void theRestsListCountsTheBodiesAtRestAndGivesEachItsRestLine() {
        assertEquals("No parked big body is held in void_reclaimer:deep_space", HoldReadout.restsHead("void_reclaimer:deep_space", 0, 0));
        assertEquals("1 parked big body held in void_reclaimer:deep_space: 0 at rest, 1 not", HoldReadout.restsHead("void_reclaimer:deep_space", 1, 0));
        assertEquals("8 parked big bodies held in void_reclaimer:deep_space: 5 at rest, 3 not", HoldReadout.restsHead("void_reclaimer:deep_space", 8, 5));
        assertEquals("Tess at 1.0 230.5 -3.3 in vr_test_709008: at rest: its sweep answered from its rest 37 times in a row, a safety sweep after 63 more (one in 100)",
                HoldReadout.restsLine("Tess", new net.minecraft.world.phys.Vec3(1.0, 230.5, -3.25), "vr_test_709008", HoldReadout.rest(37, RestSweep.RECHECK, null, null, 0L)));
    }

    @Test
    void theGroundLookAndThePushSayTheirOwnRests() {
        assertEquals("  its look for the ground: no rest kept (swept anew at each move its client sends)", HoldReadout.otherRest(HoldReadout.PROBE, -1));
        assertEquals("  its push out of the world's blocks: at rest, the next answered from it", HoldReadout.otherRest(HoldReadout.PUSH, 0));
        assertEquals("  its look for the ground: answered from its rest 1 time in a row", HoldReadout.otherRest(HoldReadout.PROBE, 1));
        assertEquals("  its push out of the world's blocks: answered from its rest 42 times in a row", HoldReadout.otherRest(HoldReadout.PUSH, 42));
    }
}
