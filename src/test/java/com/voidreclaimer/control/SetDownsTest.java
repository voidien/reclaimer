package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** Where a block with an id went as its ship was set down ({@link SetDowns.Moves}): by its id and its old place together, later moves followed. */
class SetDownsTest {
    private static final UUID ID = new UUID(7L, 9L);
    private static final BlockPos PLOT = new BlockPos(20_000_000, 100, 20_000_000);
    private static final BlockPos STATION = new BlockPos(20_004_096, 100, 20_000_000);
    private static final BlockPos WORLD = new BlockPos(200, 80, 0);

    private final SetDowns.Moves moves = new SetDowns.Moves();

    @Test
    void aBlockIsFollowedFromItsOldPlaceOnly() {
        moves.put("space", ID, PLOT, WORLD);
        assertEquals(WORLD, moves.follow("space", ID, PLOT));
        assertNull(moves.follow("space", ID, PLOT.above()), "a copy of it at another place of the plot");
        assertNull(moves.follow("space", new UUID(7L, 10L), PLOT), "another ship's block at the same place of a plot used again");
        assertNull(moves.follow("earth", ID, PLOT), "the same place in another level");
    }

    @Test
    void aShipDockedAndItsStationSetDownIsFollowedToTheEnd() {
        moves.put("space", ID, PLOT, STATION);
        moves.put("space", ID, STATION, WORLD);
        assertEquals(WORLD, moves.follow("space", ID, PLOT));
    }

    @Test
    void theNewestMoveFromAPlaceCountsAndARingOfMovesEnds() {
        moves.put("space", ID, PLOT, STATION);
        moves.put("space", ID, PLOT, WORLD);
        assertEquals(WORLD, moves.follow("space", ID, PLOT));
        moves.put("space", ID, WORLD, PLOT);
        assertEquals(PLOT, moves.follow("space", ID, PLOT), "eight steps round a ring of two");
    }

    @Test
    void theOldestMoveGoesPastTheMost() {
        for (int i = 0; i <= SetDowns.MOST; i++) {
            moves.put("space", ID, PLOT.above(i), WORLD.above(i));
        }
        assertNull(moves.follow("space", ID, PLOT));
        assertEquals(WORLD.above(1), moves.follow("space", ID, PLOT.above(1)));
    }
}
