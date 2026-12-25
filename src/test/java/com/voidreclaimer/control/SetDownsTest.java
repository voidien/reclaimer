package com.voidreclaimer.control;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Where a block with an id went as its ship was set down ({@link SetDownMoves}): by its id and its old place together, later moves followed. */
class SetDownsTest {
    private static final UUID ID = new UUID(7L, 9L);
    private static final BlockPos PLOT = new BlockPos(20_000_000, 100, 20_000_000);
    private static final BlockPos STATION = new BlockPos(20_004_096, 100, 20_000_000);
    private static final BlockPos WORLD = new BlockPos(200, 80, 0);

    private final SetDownMoves moves = new SetDownMoves();

    @Test
    void aBlockIsFollowedFromItsOldPlaceOnly() {
        moves.put(ID, PLOT, WORLD);
        assertEquals(WORLD, moves.follow(ID, PLOT));
        assertNull(moves.follow(ID, PLOT.above()), "a copy of it at another place of the plot");
        assertNull(moves.follow(new UUID(7L, 10L), PLOT), "another ship's block at the same place of a plot used again");
    }

    @Test
    void aShipDockedAndItsStationSetDownIsFollowedToTheEnd() {
        moves.put(ID, PLOT, STATION);
        moves.put(ID, STATION, WORLD);
        assertEquals(WORLD, moves.follow(ID, PLOT));
    }

    @Test
    void theNewestMoveFromAPlaceCountsAndARingOfMovesEnds() {
        moves.put(ID, PLOT, STATION);
        moves.put(ID, PLOT, WORLD);
        assertEquals(WORLD, moves.follow(ID, PLOT));
        moves.put(ID, WORLD, PLOT);
        assertEquals(PLOT, moves.follow(ID, PLOT), "eight steps round a ring of two");
    }

    @Test
    void theOldestMoveGoesPastTheMost() {
        for (int i = 0; i <= SetDownMoves.MOST; i++) {
            moves.put(ID, PLOT.above(i), WORLD.above(i));
        }
        assertNull(moves.follow(ID, PLOT));
        assertEquals(WORLD.above(1), moves.follow(ID, PLOT.above(1)));
    }

    /** Saved and read back, the moves are the same, their order too: the oldest is still the first to go. */
    @Test
    void theMovesOutliveASave() {
        for (int i = 0; i < SetDownMoves.MOST; i++) {
            moves.put(ID, PLOT.above(i), WORLD.above(i));
        }
        SetDownMoves back = SetDownMoves.load(moves.save(new CompoundTag(), null), null);
        assertFalse(back.isDirty(), "read, not changed");
        assertEquals(WORLD, back.follow(ID, PLOT));
        back.put(ID, STATION, WORLD);
        assertNull(back.follow(ID, PLOT), "the oldest");
        assertEquals(WORLD.above(1), back.follow(ID, PLOT.above(1)));
        assertNull(SetDownMoves.load(new CompoundTag(), null).follow(ID, PLOT), "an empty file");
    }
}
