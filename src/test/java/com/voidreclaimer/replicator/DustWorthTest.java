package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The worth in dust alone of what recipes make ({@link DustWorth#worths}), by its cheapest way, with names standing in for items. */
class DustWorthTest {
    @SafeVarargs
    private static DustWorth.Way<String> way(String made, int count, DustCost dust, DustWorth.Input<String>... inputs) {
        return new DustWorth.Way<>(made, count, dust, List.of(inputs));
    }

    private static DustWorth.Input<String> of(int count, String... anyOf) {
        return new DustWorth.Input<>(List.of(anyOf), count);
    }

    @Test
    void aPriceInDustAloneIsSharedByWhatItMakes() {
        Map<String, DustCost> worths = DustWorth.worths(List.of(way("hull", 8, DustCost.of(6f, 2f, 0f, 0f))));
        assertEquals(0.75f, worths.get("hull").get(com.voidreclaimer.dust.DustKinds.METALLIC), 1e-6f);
        assertEquals(0.25f, worths.get("hull").get(com.voidreclaimer.dust.DustKinds.SILICATE), 1e-6f);
    }

    @Test
    void theCheapestWayCountsAndAnInputCarriesItsOwnWorth() {
        // The hull two ways: dust alone (1.0 a block), or dust and two plates at 1 each (0.75 a block).
        Map<String, DustCost> worths = DustWorth.worths(List.of(
                way("plate", 1, DustCost.of(1f, 0f, 0f, 0f)),
                way("hull", 8, DustCost.of(6f, 2f, 0f, 0f)),
                way("hull", 8, DustCost.of(2f, 2f, 0f, 0f), of(2, "plate")),
                // A slab, two cut from a hull; a painted hull, eight from eight and a dye no recipe makes.
                way("slab", 2, DustCost.NONE, of(1, "hull")),
                way("cyan", 8, DustCost.NONE, of(8, "hull"), of(1, "dye"))));
        assertEquals(0.75f, worths.get("hull").total(), 1e-6f);
        assertEquals(0.375f, worths.get("slab").total(), 1e-6f);
        assertEquals(0.75f, worths.get("cyan").total(), 1e-6f, "a dye no recipe makes counts as none");
        assertFalse(worths.containsKey("dye"));
    }

    @Test
    void aTagCountsItsCheapestKnownItem() {
        Map<String, DustCost> worths = DustWorth.worths(List.of(
                way("plate", 1, DustCost.of(1f, 0f, 0f, 0f)),
                way("sheet", 1, DustCost.of(3f, 0f, 0f, 0f)),
                way("grating", 8, DustCost.of(2f, 0f, 0f, 0f), of(1, "sheet", "plate", "modded_plate"))));
        assertEquals(3f / 8f, worths.get("grating").total(), 1e-6f);
    }

    @Test
    void aWayWaitsForAnInputStillToBePricedAndALoopOnItselfGivesNothing() {
        // Listed before what it takes: the frame waits a round for the hull.
        Map<String, DustCost> worths = DustWorth.worths(List.of(
                way("truss", 2, DustCost.NONE, of(1, "frame")),
                way("frame", 6, DustCost.NONE, of(3, "hull")),
                way("hull", 4, DustCost.of(4f, 0f, 0f, 0f)),
                way("a", 1, DustCost.NONE, of(1, "b")),
                way("b", 1, DustCost.NONE, of(1, "a"))));
        assertEquals(0.5f, worths.get("frame").total(), 1e-6f);
        assertEquals(0.25f, worths.get("truss").total(), 1e-6f);
        assertFalse(worths.containsKey("a") || worths.containsKey("b"), "a loop with no way in is worth nothing known");
    }

    @Test
    void aLoopThatMakesMoreThanItTakesStopsAndNeverGoesBelowNothing() {
        Map<String, DustCost> worths = DustWorth.worths(List.of(
                way("a", 1, DustCost.of(1f, 0f, 0f, 0f)),
                way("b", 2, DustCost.NONE, of(1, "a")),
                way("a", 1, DustCost.NONE, of(1, "b"))));
        assertTrue(worths.get("a").total() >= 0f && worths.get("a").total() < 1f, "the loop lowered it, and stopped: " + worths.get("a"));
    }
}
