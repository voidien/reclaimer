package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.dust.DustData;
import java.util.Set;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

/** The swarm's logs: satellites launched ever, worn-out ones too (the owner's answers of 2026-12-06, rows n1206f-swarm-log-*). */
class DysonLaunchedCriterionTest {
    private static MilestoneContext with(long launched) {
        return MilestoneContext.of(DustData.EMPTY).withDysonLaunched(launched);
    }

    @Test
    void reachedFromItsCountUpward() {
        MilestoneCriteria.DysonLaunched hundred = new MilestoneCriteria.DysonLaunched(100);
        assertFalse(hundred.isReached(with(99)));
        assertTrue(hundred.isReached(with(100)));
        assertTrue(hundred.isReached(with(5_000_000_000L)));
    }

    /** A context made without the count has none; the count is kept when the reached milestones or the trusses are set. */
    @Test
    void anOlderContextHasNoneAndTheCountIsKept() {
        assertFalse(new MilestoneCriteria.DysonLaunched(1).isReached(MilestoneContext.of(DustData.EMPTY)));
        assertEquals(7L, with(7).withReached(Set.of()).dysonLaunched());
        assertEquals(7L, with(7).withDysonTrusses(3).dysonLaunched());
        assertEquals(3L, with(7).withDysonTrusses(3).dysonTrusses());
    }

    @Test
    void itsObjectiveLineCountsTowardTheLog() {
        var parts = MilestoneProgress.parts(new MilestoneCriteria.DysonLaunched(250), with(120), ObjectivesTest.NAMES, null);
        assertEquals(1, parts.size());
        TranslatableContents line = (TranslatableContents) parts.get(0).line().getContents();
        assertEquals("objective.void_reclaimer.satellites_launched", line.getKey());
        assertEquals(java.util.List.of(120L, 250L), java.util.List.of(line.getArgs()));
        assertEquals(120f / 250f, parts.get(0).share(), 1e-6f);
    }

    /**
     * The three logs, at their counts and orders, each waiting for the one before and the first for tier 2, so none is an objective
     * before tier 2 is reached: as the generated files the game loads say.
     */
    @Test
    void theThreeLogsAskForTheirCounts() throws Exception {
        int[] counts = {100, 250, 500};
        int[] orders = {56, 62, 104};
        String[] after = {"dyson_tier_2", "dyson_swarm_100", "dyson_swarm_250"};
        for (int i = 0; i < 3; i++) {
            com.google.gson.JsonObject log = milestone("dyson_swarm_" + counts[i]);
            assertEquals(orders[i], log.get("order").getAsInt(), "the order of the " + counts[i] + " log");
            String criterion = log.get("criterion").toString();
            assertTrue(criterion.contains("{\"type\":\"void_reclaimer:dyson_launched\",\"count\":" + counts[i] + "}"), criterion);
            assertTrue(criterion.contains("{\"type\":\"void_reclaimer:milestone_reached\",\"milestone\":\"void_reclaimer:" + after[i] + "\"}"), criterion);
        }
    }

    private static com.google.gson.JsonObject milestone(String name) throws Exception {
        try (java.io.Reader in = new java.io.InputStreamReader(DysonLaunchedCriterionTest.class.getResourceAsStream(
                "/data/void_reclaimer/void_reclaimer/milestone/" + name + ".json"), java.nio.charset.StandardCharsets.UTF_8)) {
            return com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
