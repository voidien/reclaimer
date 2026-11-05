package com.voidreclaimer.debug.showcase.ships;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** The hatches room's layout: every door fills a hole in its shell, nothing is placed twice, and the lights hang inside it touching. */
class HatchRoomTest {
    @Test
    void theDoorsAreTheSizesTheLabelSays() {
        assertEquals(12, HatchRoom.SLIDING.size());
        assertEquals(9, HatchRoom.IRIS.size());
        assertEquals(4, HatchRoom.SLIDING.stream().mapToInt(BlockPos::getX).distinct().count());
        assertEquals(3, HatchRoom.SLIDING.stream().mapToInt(BlockPos::getY).distinct().count());
    }

    @Test
    void everyOpeningIsAHoleInTheShell() {
        for (BlockPos at : HatchRoom.openings()) {
            assertTrue(HatchRoom.onShell(at), at + " is not on the shell");
        }
        Set<BlockPos> plate = new HashSet<>(HatchRoom.plate());
        HatchRoom.openings().forEach(at -> assertTrue(!plate.contains(at), at + " is plated over"));
    }

    @Test
    void nothingIsPlacedTwice() {
        List<BlockPos> all = new ArrayList<>(HatchRoom.plate());
        all.addAll(HatchRoom.openings());
        all.addAll(HatchRoom.STRIPS);
        all.addAll(HatchRoom.LAMPS);
        assertEquals(all.size(), new HashSet<>(all).size());
    }

    @Test
    void theSlidingDoorHasWallToSlideInto() {
        int west = HatchRoom.SLIDING.stream().mapToInt(BlockPos::getX).min().orElseThrow();
        Set<BlockPos> plate = new HashSet<>(HatchRoom.plate());
        for (BlockPos at : HatchRoom.SLIDING) {
            for (int step = 1; step <= 4; step++) {
                BlockPos into = new BlockPos(west - step, at.getY(), at.getZ());
                assertTrue(plate.contains(into), "the door slides out of the wall at " + into);
            }
        }
    }

    @Test
    void theLightsHangInsideInOneTouchingRow() {
        List<BlockPos> row = new ArrayList<>(HatchRoom.STRIPS);
        row.addAll(HatchRoom.LAMPS);
        row.forEach(at -> assertTrue(!HatchRoom.onShell(at), at + " is in the shell"));
        assertEquals(row.size(), row.stream().mapToInt(BlockPos::getX).distinct().count());
        int min = row.stream().mapToInt(BlockPos::getX).min().orElseThrow();
        int max = row.stream().mapToInt(BlockPos::getX).max().orElseThrow();
        assertEquals(row.size() - 1, max - min);
    }
}
