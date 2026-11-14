package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.display.HoloMapImage;
import org.junit.jupiter.api.Test;

class MapMarksTest {
    private static final int RADIUS = 1_000;
    private static final int SIZE = HoloMapImage.SIZE;

    @Test
    void itMakesRoomForAWholeMarkerShape() {
        assertEquals(MarkerShape.SIZE, MapMarks.SIZE, "the map makes room for marks of the HUD's marker shapes");
    }

    @Test
    void aMarkOnTheMapStandsWhereItLies() {
        MapMarks.Spot spot = MapMarks.place(300, -500, RADIUS);
        assertEquals(new MapMarks.Spot(HoloMapImage.pixel(300, RADIUS), HoloMapImage.pixel(-500, RADIUS), false), spot);
        assertEquals(new MapMarks.Spot(SIZE / 2, SIZE / 2, false), MapMarks.place(0, 0, RADIUS), "one at the middle is at the middle");
    }

    @Test
    void oneOffTheMapStandsOnTheRimInItsDirection() {
        MapMarks.Spot east = MapMarks.place(40_000, 0, RADIUS);
        assertTrue(east.rim(), "a mark forty times past the map is on its rim");
        assertEquals(SIZE - 3, east.x(), "due east is at the right rim, a whole mark inside it");
        assertEquals(SIZE / 2, east.y(), "due east is at the middle row");
        MapMarks.Spot northWest = MapMarks.place(-5_000, -5_000, RADIUS);
        assertTrue(northWest.rim() && northWest.x() == northWest.y() && northWest.x() == 2, "north-west is at the top left corner: " + northWest);
        MapMarks.Spot south = MapMarks.place(500, 4_000, RADIUS);
        assertTrue(south.rim() && south.y() == SIZE - 3 && south.x() > SIZE / 2 && south.x() < SIZE - 3,
                "a little east of due south is on the bottom rim, a little right of the middle: " + south);
    }

    @Test
    void oneAtTheEdgeWhereAWholeMarkWouldNotFitGoesOnTheRim() {
        MapMarks.Spot spot = MapMarks.place(RADIUS - 1, 0, RADIUS);
        assertTrue(spot.rim() && spot.x() == SIZE - 3, "a mark the map's last pixel would cut is drawn whole on the rim: " + spot);
        assertFalse(MapMarks.place(RADIUS * 0.8, 0, RADIUS).rim(), "one well inside is not on the rim");
    }

    @Test
    void aWholeMarkAlwaysFitsOnTheMap() {
        for (double east = -3_000; east <= 3_000; east += 137) {
            for (double south = -3_000; south <= 3_000; south += 211) {
                MapMarks.Spot spot = MapMarks.place(east, south, RADIUS);
                assertTrue(spot.x() >= 2 && spot.y() >= 2 && spot.x() <= SIZE - 3 && spot.y() <= SIZE - 3, east + ", " + south + " gave " + spot);
            }
        }
    }

    @Test
    void aRimMarkKeepsItsBearing() {
        for (int degrees = 0; degrees < 360; degrees += 7) {
            double east = Math.cos(Math.toRadians(degrees)) * 9_000;
            double south = Math.sin(Math.toRadians(degrees)) * 9_000;
            MapMarks.Spot spot = MapMarks.place(east, south, RADIUS);
            // The mark's middle pixel's centre, from the map's middle, lies within half a pixel each way of the line towards the hole.
            double x = spot.x() + 0.5 - SIZE / 2.0;
            double y = spot.y() + 0.5 - SIZE / 2.0;
            double offLine = Math.abs(x * south - y * east) / Math.hypot(east, south);
            assertTrue(spot.rim() && offLine <= 0.75, degrees + " degrees gave " + spot + ", " + offLine + " pixels off its bearing");
        }
    }
}
