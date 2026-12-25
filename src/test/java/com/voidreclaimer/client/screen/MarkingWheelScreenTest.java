package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.hull.Marking;
import org.junit.jupiter.api.Test;

/** The marking wheel: the mouse over a cell points at it, every marking has a cell clear of the others, and all fit the smallest window. */
class MarkingWheelScreenTest {
    @Test
    void theMouseOnAKindOpensIt() {
        Marking.Group[] groups = Marking.Group.values();
        for (int i = 0; i < groups.length; i++) {
            int x = MarkingWheelScreen.x(i, groups.length, MarkingWheelScreen.INNER);
            int y = MarkingWheelScreen.y(i, groups.length, MarkingWheelScreen.INNER);
            for (Marking.Group open : groups) {
                assertEquals(groups[i], MarkingWheelScreen.open(open, x, y));
                assertEquals(open, MarkingWheelScreen.open(open, 0, 0), "nothing at the middle");
                assertEquals(open, MarkingWheelScreen.open(open, x * 3, y * 3), "the outer ring keeps the kind open");
            }
        }
    }

    @Test
    void theMouseOnAMarkingPointsAtIt() {
        for (Marking.Group group : Marking.Group.values()) {
            int count = group.markings().size();
            int half = MarkingWheelScreen.cell(count) / 2;
            for (int i = 0; i < count; i++) {
                int x = MarkingWheelScreen.x(i, count, MarkingWheelScreen.RADIUS);
                int y = MarkingWheelScreen.y(i, count, MarkingWheelScreen.RADIUS);
                assertEquals(i, MarkingWheelScreen.pointed(group, x, y), group + " " + i);
                assertTrue(Math.abs(x) + half <= 120 && Math.abs(y) + half <= 120, group + " " + i + " is out of a window 240 high");
                for (int j = 0; j < i; j++) {
                    int apart = Math.max(Math.abs(x - MarkingWheelScreen.x(j, count, MarkingWheelScreen.RADIUS)), Math.abs(y - MarkingWheelScreen.y(j, count, MarkingWheelScreen.RADIUS)));
                    assertTrue(apart >= 2 * half, group + ": " + i + " lies on " + j);
                }
            }
        }
        assertEquals(-1, MarkingWheelScreen.pointed(Marking.Group.LETTERS, 0, -MarkingWheelScreen.INNER), "a kind of many picks nothing by itself");
        assertEquals(0, MarkingWheelScreen.pointed(Marking.Group.LANDING, 0, -MarkingWheelScreen.INNER), "a kind of one is picked by pointing at it");
    }
}
