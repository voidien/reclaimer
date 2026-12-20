package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.milestone.MilestoneContext;
import com.voidreclaimer.dust.DustData;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The milestone criterion {@code discovered}: a kind of discovery found, so Codex pages gate on it (exploration plan, item 10). */
class DiscoveredCriterionTest {
    private static final ResourceLocation COMET = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "comet");
    private static final ResourceLocation WRECK = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "rogue_wreck");

    private static MilestoneContext found(ResourceLocation... types) {
        return MilestoneContext.of(DustData.EMPTY).withDiscovered(Set.of(types));
    }

    @Test
    void reachedOnlyOnceThatKindIsFound() {
        MilestoneCriteria.Discovered comet = new MilestoneCriteria.Discovered(COMET);
        assertFalse(comet.isReached(found()));
        assertFalse(comet.isReached(found(WRECK)));
        assertTrue(comet.isReached(found(WRECK, COMET)));
    }

    /** A context made without finds has none; the finds are kept when the reached milestones or the Dyson counts are set. */
    @Test
    void anOlderContextHasNoneAndTheFindsAreKept() {
        assertFalse(new MilestoneCriteria.Discovered(COMET).isReached(MilestoneContext.of(DustData.EMPTY)));
        assertEquals(Set.of(COMET), found(COMET).withReached(Set.of()).discovered());
        assertEquals(Set.of(COMET), found(COMET).withDysonTrusses(3).discovered());
        assertEquals(Set.of(COMET), found(COMET).withDysonLaunched(4).discovered());
    }

    /** A bare id is ours, as every id in our files. */
    @Test
    void aBareIdIsOurs() {
        var json = com.google.gson.JsonParser.parseString("{\"discovery_type\":\"comet\"}");
        MilestoneCriteria.Discovered read = MilestoneCriteria.Discovered.CODEC.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(COMET, read.discoveryType());
    }

    /** A find is a discovery, not a goal: the Objectives panel leaves it to be found, inside {@code all_of} too. */
    @Test
    void theObjectivesPanelLeavesItToBeFound() {
        assertTrue(MilestoneProgress.discovery(new MilestoneCriteria.Discovered(COMET)));
        assertTrue(MilestoneProgress.discovery(new MilestoneCriteria.AllOf(java.util.List.of(new MilestoneCriteria.Discovered(COMET)))));
    }
}
