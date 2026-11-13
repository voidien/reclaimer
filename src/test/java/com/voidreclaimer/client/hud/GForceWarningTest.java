package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** The G-force warning's rule (G-force, step 4c): the share of the nearer limit, its level, the edge's strength and when the tone sounds. */
public class GForceWarningTest {
    @Test
    void theShareIsTheNearerLimits() {
        assertEquals(0.75, GForceWarning.share(7.5, 10, 3, 30), 1e-9, "the held load nearer");
        assertEquals(0.8, GForceWarning.share(2, 10, 24, 30), 1e-9, "a spike nearer the instant limit");
        assertEquals(0.0, GForceWarning.share(0, 10, 0, 30), 1e-9);
    }

    @Test
    void noLimitOrABadNumberCountsForNothing() {
        assertEquals(0.0, GForceWarning.share(50, 0, 50, 0), 1e-9, "a limit of 0 is none known");
        assertEquals(0.0, GForceWarning.share(50, Double.POSITIVE_INFINITY, 50, Double.NaN), 1e-9);
        assertEquals(0.0, GForceWarning.share(Double.NaN, 10, Double.POSITIVE_INFINITY, 30), 1e-9);
        assertEquals(0.0, GForceWarning.share(-5, 10, -5, 30), 1e-9);
    }

    @Test
    void theLevelsAreSeventyPercentAndTheLimit() {
        assertEquals(GForceWarning.NONE, GForceWarning.level(0.69));
        assertEquals(GForceWarning.CAUTION, GForceWarning.level(0.7));
        assertEquals(GForceWarning.CAUTION, GForceWarning.level(0.99));
        assertEquals(GForceWarning.CRITICAL, GForceWarning.level(1.0));
        assertEquals(GForceWarning.CRITICAL, GForceWarning.level(3.0));
    }

    @Test
    void theEdgeGrowsFromCautionToTheLimit() {
        assertEquals(0.0, GForceWarning.edge(0.69), 1e-9);
        assertEquals(GForceWarning.EDGE_LEAST, GForceWarning.edge(0.7), 1e-9, "visible as soon as it warns");
        assertEquals(1.0, GForceWarning.edge(1.0), 1e-9);
        assertEquals(1.0, GForceWarning.edge(5.0), 1e-9, "no stronger past the limit");
        assertEquals(0.0, GForceWarning.edge(Double.NaN), 1e-9);
        double half = GForceWarning.edge(0.85);
        assertEquals((GForceWarning.EDGE_LEAST + 1.0) / 2, half, 1e-9);
    }

    @Test
    void eachLevelSoundsOnceAsItIsReached() {
        GForceWarning warning = new GForceWarning();
        assertEquals(GForceWarning.NONE, warning.note(0.5));
        assertEquals(GForceWarning.CAUTION, warning.note(0.72));
        assertEquals(GForceWarning.NONE, warning.note(0.8), "not again while it stays near");
        assertEquals(GForceWarning.CRITICAL, warning.note(1.05));
        assertEquals(GForceWarning.NONE, warning.note(1.2));
        assertEquals(GForceWarning.CRITICAL, warning.sounded());
    }

    @Test
    void ridingTheLineDoesNotChime() {
        GForceWarning warning = new GForceWarning();
        assertEquals(GForceWarning.CAUTION, warning.note(0.7));
        for (double share : new double[] {0.69, 0.71, 0.65, 0.7, 0.61}) {
            assertEquals(GForceWarning.NONE, warning.note(share), "share " + share + " is not clear of the line");
        }
        assertEquals(GForceWarning.NONE, warning.note(0.55), "clear: re-armed");
        assertEquals(GForceWarning.CAUTION, warning.note(0.7));
    }

    @Test
    void theCriticalToneRearmsUnderNinetyPercent() {
        GForceWarning warning = new GForceWarning();
        warning.note(1.0);
        assertEquals(GForceWarning.NONE, warning.note(0.95), "still near the limit");
        assertEquals(GForceWarning.NONE, warning.note(1.0));
        assertEquals(GForceWarning.NONE, warning.note(0.85), "back to caution, whose tone has sounded");
        assertEquals(GForceWarning.CRITICAL, warning.note(1.0), "the limit again after falling back");
    }

    @Test
    void aSpikeStraightToTheLimitSoundsTheCriticalTone() {
        GForceWarning warning = new GForceWarning();
        assertEquals(GForceWarning.CRITICAL, warning.note(1.4), "a crash skips caution");
        assertEquals(GForceWarning.NONE, warning.note(0.75), "caution's tone is not owed on the way down");
    }

    @Test
    void resetSilencesIt() {
        GForceWarning warning = new GForceWarning();
        warning.note(1.2);
        warning.reset();
        assertEquals(GForceWarning.NONE, warning.sounded());
        assertEquals(GForceWarning.CRITICAL, warning.note(1.2));
    }
}
