package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DebugMarkersTest {
    @Test
    void everyKindOfMarkHasAFakeOne() {
        Set<MarkerShape> shown = new HashSet<>();
        for (DebugMarkers.Spot spot : DebugMarkers.SPOTS) {
            shown.add(spot.shape());
        }
        assertEquals(new HashSet<>(MarkerShape.KINDS), shown, "a new kind of mark needs a fake one in DebugMarkers.SPOTS");
    }

    @Test
    void everyKindShowsBothInViewAndAtTheEdge() {
        for (MarkerShape kind : MarkerShape.KINDS) {
            // A dust cloud's and a gate's pair is not both: one of the two ways is enough where the kind has a single mark.
            long total = DebugMarkers.SPOTS.stream().filter(spot -> spot.shape() == kind).count();
            long edge = DebugMarkers.SPOTS.stream().filter(spot -> spot.shape() == kind && spot.edge()).count();
            assertTrue(total >= 1, kind + " has no fake mark");
            if (total >= 2) {
                assertTrue(edge >= 1 && edge < total, kind + " has several fake marks but not one in view and one at the edge");
            }
        }
    }

    @Test
    void theSpotsSitWhereTheyAreSaidToBe() {
        for (DebugMarkers.Spot spot : DebugMarkers.SPOTS) {
            if (spot.edge()) {
                assertTrue(Math.abs(spot.yaw()) >= 70 || Math.abs(spot.pitch()) >= 50, spot + " is called an edge mark but would be in view");
            } else {
                assertTrue(Math.abs(spot.yaw()) <= 40 && Math.abs(spot.pitch()) <= 25, spot + " is called in view but would be at the edge");
            }
        }
    }

    @Test
    void aWreckSaysWhichKindItIs() {
        Set<String> variants = new HashSet<>();
        for (DebugMarkers.Spot spot : DebugMarkers.SPOTS) {
            if (spot.shape() == MarkerShape.WRECK) {
                variants.add(spot.variant());
            }
        }
        assertEquals(Set.of("wreck", "shell", "home"), variants, "the Wreck Finder marks wrecks, shells and home, three colours of one shape");
    }

    @Test
    void theTopCrowdIsLabelledMarksAtTheTopEdgeAndJustUnderIt() {
        long edge = DebugMarkers.TOP_SPOTS.stream().filter(spot -> spot.edge() && spot.pitch() >= 50).count();
        long under = DebugMarkers.TOP_SPOTS.stream().filter(spot -> !spot.edge() && spot.pitch() >= 20 && spot.pitch() <= 25).count();
        assertTrue(DebugMarkers.TOP_SPOTS.size() >= 6, "the top crowd has " + DebugMarkers.TOP_SPOTS.size() + " marks");
        assertTrue(edge >= 3 && under >= 3, edge + " pinned to the top edge and " + under + " just under it");
        assertEquals(DebugMarkers.TOP_SPOTS.size(), edge + under, "a top mark is neither pinned to the top nor just under it");
        for (DebugMarkers.Spot spot : DebugMarkers.TOP_SPOTS) {
            assertTrue(Math.abs(spot.yaw()) <= 10, spot + " is not close to straight ahead");
            assertTrue(spot.shape() != MarkerShape.ROCK && spot.shape() != MarkerShape.BURN, spot + " has no distance label");
        }
    }
}
