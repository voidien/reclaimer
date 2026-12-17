package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.shipcam.ScreenRules.Rect;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** How Video Screens join and come apart ({@link ScreenRules}). */
class ScreenRulesTest {
    @Test
    void twoScreensSideBySideJoinAlongAWholeEdge() {
        assertEquals(new Rect(0, 0, 2, 1), ScreenRules.merge(new Rect(0, 0, 1, 1), new Rect(1, 0, 1, 1)));
        assertEquals(new Rect(0, 0, 2, 1), ScreenRules.merge(new Rect(1, 0, 1, 1), new Rect(0, 0, 1, 1)), "either way round");
        assertEquals(new Rect(3, 4, 2, 3), ScreenRules.merge(new Rect(3, 4, 2, 2), new Rect(3, 6, 2, 1)), "one above the other");
        assertNull(ScreenRules.merge(new Rect(0, 0, 2, 1), new Rect(0, 1, 1, 1)), "half an edge makes no rectangle");
        assertNull(ScreenRules.merge(new Rect(0, 0, 1, 1), new Rect(1, 1, 1, 1)), "corners touching");
        assertNull(ScreenRules.merge(new Rect(0, 0, 1, 1), new Rect(2, 0, 1, 1)), "a gap between");
    }

    @Test
    void aJoinedScreenIsAtMostEightWideAndSixHigh() {
        assertEquals(new Rect(0, 0, 8, 6), ScreenRules.merge(new Rect(0, 0, 7, 6), new Rect(7, 0, 1, 6)));
        assertNull(ScreenRules.merge(new Rect(0, 0, 8, 1), new Rect(8, 0, 1, 1)), "a ninth across");
        assertNull(ScreenRules.merge(new Rect(0, 0, 1, 6), new Rect(0, 6, 1, 1)), "a seventh up");
        assertTrue(ScreenRules.fits(new Rect(0, 0, ScreenRules.MOST_WIDE, ScreenRules.MOST_HIGH)));
        assertFalse(ScreenRules.fits(new Rect(0, 0, 0, 1)));
    }

    @Test
    void aBrokenMiddleScreenLeavesTheFewestRectanglesTheCutGives() {
        Rect rect = new Rect(10, 20, 3, 3);
        Set<Long> standing = all(rect);
        standing.remove(ScreenRules.key(11, 21));
        List<Rect> pieces = ScreenRules.pieces(rect, standing);
        assertEquals(List.of(new Rect(10, 20, 3, 1), new Rect(10, 21, 1, 2), new Rect(12, 21, 1, 2), new Rect(11, 22, 1, 1)), pieces);
        assertEquals(8, pieces.stream().mapToInt(Rect::area).sum(), "every screen standing is in one piece");
    }

    @Test
    void aWholeRectangleIsOnePieceAndANewOneOnlyWhatStands() {
        Rect rect = new Rect(-4, 0, 4, 2);
        assertEquals(List.of(rect), ScreenRules.pieces(rect, all(rect)));
        Set<Long> standing = all(rect);
        standing.add(ScreenRules.key(5, 5));
        assertEquals(List.of(rect), ScreenRules.pieces(rect, standing), "a screen outside the rectangle is not cut into it");
        assertEquals(List.of(), ScreenRules.pieces(rect, Set.of()));
        Set<Long> leftColumnGone = all(rect);
        leftColumnGone.remove(ScreenRules.key(-4, 0));
        leftColumnGone.remove(ScreenRules.key(-4, 1));
        assertEquals(List.of(new Rect(-3, 0, 3, 2)), ScreenRules.pieces(rect, leftColumnGone));
    }

    @Test
    void theFeedOfTwoJoiningScreensIsTheOneThatHasOneOrTheBiggerOnes() {
        assertEquals(7, ScreenRules.joinedFeed(CameraRules.NO_ID, 4, 7, 1));
        assertEquals(7, ScreenRules.joinedFeed(7, 1, CameraRules.NO_ID, 4));
        assertEquals(9, ScreenRules.joinedFeed(7, 1, 9, 4), "the bigger screen's");
        assertEquals(7, ScreenRules.joinedFeed(7, 2, 9, 2), "on a tie, the first's");
        assertEquals(CameraRules.NO_ID, ScreenRules.joinedFeed(CameraRules.NO_ID, 1, CameraRules.NO_ID, 1));
    }

    @Test
    void zeroOrBelowIsNoFeed() {
        assertEquals(CameraRules.NO_ID, ScreenRules.feed(0));
        assertEquals(CameraRules.NO_ID, ScreenRules.feed(-3));
        assertEquals(12, ScreenRules.feed(12));
    }

    private static Set<Long> all(Rect rect) {
        Set<Long> cells = new HashSet<>();
        for (int[] cell : rect.cells()) {
            cells.add(ScreenRules.key(cell[0], cell[1]));
        }
        return cells;
    }
}
