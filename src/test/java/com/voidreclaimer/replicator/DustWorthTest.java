package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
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

    /** The worths of {@code ways}, the same in the order given and in the other one. */
    @SafeVarargs
    private static Map<String, DustCost> eitherOrder(DustWorth.Way<String>... ways) {
        Map<String, DustCost> worths = DustWorth.worths(List.of(ways));
        assertEquals(worths, DustWorth.worths(List.of(ways).reversed()), "the order of the ways changed the answer");
        return worths;
    }

    @Test
    void aThingMadeOnlyFromItsOwnOtherShapesHasNoWorthAndCountsAsNone() {
        Map<String, DustCost> worths = eitherOrder(
                way("engine", 1, DustCost.of(2f, 0f, 0f, 0f), of(1, "motor"), of(4, "nugget")),
                way("motor", 1, DustCost.of(0f, 3f, 0f, 0f), of(2, "ingot"), of(1, "glass")),
                way("ingot", 1, DustCost.NONE, of(9, "nugget")),
                way("ingot", 9, DustCost.NONE, of(1, "block")),
                way("block", 1, DustCost.NONE, of(9, "ingot")),
                way("nugget", 9, DustCost.NONE, of(1, "ingot")));
        assertEquals(Set.of("motor", "engine"), worths.keySet(), "the three shapes have no worth, what needs them has");
        assertEquals(DustCost.of(0f, 3f, 0f, 0f), worths.get("motor"), "a motor is worth the rest of what it takes");
        assertEquals(DustCost.of(2f, 3f, 0f, 0f), worths.get("engine"), "what takes a motor counts the motor, not none");
    }

    @Test
    void aCircleWithAWayInFromDustIsWorthWhatThatWayCosts() {
        Map<String, DustCost> worths = eitherOrder(
                way("motor", 1, DustCost.of(0f, 3f, 0f, 0f), of(2, "ingot")),
                way("nugget", 9, DustCost.NONE, of(1, "ingot")),
                way("ingot", 9, DustCost.NONE, of(1, "block")),
                way("block", 1, DustCost.NONE, of(9, "ingot")),
                way("ingot", 1, DustCost.of(9f, 0f, 0f, 0f)));
        assertEquals(9f, worths.get("ingot").total(), 1e-4f);
        assertEquals(81f, worths.get("block").total(), 1e-3f);
        assertEquals(1f, worths.get("nugget").total(), 1e-4f);
        assertEquals(21f, worths.get("motor").total(), 1e-4f);
    }

    @Test
    void aCircleThatWaitsOnAnotherCircleGetsItsPriceOnceThatOneCountsAsNone() {
        // The hull and its painted shape go round too, but the hull has a way in through the ingot.
        Map<String, DustCost> worths = eitherOrder(
                way("hull", 1, DustCost.NONE, of(1, "painted")),
                way("painted", 1, DustCost.NONE, of(1, "hull")),
                way("hull", 2, DustCost.of(4f, 0f, 0f, 0f), of(1, "ingot")),
                way("ingot", 9, DustCost.NONE, of(1, "block")),
                way("block", 1, DustCost.NONE, of(9, "ingot")));
        assertEquals(Set.of("hull", "painted"), worths.keySet());
        assertEquals(2f, worths.get("hull").total(), 1e-6f);
        assertEquals(2f, worths.get("painted").total(), 1e-6f);
    }

    @Test
    void aWayThatLeavesACircleOutDoesNotUndercutAWorthFoundWithoutIt() {
        Map<String, DustCost> worths = eitherOrder(
                way("relay", 1, DustCost.of(5f, 0f, 0f, 0f), of(4, "ingot")),
                way("relay", 1, DustCost.of(20f, 0f, 0f, 0f)),
                way("mast", 1, DustCost.of(1f, 0f, 0f, 0f), of(1, "relay"), of(1, "ingot")),
                way("ingot", 9, DustCost.NONE, of(1, "block")),
                way("block", 1, DustCost.NONE, of(9, "ingot")));
        assertEquals(20f, worths.get("relay").total(), 1e-6f, "its price in dust alone stands");
        assertEquals(21f, worths.get("mast").total(), 1e-6f);
    }

    @Test
    void aLongChainListedLastFirstIsPricedAndNotTakenForACircle() {
        List<DustWorth.Way<String>> ways = new ArrayList<>();
        for (int i = 3 * DustWorth.MOST_ROUNDS; i > 0; i--) {
            ways.add(way("step" + i, 1, DustCost.NONE, of(1, "step" + (i - 1))));
        }
        ways.add(way("step0", 1, DustCost.of(5f, 0f, 0f, 0f)));
        assertEquals(5f, DustWorth.worths(ways).get("step" + 3 * DustWorth.MOST_ROUNDS).total(), 1e-4f);
    }
}
