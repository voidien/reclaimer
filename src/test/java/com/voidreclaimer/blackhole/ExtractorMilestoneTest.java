package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Who a Matter Extractor's first drawing pass gives Drawn from the Dark (the owner's answer on row {@code n1130w-first-draw-who}): a player
 * near the extractor, or one within the pull of the black hole it works, wherever that is; no one else.
 */
class ExtractorMilestoneTest {
    @Test
    void aPlayerNearTheExtractorGetsIt() {
        assertTrue(ExtractorMilestone.gets(0, false), "beside it");
        assertTrue(ExtractorMilestone.gets(ExtractorMilestone.NEAR, false), "at the edge of near");
    }

    @Test
    void aPlayerWithinItsBlackHolesPullGetsItHoweverFar() {
        assertTrue(ExtractorMilestone.gets(ExtractorMilestone.NEAR + 1, true), "just past near, in the pull");
        assertTrue(ExtractorMilestone.gets(10_000, true), "far off, in the pull");
    }

    @Test
    void aPlayerNeitherNearNorInThePullDoesNot() {
        assertFalse(ExtractorMilestone.gets(ExtractorMilestone.NEAR + 0.01, false), "just past near");
        assertFalse(ExtractorMilestone.gets(10_000, false), "far off");
    }
}
