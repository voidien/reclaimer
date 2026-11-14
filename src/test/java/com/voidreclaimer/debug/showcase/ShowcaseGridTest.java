package com.voidreclaimer.debug.showcase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

class ShowcaseGridTest {
    private static final ShowcaseGrid GRID = ShowcaseGrid.WORLD;

    @Test
    void slotsSideBySideNeverShareABlockAndRowsNeither() {
        BoundingBox a = GRID.reserved(Wing.FACTORY, 0, 1);
        BoundingBox b = GRID.reserved(Wing.FACTORY, 1, 2);
        BoundingBox c = GRID.reserved(Wing.FACTORY, 3, 1);
        assertFalse(a.intersects(b) || b.intersects(c));
        assertEquals(a.maxX() + 1, b.minX());
        assertFalse(GRID.reserved(Wing.FACTORY, 0, 1).intersects(GRID.reserved(Wing.SHIPS, 0, 1)), "rows are apart");
    }

    @Test
    void anExhibitsDefaultRoomFitsItsSlot() {
        for (int span = 1; span <= 4; span++) {
            BlockPos anchor = GRID.anchor(Wing.SPACE, 5, span);
            BoundingBox room = Footprint.slot(span).at(anchor);
            BoundingBox reserved = GRID.reserved(Wing.SPACE, 5, span);
            assertTrue(reserved.isInside(room.minX(), room.minY(), room.minZ()) && reserved.isInside(room.maxX(), room.maxY(), room.maxZ()),
                    "span " + span + ": " + room + " in " + reserved);
        }
    }

    @Test
    void theShowcaseIsFarFromTheScenesAndTheGameTests() {
        BoundingBox last = GRID.reserved(Wing.EARTH, 60, 3);
        // The scenes sit at x 20 000 and beyond, the GameTests at x 12 000 to 400 000; the showcase stays at negative x.
        assertTrue(last.maxX() < 0 && GRID.hub().getX() < 0, "the showcase reaches " + last.maxX());
        assertTrue(GRID.origin().getY() - ShowcaseGrid.BELOW > -2032 && GRID.origin().getY() + ShowcaseGrid.ABOVE < 2031, "inside deep space's height");
        assertTrue(GRID.origin().getY() - ShowcaseGrid.BELOW > 64 + 160, "above every wreck of a world whose relics.heightRange is 160 (the setting before 2026-11-13, which the dev worlds keep); "
                + "in a newer world a wreck can lie in a slot, and the builder clears its slots first");
    }

    @Test
    void theHubIsWestOfEveryRowsFirstSlot() {
        assertTrue(GRID.hub().getX() < GRID.reserved(Wing.HUB, 0, 1).minX());
        assertEquals(GRID.origin().getZ(), GRID.hub().getZ());
    }
}
