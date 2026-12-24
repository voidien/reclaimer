package com.voidreclaimer.earth;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** How {@code debug portal landings} words where a ship was put. */
class PortalLandingsTest {
    @Test
    void aMoveIsSaidFromTheShipsOwnWayIn() {
        // Arriving south, the right hand is west.
        assertEquals("3 to the right and 8 further out of the spot before the gate", PortalLandings.moved(new BlockPos(-3, 0, 8), Direction.SOUTH));
        assertEquals("3 to the left of the spot before the gate", PortalLandings.moved(new BlockPos(3, 0, 0), Direction.SOUTH));
        assertEquals("5 to the right and 2 further out of the spot before the gate", PortalLandings.moved(new BlockPos(2, 0, 5), Direction.EAST));
        assertEquals("4 further out of the spot before the gate", PortalLandings.moved(new BlockPos(0, 0, -4), Direction.NORTH));
    }
}
