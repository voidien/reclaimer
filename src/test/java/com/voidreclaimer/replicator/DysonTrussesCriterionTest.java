package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.dust.DustData;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DysonTrussesCriterionTest {
    private static MilestoneContext with(long trusses) {
        return MilestoneContext.of(DustData.EMPTY).withDysonTrusses(trusses);
    }

    @Test
    void reachedFromItsCountUpward() {
        MilestoneCriteria.DysonTrusses one = new MilestoneCriteria.DysonTrusses(1);
        assertFalse(one.isReached(with(0)));
        assertTrue(one.isReached(with(1)));
        assertTrue(one.isReached(with(5_000_000_000L)));
        assertFalse(new MilestoneCriteria.DysonTrusses(50).isReached(with(49)));
    }

    /** A context made without a truss count has none, and the count is kept when the reached milestones are set. */
    @Test
    void anOlderContextHasNoTrussesAndTheCountIsKept() {
        assertFalse(new MilestoneCriteria.DysonTrusses(1).isReached(MilestoneContext.of(DustData.EMPTY)));
        assertEquals(3L, with(3).withReached(Set.of()).dysonTrusses());
    }

    /**
     * The first truss comes between tier 2 and tier 3, and waits for tier 2, so its objective shows only then. Read from the generated
     * files, which are what the game loads (the built-in map needs a started game).
     */
    @Test
    void theFirstTrussMilestoneSitsBetweenTheTiers() throws Exception {
        com.google.gson.JsonObject first = milestone("first_truss");
        int order = first.get("order").getAsInt();
        assertTrue(order > milestone("dyson_tier_2").get("order").getAsInt() && order < milestone("dyson_tier_3").get("order").getAsInt(), "order " + order);
        String criterion = first.get("criterion").toString();
        assertTrue(criterion.contains("\"type\":\"void_reclaimer:milestone_reached\",\"milestone\":\"void_reclaimer:dyson_tier_2\""), "it waits for tier 2: " + criterion);
        assertTrue(criterion.contains("\"type\":\"void_reclaimer:dyson_trusses\",\"count\":1"), "it asks for one truss: " + criterion);
    }

    private static com.google.gson.JsonObject milestone(String name) throws Exception {
        try (java.io.Reader in = new java.io.InputStreamReader(DysonTrussesCriterionTest.class.getResourceAsStream(
                "/data/void_reclaimer/void_reclaimer/milestone/" + name + ".json"), java.nio.charset.StandardCharsets.UTF_8)) {
            return com.google.gson.JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
