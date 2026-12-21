package com.voidreclaimer.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RespawnCardsTest {
    @Test
    void pipsShowChargesOutOfTheMaximum() {
        assertEquals("●●○", RespawnCards.pips(2, 3));
        assertEquals("○○○", RespawnCards.pips(0, 3));
        assertEquals("●●●", RespawnCards.pips(3, 3));
    }

    @Test
    void pipsClampOutOfRangeValues() {
        assertEquals("●●●", RespawnCards.pips(9, 3));
        assertEquals("○○", RespawnCards.pips(-4, 2));
        assertEquals("", RespawnCards.pips(1, -1));
    }

    /** The death screen's cards: 28 px tall with a 4 px gap, from y 90 to 4 px above the bottom of the shortest screen, 240 px. */
    private static final int ROOM = 240 - 4 - 90;

    @Test
    void cardsThatFitAllShow() {
        assertEquals(4, RespawnCards.shown(4, ROOM, 28, 4, 12));
        assertEquals(1, RespawnCards.shown(1, ROOM, 28, 4, 12));
        assertEquals(0, RespawnCards.shown(0, ROOM, 28, 4, 12));
    }

    @Test
    void cardsThatDontFitLeaveRoomForTheMoreButton() {
        int shown = RespawnCards.shown(9, ROOM, 28, 4, 12);
        assertEquals(4, shown);
        assertTrue(shown * 32 + 12 <= ROOM, "the more button runs off the screen");
        // One card too many and the last slot goes to the button.
        assertEquals(4, RespawnCards.shown(5, ROOM, 28, 4, 12));
        // At any height the button fits under the cards, unless the screen is too short for even one card and the button.
        for (int room = 32 + 12; room <= 400; room++) {
            int fitting = RespawnCards.shown(9, room, 28, 4, 12);
            if (fitting < 9) {
                assertTrue(fitting * 32 + 12 <= room, "the more button runs off a screen with " + room + " px of room");
            }
        }
        // A screen too short for even one card and the button still shows one, so the list can be paged.
        assertEquals(1, RespawnCards.shown(9, 20, 28, 4, 12));
    }

    @Test
    void pagingReachesEveryCardThenGoesBackToTheFirst() {
        // 9 cards, 3 at a time: 0-2, 3-5, 6-8, then the first again.
        assertEquals(3, RespawnCards.nextPage(0, 9, 3));
        assertEquals(6, RespawnCards.nextPage(3, 9, 3));
        assertEquals(0, RespawnCards.nextPage(6, 9, 3));
        // 8 cards: the last page ends on the last card rather than showing a gap.
        assertEquals(5, RespawnCards.nextPage(3, 8, 3));
        assertEquals(0, RespawnCards.nextPage(5, 8, 3));
    }

    @Test
    void theWheelStopsAtTheEnds() {
        assertEquals(0, RespawnCards.scrolled(0, -1, 9, 3));
        assertEquals(1, RespawnCards.scrolled(0, 1, 9, 3));
        assertEquals(6, RespawnCards.scrolled(6, 1, 9, 3));
        assertEquals(0, RespawnCards.scrolled(0, 1, 2, 3));
    }

    @Test
    void blocksIsTheRoundedStraightLineDistance() {
        assertEquals(5, RespawnCards.blocks(3, 4, 0));
        assertEquals(0, RespawnCards.blocks(0.2, 0.1, 0.1));
        assertEquals(173, RespawnCards.blocks(100, 100, 100));
    }

    @Test
    void oneBlockAwayReadsInTheSingular() {
        assertEquals("screen.void_reclaimer.respawn.distance_one", RespawnCards.distanceKey(1));
        assertEquals("screen.void_reclaimer.respawn.distance", RespawnCards.distanceKey(0));
        assertEquals("screen.void_reclaimer.respawn.distance", RespawnCards.distanceKey(2));
        assertEquals("screen.void_reclaimer.respawn.distance", RespawnCards.distanceKey(56_569));
    }

    @Test
    void theWreckLineShowsOnlyForAWreckAndReadsOneStackInTheSingular() {
        assertEquals(java.util.Optional.empty(), RespawnCards.wreckLineKey(0), "no wreck, no line");
        assertEquals(java.util.Optional.of("screen.void_reclaimer.respawn.wreck_line_one"), RespawnCards.wreckLineKey(1));
        assertEquals(java.util.Optional.of("screen.void_reclaimer.respawn.wreck_line"), RespawnCards.wreckLineKey(2));
        assertEquals(java.util.Optional.of("screen.void_reclaimer.respawn.wreck_line"), RespawnCards.wreckLineKey(42));
    }

    @Test
    void theNoLinkLineShowsOnlyForAWreckWithoutTheHudLink() {
        assertEquals(java.util.Optional.of("screen.void_reclaimer.respawn.no_link"), RespawnCards.noLinkLineKey(3, false),
                "a wreck and no Link: no marker will lead back, so say it");
        assertEquals(java.util.Optional.empty(), RespawnCards.noLinkLineKey(3, true), "with the Link the death marker shows");
        assertEquals(java.util.Optional.empty(), RespawnCards.noLinkLineKey(0, false), "no wreck, nothing to lead back to");
    }

    @Test
    void aRebuildKeepsTheChoiceWhileItsCardCanStillBeChosen() {
        assertEquals("core b", RespawnCards.kept("core b", java.util.List.of("spawn", "core a", "core b"), "spawn"));
        assertEquals("spawn", RespawnCards.kept("core b", java.util.List.of("spawn", "core a"), "spawn"), "a core that lost its last charge");
        assertEquals("spawn", RespawnCards.kept("spawn", java.util.List.of(), "spawn"));
    }
}
