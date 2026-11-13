package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.dust.DustData;
import org.junit.jupiter.api.Test;

class NeverCriterionTest {
    @Test
    void isNeverReachedByLookingWhateverThePlayerHas() {
        assertFalse(MilestoneCriteria.Never.INSTANCE.isReached(MilestoneContext.of(DustData.EMPTY)));
        assertFalse(MilestoneCriteria.Never.INSTANCE.isReached(new MilestoneContext(DustData.EMPTY, 1_000_000, Float.MAX_VALUE, 4)));
    }

    @Test
    void theMonolithsLogIsAMilestoneCodeGrantsBetweenFirstGreenAndRestoration() {
        var milestone = Milestones.BUILTIN.get(Milestones.MONOLITH_RISEN);
        assertTrue(milestone.criterion() instanceof MilestoneCriteria.Never, "only the raising of a Monolith grants it: " + milestone.criterion());
        assertTrue(milestone.order() > Milestones.BUILTIN.get(Milestones.FIRST_GREEN).order(), "a Monolith stands on healed ground, so after the first sector");
        assertTrue(milestone.order() < Milestones.BUILTIN.get(Milestones.RESTORATION).order());
    }

    @Test
    void aMilestoneNothingCanReachByLookingIsADiscoveryTheObjectivesPanelDoesNotListAsAGoal() {
        assertTrue(MilestoneProgress.discovery(MilestoneCriteria.Never.INSTANCE));
        assertEquals(MilestoneCriteria.Never.CODEC, MilestoneCriteria.Never.INSTANCE.codec());
    }
}
