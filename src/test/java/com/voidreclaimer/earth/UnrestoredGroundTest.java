package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Where a Spire in a restored sector says the ruin begins ({@code UnrestoredGround}, row n1123n-sector-edge-shown). */
class UnrestoredGroundTest {
    /** Sector 13 covers x -256 to -1 and z 256 to 511: the south edge of the planet, second column. */
    private static final int SECTOR = 13;

    @Test
    void theNearestEdgeOfARestoredSectorIsNamedWithItsDistance() {
        // The playtest's tower stood 20 blocks west of sector 14, which begins at x 0.
        assertEquals(new UnrestoredGround.Near(20, "east"), UnrestoredGround.from(-20, 480, sector -> sector == SECTOR));
        assertEquals(new UnrestoredGround.Near(57, "west"), UnrestoredGround.from(-200, 400, sector -> sector == SECTOR));
        assertEquals(new UnrestoredGround.Near(5, "north"), UnrestoredGround.from(-128, 260, sector -> sector == SECTOR));
    }

    @Test
    void aRestoredNeighbourIsPassedOver() {
        // With sector 14 restored too, east is 276 blocks off and north, sector 9, is 225.
        assertEquals(new UnrestoredGround.Near(225, "north"), UnrestoredGround.from(-20, 480, sector -> sector == SECTOR || sector == 14));
        // Only the sector across the corner is left of the three it touches: the way is the corner's.
        assertEquals(new UnrestoredGround.Near(14, "north_east"),
                UnrestoredGround.from(-10, 265, sector -> sector == SECTOR || sector == 14 || sector == 9 || sector == 12));
    }

    @Test
    void unrestoredGroundUnderfootIsNoDistance() {
        assertEquals(0, UnrestoredGround.from(-20, 480, sector -> false).blocks());
    }

    @Test
    void aWholePlanetRestoredHasNone() {
        assertNull(UnrestoredGround.from(-20, 480, sector -> true));
    }

    @Test
    void theEightWaysEachTakeTheirEighth() {
        assertEquals("north", UnrestoredGround.way(0, -5));
        assertEquals("north_east", UnrestoredGround.way(5, -5));
        assertEquals("east", UnrestoredGround.way(5, 0));
        assertEquals("south_east", UnrestoredGround.way(5, 5));
        assertEquals("south", UnrestoredGround.way(0, 5));
        assertEquals("south_west", UnrestoredGround.way(-5, 5));
        assertEquals("west", UnrestoredGround.way(-5, 0));
        assertEquals("north_west", UnrestoredGround.way(-5, -5));
        assertEquals("east", UnrestoredGround.way(10, 4), "a step mostly east");
        assertEquals("north_west", UnrestoredGround.way(-10, -6), "a step between west and north");
    }
}
