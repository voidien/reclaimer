package com.voidreclaimer.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Mk II's drift line (docs/design/ui.md, "HUD Link Mk II: navigation"): where momentum takes a body in 5, 10 and 30 seconds. */
class DriftPathTest {
    private static final Vec3 FEET = new Vec3(100, 50, -20);
    private static final Vec3 EYE = FEET.add(0, 1.6, 0);

    @Test
    void theStopsAreWhereTheBodyIsAfter5And10And30Seconds() {
        List<DriftPath.Stop> stops = DriftPath.stops(FEET, new Vec3(0, 0, 2), EYE, 1000);
        assertEquals(List.of(5, 10, 30), stops.stream().map(DriftPath.Stop::seconds).toList());
        assertEquals(List.of(FEET.add(0, 0, 10), FEET.add(0, 0, 20), FEET.add(0, 0, 60)), stops.stream().map(DriftPath.Stop::at).toList());
    }

    @Test
    void theLineRunsFromClearOfTheBodyToTheLastStop() {
        assertEquals(List.of(FEET.add(1.5, 0, 0), FEET.add(120, 0, 0)), DriftPath.line(FEET, new Vec3(4, 0, 0)));
        assertTrue(DriftPath.line(FEET, new Vec3(0.05, 0, 0)).isEmpty(), "30 seconds of it stay inside the body's clear room");
    }

    @Test
    void aStopInsideTheBodyOrPastTheFarPlaneIsLeftOut() {
        assertEquals(List.of(10, 30), DriftPath.stops(FEET, new Vec3(0, 0, 0.2), EYE, 1000).stream().map(DriftPath.Stop::seconds).toList());
        assertEquals(List.of(5, 10), DriftPath.stops(FEET, new Vec3(0, 0, 10), EYE, 200).stream().map(DriftPath.Stop::seconds).toList());
    }

    @Test
    void textsThatWouldLieOverEachOtherAreLeftOutAndTheRestStandOnTurns() {
        // From the eyes, the way ahead at speed: the stops run together at the horizon.
        List<DriftPath.Stop> fast = DriftPath.stops(FEET, new Vec3(0, 0, 20), EYE, 5000);
        assertEquals(List.of(true, false, false), fast.stream().map(DriftPath.Stop::text).toList());
        // From the side, each has its own place.
        List<DriftPath.Stop> side = DriftPath.stops(FEET, new Vec3(0, 0, 2), FEET.add(40, 0, 20), 1000);
        assertEquals(List.of(true, true, true), side.stream().map(DriftPath.Stop::text).toList());
        assertTrue(side.get(0).right());
        assertFalse(side.get(1).right());
        assertTrue(side.get(2).right());
    }

    @Test
    void aTextLooksAsTallNearAsFar() {
        assertEquals(2 * DriftPath.textSize(EYE.add(0, 0, 40), EYE), DriftPath.textSize(EYE.add(0, 0, 80), EYE), 1e-9);
    }
}
