package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.hull.MarkingGroup;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The marking wheel: the mouse over a cell points at it, every marking has a cell clear of the others, and all fit the smallest window. */
class MarkingWheelScreenTest {
    @Test
    void theMouseOnAKindOpensIt() {
        List<MarkingGroup> groups = List.of(MarkingGroup.values());
        for (int i = 0; i < groups.size(); i++) {
            int x = MarkingWheelScreen.x(i, groups.size(), MarkingWheelScreen.INNER);
            int y = MarkingWheelScreen.y(i, groups.size(), MarkingWheelScreen.INNER);
            for (MarkingGroup open : groups) {
                assertEquals(groups.get(i), MarkingWheelScreen.open(groups, open, x, y));
                assertEquals(open, MarkingWheelScreen.open(groups, open, 0, 0), "nothing at the middle");
                assertEquals(open, MarkingWheelScreen.open(groups, open, x * 3, y * 3), "the outer ring keeps the kind open");
            }
        }
    }

    @Test
    void theMouseOnAMarkingPointsAtIt() {
        for (int count = 1; count <= MarkingWheelScreen.MOST; count++) {
            int half = MarkingWheelScreen.cell(count) / 2;
            for (int i = 0; i < count; i++) {
                int x = MarkingWheelScreen.x(i, count, MarkingWheelScreen.RADIUS);
                int y = MarkingWheelScreen.y(i, count, MarkingWheelScreen.RADIUS);
                assertEquals(i, MarkingWheelScreen.pointed(count, x, y), count + ": " + i);
                assertTrue(Math.abs(x) + half <= 120 && Math.abs(y) + half <= 120, count + ": " + i + " is out of a window 240 high");
                for (int j = 0; j < i; j++) {
                    int apart = Math.max(Math.abs(x - MarkingWheelScreen.x(j, count, MarkingWheelScreen.RADIUS)), Math.abs(y - MarkingWheelScreen.y(j, count, MarkingWheelScreen.RADIUS)));
                    assertTrue(apart >= 2 * half, count + ": " + i + " lies on " + j);
                }
            }
        }
        assertEquals(-1, MarkingWheelScreen.pointed(26, 0, -MarkingWheelScreen.INNER), "a kind of many picks nothing by itself");
        assertEquals(0, MarkingWheelScreen.pointed(1, 0, -MarkingWheelScreen.INNER), "a kind of one is picked by pointing at it");
        assertEquals(-1, MarkingWheelScreen.pointed(0, 0, -MarkingWheelScreen.RADIUS), "a kind of none has nothing to point at");
    }

    @Test
    void aKindOfTooManyHasMorePages() {
        assertEquals(1, MarkingWheelScreen.pages(0));
        assertEquals(1, MarkingWheelScreen.pages(MarkingWheelScreen.MOST));
        assertEquals(2, MarkingWheelScreen.pages(MarkingWheelScreen.MOST + 1));
    }
}
