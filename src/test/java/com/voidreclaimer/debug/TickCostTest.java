package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class TickCostTest {
    private static final double EPS = 1.0E-9;

    /** Two ticks: "big" runs twice in the first and not at all in the second, "small" once in each. */
    private static TickCost.Tally twoTicks() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add("big", 3_000_000L);
        tally.add("big", 1_000_000L);
        tally.add("small", 500_000L);
        tally.endTick(10_000_000L);
        tally.add("small", 1_500_000L);
        tally.endTick(20_000_000L);
        return tally;
    }

    @Test
    void aHandlersMeanIsOverEveryTickAndItsWorstIsItsSlowestTick() {
        List<TickCost.Row> rows = twoTicks().rows();
        assertEquals(2, rows.size());
        TickCost.Row big = rows.get(0);
        assertEquals("big", big.name());
        assertEquals(2.0, big.meanMs(), EPS, "4 ms in two ticks");
        assertEquals(4.0, big.worstMs(), EPS, "both calls of the first tick");
        assertEquals(1.0, big.callsPerTick(), EPS);
        TickCost.Row small = rows.get(1);
        assertEquals(1.0, small.meanMs(), EPS);
        assertEquals(1.5, small.worstMs(), EPS);
    }

    @Test
    void theLargestMeanComesFirstThenTheWorstTickThenTheName() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add("c", 1_000_000L);
        tally.add("b", 1_000_000L);
        tally.add("a", 2_000_000L);
        tally.endTick(5_000_000L);
        tally.add("c", 1_000_000L);
        tally.add("b", 1_000_000L);
        tally.endTick(5_000_000L);
        tally.add("d", 2_000_000L);
        tally.endTick(5_000_000L);
        // a, b and c each have 2 ms in all; c's and b's worst tick is 1 ms, a's and d's 2 ms; d has the same mean as a.
        tally.add("e", 9_000_000L);
        tally.endTick(5_000_000L);
        assertEquals(List.of("e", "a", "d", "b", "c"), tally.rows().stream().map(TickCost.Row::name).toList());
    }

    @Test
    void theReportSaysTheWholeTickEachHandlerAndTheOnesThatDidNotRun() {
        List<String> lines = twoTicks().lines(List.of("small", "idle", "big", "asleep"));
        assertEquals(List.of(
                "Tick cost over 2 ticks: the whole tick 15.000 ms mean, 20.000 ms worst; the 2 handlers timed 3.000 ms mean",
                "  big: 2.000 ms mean, 4.000 ms worst, 1.0 calls a tick",
                "  small: 1.000 ms mean, 1.500 ms worst, 1.0 calls a tick",
                "Not run in these ticks: idle, asleep"), lines);
    }

    @Test
    void anEmptyTallySaysNothingRan() {
        assertEquals(List.of("Tick cost over 0 ticks: the whole tick 0.000 ms mean, 0.000 ms worst; the 0 handlers timed 0.000 ms mean",
                "Not run in these ticks: x"), new TickCost.Tally().lines(List.of("x")));
    }

    @Test
    void theHeldBodiesAreCountedATickBesideTheHeldTravelRow() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add(TickCost.HELD_TRAVEL, 2_000_000L);
        tally.add("other", 1_000_000L);
        tally.countHeld(5, 2, 1, 0);
        tally.endTick(4_000_000L);
        tally.add(TickCost.HELD_TRAVEL, 2_000_000L);
        tally.countHeld(4, 2, 2, 1);
        tally.endTick(4_000_000L);
        List<String> lines = tally.lines(List.of(TickCost.HELD_TRAVEL, "other"));
        assertEquals(List.of(
                "Tick cost over 2 ticks: the whole tick 4.000 ms mean, 4.000 ms worst; the 2 handlers timed 2.500 ms mean",
                "  space/hold/Holds.travel: 2.000 ms mean, 2.000 ms worst, 1.0 calls a tick",
                "    held bodies: 4.5 mobs and shells a tick, 2.0 of them parked big bodies; 1.5 players a tick, 0.5 of them parked big bodies",
                "  other: 0.500 ms mean, 1.000 ms worst, 0.5 calls a tick"), lines);
    }

    @Test
    void heldPlayersAloneAreCountedAfterTheRows() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add("other", 1_000_000L);
        tally.countHeld(0, 0, 1, 1);
        tally.endTick(2_000_000L);
        List<String> lines = tally.lines(List.of("other"));
        assertEquals(List.of(
                "Tick cost over 1 ticks: the whole tick 2.000 ms mean, 2.000 ms worst; the 1 handlers timed 1.000 ms mean",
                "  other: 1.000 ms mean, 1.000 ms worst, 1.0 calls a tick",
                "  held bodies: 0.0 mobs and shells a tick, 0.0 of them parked big bodies; 1.0 players a tick, 1.0 of them parked big bodies"), lines);
    }

    @Test
    void withNoBodyHeldThereIsNoHeldLine() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add("other", 1_000_000L);
        tally.countHeld(0, 0, 0, 0);
        tally.endTick(2_000_000L);
        assertEquals(2, tally.lines(List.of("other")).size());
    }

    @Test
    void onlyOurBlockEntityTypesGetARowAndEveryEntityTypeDoes() {
        assertEquals("block entity void_reclaimer:solar_panel", TickCost.blockEntityRowName("void_reclaimer:solar_panel"));
        assertNull(TickCost.blockEntityRowName("minecraft:furnace"));
        assertNull(TickCost.blockEntityRowName("create:mechanical_bearing"));
        assertNull(TickCost.blockEntityRowName("void_reclaimer_test:solar_panel"), "only our own namespace, not one that starts like it");
        assertEquals("entity minecraft:item", TickCost.entityRowName("minecraft:item"));
        assertEquals("entity void_reclaimer:body_host", TickCost.entityRowName("void_reclaimer:body_host"));
    }

    @Test
    void theRowsByTypeStandInBlocksOfTheirOwnUnderTheHandlersAndOutOfTheirSum() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add("handler", 1_000_000L);
        tally.add(TickCost.entityRowName("minecraft:item"), 500_000L);
        tally.add(TickCost.entityRowName("minecraft:item"), 500_000L);
        tally.add(TickCost.blockEntityRowName("void_reclaimer:solar_panel"), 250_000L);
        tally.add(TickCost.entityRowName("minecraft:pig"), 3_000_000L);
        tally.add(TickCost.blockEntityRowName("void_reclaimer:helm"), 2_000_000L);
        tally.endTick(10_000_000L);
        List<String> lines = tally.lines(List.of("handler", "idle"));
        assertEquals(List.of(
                "Tick cost over 1 ticks: the whole tick 10.000 ms mean, 10.000 ms worst; the 1 handlers timed 1.000 ms mean",
                "  handler: 1.000 ms mean, 1.000 ms worst, 1.0 calls a tick",
                "Not run in these ticks: idle",
                "Our block entities by type, 2 types, 2.250 ms mean (a handler above run inside one is in both):",
                "  block entity void_reclaimer:helm: 2.000 ms mean, 2.000 ms worst, 1.0 calls a tick",
                "  block entity void_reclaimer:solar_panel: 0.250 ms mean, 0.250 ms worst, 1.0 calls a tick",
                "Entities by type, with their passengers, 2 types, 4.000 ms mean (a handler above run inside one is in both):",
                "  entity minecraft:pig: 3.000 ms mean, 3.000 ms worst, 1.0 calls a tick",
                "  entity minecraft:item: 1.000 ms mean, 1.000 ms worst, 2.0 calls a tick"), lines);
    }

    @Test
    void theRestLineIsTheWholeTickLessSableTheHandlersOutsideTheTypeRowsAndTheTypeRows() {
        TickCost.Tally tally = new TickCost.Tally();
        tally.add("handler", 1_000_000L);
        tally.add(TickCost.ZERO_GRAVITY, 400_000L);
        tally.add(TickCost.HELM, 300_000L);
        tally.add(TickCost.entityRowName("minecraft:item"), 2_000_000L);
        tally.add(TickCost.blockEntityRowName("void_reclaimer:helm"), 500_000L);
        tally.endTick(10_000_000L);
        tally.add("handler", 1_000_000L);
        tally.endTick(6_000_000L);
        List<String> lines = tally.lines(List.of("handler"), 0.75);
        assertEquals(tally.lines(List.of("handler")), lines.subList(0, lines.size() - 1));
        // Whole 8.000; handlers outside the rows by type: "handler" 1.000 (ZeroGravity and the Helm are inside the type rows);
        // block entities 0.250, entities 1.000, Sable 0.750: 8 - 0.75 - 1 - 0.25 - 1 = 5.000.
        assertEquals("The rest of the server tick, what no row names (vanilla's own work, other mods', Sable's beyond its physics step, our "
                + "untimed handlers): 5.000 ms mean = the whole 8.000 - Sable's physics 0.750 - 1 handlers outside the rows by type 1.000 - "
                + "our block entities 0.250 - entities 1.000", lines.get(lines.size() - 1));
    }

    @Test
    void anEmptyTallyHasNoRestLine() {
        assertEquals(new TickCost.Tally().lines(List.of("a")), new TickCost.Tally().lines(List.of("a"), 1.0));
    }

    @Test
    void sablesPhysicsIsTheMeanOfTheLastTicksAskedForOrOfAllWhenFewer() {
        ShipCost.Window window = new ShipCost.Window();
        window.add(10_000_000L, 4_000_000L, 1);
        window.add(10_000_000L, 2_000_000L, 1);
        window.add(10_000_000L, 1_000_000L, 1);
        assertEquals(1.5, window.physicsMeanOfLast(2), 1e-9);
        assertEquals(7.0 / 3.0, window.physicsMeanOfLast(50), 1e-9);
        assertEquals(0.0, new ShipCost.Window().physicsMeanOfLast(5), 1e-9);
        for (int i = 0; i < ShipCost.Window.SIZE; i++) {
            window.add(1L, 500_000L, 1);
        }
        window.add(1L, 3_000_000L, 1);
        assertEquals((3.0 + 0.5) / 2.0, window.physicsMeanOfLast(2), 1e-9);
    }
}
