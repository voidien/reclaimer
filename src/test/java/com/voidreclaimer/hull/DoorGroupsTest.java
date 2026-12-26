package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class DoorGroupsTest {
    /** A grid of cells x + 100 y, joined to their four neighbours inside a w x h door. */
    private static List<Integer> neighbours(int cell, int w, int h) {
        int x = cell % 100;
        int y = cell / 100;
        List<Integer> out = new ArrayList<>();
        if (x > 0) out.add(cell - 1);
        if (x < w - 1) out.add(cell + 1);
        if (y > 0) out.add(cell - 100);
        if (y < h - 1) out.add(cell + 100);
        return out;
    }

    @Test
    void aDoorFindsEveryTouchingBlockOnce() {
        List<Integer> door = DoorGroups.flood(0, cell -> neighbours(cell, 4, 2), DoorGroups.MOST);
        assertEquals(8, door.size());
        assertEquals(8, door.stream().distinct().count());
        assertEquals(0, door.get(0), "the block asked about comes first");
    }

    @Test
    void noDoorJoinsMoreThanSixteenBySixteen() {
        List<Integer> door = DoorGroups.flood(0, cell -> neighbours(cell, 20, 20), DoorGroups.MOST);
        assertEquals(256, door.size());
    }

    @Test
    void aDoorSlidesItsWholeWidth() {
        assertEquals(4, DoorGroups.extent(List.of(10, 11, 12, 13, 10, 13)));
        assertEquals(1, DoorGroups.extent(List.of(5)));
    }

    @Test
    void aWideDoorTakesLongerButNotForeverAndSpeedScalesIt() {
        assertEquals(DoorGroups.FASTEST, DoorGroups.duration(1, 1f), 1e-6);
        assertTrue(DoorGroups.duration(8, 1f) > DoorGroups.duration(3, 1f));
        assertEquals(DoorGroups.SLOWEST, DoorGroups.duration(16, 1f), 1e-6);
        assertEquals(DoorGroups.SLOWEST / 2f, DoorGroups.duration(16, 2f), 1e-6);
        assertEquals(DoorGroups.FASTEST_SPEED, DoorGroups.speed(100), 1e-6);
        assertEquals(DoorGroups.SLOWEST_SPEED, DoorGroups.speed(0), 1e-6);
        assertEquals(1f, DoorGroups.speed(Double.NaN), 1e-6);
    }

    @Test
    void aDoorEasesFromWhereItWasToWhereItGoes() {
        assertEquals(0f, DoorGroups.between(0f, 1f, 0, 20), 1e-6);
        assertEquals(0.5f, DoorGroups.between(0f, 1f, 10, 20), 1e-6);
        assertEquals(1f, DoorGroups.between(0f, 1f, 40, 20), 1e-6);
        assertEquals(0.25f, DoorGroups.between(0.5f, 0f, 5, 20), 1e-6, "halfway back from half open, a quarter of the full time");
        assertEquals(0.5f, DoorGroups.between(0.5f, 0.5f, 3, 20), 1e-6);
    }

    @Test
    void onlyADoorThatHasComeToRestShutIsShutAndStill() {
        assertTrue(DoorGroups.shutAndStill(0f, 0f, 0, 20), "shut from the start");
        assertTrue(DoorGroups.shutAndStill(1f, 0f, 20, 20), "shut once its slide back is done");
        assertTrue(DoorGroups.shutAndStill(1f, 0f, 500, 20));
        assertFalse(DoorGroups.shutAndStill(1f, 0f, 19.9f, 20), "still sliding shut a moment before the end");
        assertFalse(DoorGroups.shutAndStill(0.5f, 0f, 9.9f, 20), "still sliding shut from halfway");
        assertFalse(DoorGroups.shutAndStill(0f, 1f, 0, 20), "set off to open: not shut, though the panel has not moved yet");
        assertFalse(DoorGroups.shutAndStill(0f, 1f, 40, 20), "open");
        assertFalse(DoorGroups.shutAndStill(0f, 0.5f, 40, 20), "at rest partway");
        assertFalse(DoorGroups.shutAndStill(0.25f, 0.25f, 0, 20), "at rest a quarter open");
    }

    @Test
    void halfOpenClearsTheFarHalfAWholeBlockAtATime() {
        // A door four wide: index 0 is nearest the wall it slides into.
        assertFalse(DoorGroups.clear(3, 4, 0f));
        assertTrue(DoorGroups.clear(3, 4, 0.25f));
        assertFalse(DoorGroups.clear(2, 4, 0.49f), "a block clears only once the panel is wholly past it");
        assertTrue(DoorGroups.clear(2, 4, 0.5f));
        assertFalse(DoorGroups.clear(1, 4, 0.5f));
        assertTrue(DoorGroups.clear(0, 4, 1f));
        assertEquals(0f, DoorGroups.openness(-2), 1e-6);
        assertEquals(1f, DoorGroups.openness(7), 1e-6);
    }

    /** A door that settles was as open as the first of its blocks that now changes, and did not move if none does. */
    @Test
    void aDoorThatSettlesMovesOnlyIfABlockOfItDoes() {
        assertEquals(1f, DoorGroups.settledFrom(List.of(1f, 1f), 1f));
        assertEquals(0f, DoorGroups.settledFrom(List.of(1f, 0f), 1f));
        assertEquals(0.5f, DoorGroups.settledFrom(List.of(0.5f), 0f));
        assertEquals(0f, DoorGroups.settledFrom(List.of(), 0f));
    }
}
