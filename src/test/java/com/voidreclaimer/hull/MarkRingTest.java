package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Landing circle markings laid in a square become one circle, in whatever order they go on. */
class MarkRingTest {
    private record At(int x, int y) {}

    private final Map<At, MarkRing> floor = new HashMap<>();

    /** As MarkingBlockEntity does it. */
    private void put(int x, int y) {
        floor.put(new At(x, y), MarkRing.ALONE);
        MarkRing place = MarkRing.square((across, down) -> floor.get(new At(x + across, y + down)));
        if (place == null) {
            return;
        }
        for (int down = 0; down < place.wide(); down++) {
            for (int across = 0; across < place.wide(); across++) {
                floor.put(new At(x - place.across() + across, y - place.down() + down), new MarkRing(place.wide(), across, down));
            }
        }
    }

    private void assertCircle(int left, int top, int wide, String when) {
        for (int y = 0; y < wide; y++) {
            for (int x = 0; x < wide; x++) {
                assertEquals(new MarkRing(wide, x, y), floor.get(new At(left + x, top + y)), when);
            }
        }
    }

    @Test
    void aSquareLaidInAnyOrderIsOneCircle() {
        Random random = new Random(1225);
        for (int wide = 1; wide <= MarkRing.WIDEST; wide++) {
            for (int round = 0; round < 20; round++) {
                floor.clear();
                List<At> all = new ArrayList<>();
                for (int i = 0; i < wide * wide; i++) {
                    all.add(new At(i % wide, i / wide));
                }
                if (round > 0) {
                    Collections.shuffle(all, random);
                }
                all.forEach(at -> put(at.x, at.y));
                assertCircle(0, 0, wide, wide + " wide, round " + round);
            }
        }
    }

    @Test
    void aFinishedCircleIsNotCutByItsNeighbour() {
        for (int i = 0; i < 9; i++) {
            put(i % 3, i / 3);
        }
        for (int i = 0; i < 9; i++) {
            put(3 + i % 3, i / 3);
        }
        assertCircle(0, 0, 3, "the first");
        assertCircle(3, 0, 3, "and one touching it");
    }

    /** Three in a row along any side of a circle fill a square with two thirds of it, which is not theirs to take. */
    @Test
    void aRowAlongAnySideTakesNothingFromACircle() {
        for (int side = 0; side < 4; side++) {
            floor.clear();
            for (int i = 0; i < 9; i++) {
                put(i % 3, i / 3);
            }
            for (int i = 0; i < 3; i++) {
                int out = side < 2 ? 3 : -1;
                put(side % 2 == 0 ? out : i, side % 2 == 0 ? i : out);
            }
            assertCircle(0, 0, 3, "side " + side);
        }
    }

    @Test
    void oneTakenOffAndPutBackMakesItWhole() {
        for (int i = 0; i < 25; i++) {
            put(i % 5, i / 5);
        }
        floor.remove(new At(4, 1));
        put(5, 1);
        assertEquals(MarkRing.ALONE, floor.get(new At(5, 1)), "beside a circle with a gap");
        put(4, 1);
        assertCircle(0, 0, 5, "put back");
    }

    @Test
    void aPlaceSavedWrongStandsAlone() {
        assertEquals(new MarkRing(9, 8, 0), MarkRing.of(9, 8, 0));
        for (MarkRing wrong : List.of(MarkRing.of(0, 0, 0), MarkRing.of(10, 0, 0), MarkRing.of(3, 3, 0), MarkRing.of(3, 0, -1))) {
            assertEquals(MarkRing.ALONE, wrong);
        }
        assertNull(MarkRing.square((across, down) -> null));
    }
}
