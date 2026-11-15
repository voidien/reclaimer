package com.voidreclaimer.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class HoloContactMapTest {
    private static final HoloContactMap.Colours COLOURS = new HoloContactMap.Colours(1, new HoloContactMap.Shades(12, 2, 22), new HoloContactMap.Shades(13, 3, 23), 4, 5);
    private static final int RADIUS = 640;

    private static int at(byte[] image, double east, double south) {
        return image[HoloMapImage.pixel(south, RADIUS) * HoloMapImage.SIZE + HoloMapImage.pixel(east, RADIUS)];
    }

    @Test
    void theMapShowsAllOfTheSensorsReachWhereverTheSensorIs() {
        assertEquals(564, HoloContactMap.radius(new HoloContactMap.Sensor(0.0, 0.0, 512.0, true), 512.0));
        // A sensor 8 blocks south of the projector: the reach's far edge is 8 further.
        assertEquals(572, HoloContactMap.radius(new HoloContactMap.Sensor(3.0, 8.0, 512.0, true), 512.0));
        assertEquals(564, HoloContactMap.radius(null, 512.0));
        // The shortest reach the config allows still gets a map that shows a vessel as more than a pixel off the middle.
        assertEquals(HoloContactMap.SMALLEST_RADIUS, HoloContactMap.radius(new HoloContactMap.Sensor(0.0, 0.0, 16.0, true), 16.0));
    }

    @Test
    void vesselsInReachAreMarkedAndOneHoldingOthersStandsOut() {
        byte[] image = HoloContactMap.draw(new HoloContactMap.Sensor(0.0, 0.0, 500.0, true),
                List.of(new HoloContactMap.Contact(300.0, 0.0, 0.0, false), new HoloContactMap.Contact(0.0, -300.0, 0.0, true)), RADIUS, COLOURS);
        assertEquals(1, at(image, 0.0, 0.0));
        assertEquals(2, at(image, 300.0, 0.0));
        assertEquals(3, at(image, 0.0, -300.0));
        assertEquals(4, at(image, -300.0, 300.0));
        assertEquals(0, at(image, 600.0, 600.0));
    }

    @Test
    void aVesselHoldingOthersIsNeverHiddenUnderAPlainOne() {
        byte[] image = HoloContactMap.draw(new HoloContactMap.Sensor(0.0, 0.0, 500.0, true),
                List.of(new HoloContactMap.Contact(200.0, 200.0, 0.0, true), new HoloContactMap.Contact(201.0, 200.0, 0.0, false)), RADIUS, COLOURS);
        assertEquals(3, at(image, 200.0, 200.0));
    }

    @Test
    void aVesselAboveIsBrighterAndOneBelowDarkerAndOneNearlyLevelIsNeither() {
        // A pixel of this map spans 20 blocks, so a vessel up to 20 above or below is level with the projector.
        assertEquals(20.0, HoloContactMap.levelBand(RADIUS));
        byte[] image = HoloContactMap.draw(new HoloContactMap.Sensor(0.0, 0.0, 500.0, true), List.of(
                new HoloContactMap.Contact(300.0, 0.0, 21.0, false), new HoloContactMap.Contact(-300.0, 0.0, -21.0, false),
                new HoloContactMap.Contact(0.0, 300.0, 19.0, false), new HoloContactMap.Contact(0.0, -300.0, -19.0, false),
                new HoloContactMap.Contact(200.0, 200.0, 400.0, true), new HoloContactMap.Contact(-200.0, -200.0, -400.0, true)), RADIUS, COLOURS);
        assertEquals(12, at(image, 300.0, 0.0));
        assertEquals(22, at(image, -300.0, 0.0));
        assertEquals(2, at(image, 0.0, 300.0));
        assertEquals(2, at(image, 0.0, -300.0));
        assertEquals(13, at(image, 200.0, 200.0));
        assertEquals(23, at(image, -200.0, -200.0));
    }

    @Test
    void onASmallMapAVesselStillCountsAsLevelWithinASmallShipsHeight() {
        assertEquals(HoloContactMap.LEVEL_LEAST, HoloContactMap.levelBand(HoloContactMap.SMALLEST_RADIUS));
        HoloContactMap.Shades shades = new HoloContactMap.Shades(12, 2, 22);
        assertEquals(2, shades.at(7.5, HoloContactMap.SMALLEST_RADIUS));
        assertEquals(12, shades.at(9.0, HoloContactMap.SMALLEST_RADIUS));
        assertEquals(22, shades.at(-9.0, HoloContactMap.SMALLEST_RADIUS));
    }

    @Test
    void whereTwoVesselsMarksMeetTheHigherOneIsOnTop() {
        // Given highest first, the lower one would be drawn last and cover it.
        byte[] image = HoloContactMap.draw(new HoloContactMap.Sensor(0.0, 0.0, 500.0, true),
                List.of(new HoloContactMap.Contact(200.0, 200.0, 100.0, false), new HoloContactMap.Contact(200.0, 200.0, -100.0, false)), RADIUS, COLOURS);
        assertEquals(12, at(image, 200.0, 200.0));
        // A vessel holding others still stands out over a plain one above it.
        image = HoloContactMap.draw(new HoloContactMap.Sensor(0.0, 0.0, 500.0, true),
                List.of(new HoloContactMap.Contact(200.0, 200.0, -100.0, true), new HoloContactMap.Contact(200.0, 200.0, 100.0, false)), RADIUS, COLOURS);
        assertEquals(23, at(image, 200.0, 200.0));
    }

    @Test
    void anUnpoweredSensorsReachIsDarkAndShowsNoVessel() {
        byte[] image = HoloContactMap.draw(new HoloContactMap.Sensor(0.0, 0.0, 500.0, false), List.of(new HoloContactMap.Contact(300.0, 0.0, 0.0, false)), RADIUS, COLOURS);
        assertEquals(5, at(image, 300.0, 0.0));
        assertEquals(5, at(image, -300.0, 300.0));
        assertEquals(1, at(image, 0.0, 0.0));
    }

    @Test
    void withNoSensorOnlyTheProjectorIsMarked() {
        byte[] image = HoloContactMap.draw(null, List.of(new HoloContactMap.Contact(300.0, 0.0, 0.0, false)), RADIUS, COLOURS);
        assertEquals(1, at(image, 0.0, 0.0));
        assertEquals(0, at(image, 300.0, 0.0));
        assertEquals(0, at(image, -300.0, 300.0));
    }

    @Test
    void theReachIsCentredOnTheSensorNotTheProjector() {
        byte[] image = HoloContactMap.draw(new HoloContactMap.Sensor(-200.0, 0.0, 300.0, true), List.of(), RADIUS, COLOURS);
        assertEquals(4, at(image, -450.0, 0.0));
        assertEquals(0, at(image, 250.0, 0.0));
    }

    @Test
    void theClientAddsNoDotsOfItsOwnToAContactMap() {
        assertFalse(HoloDisplay.EMPTY.withContactMap().takesClientDots(), "the client's ships would show vessels the sensor does not see");
        assertTrue(HoloDisplay.EMPTY.withMap().takesClientDots());
        assertTrue(HoloDisplay.EMPTY.withNetworkMap().takesClientDots());
        assertFalse(HoloDisplay.EMPTY.withBody().takesClientDots());
    }
}
