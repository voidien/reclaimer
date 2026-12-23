package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.client.screen.Kit;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The Mk II's radar disc (docs/design/ui.md, "HUD Link Mk II: navigation"): where a contact stands on it, how far it reaches, and its room. */
class RadarDiscTest {
    @Test
    void aheadIsUpTheDiscAndRightIsRight() {
        assertEquals(new RadarDisc.Blip(0, -RadarDisc.HALF_HEIGHT, 0, false), RadarDisc.blip(0, 0, 64, 64));
        assertEquals(new RadarDisc.Blip(RadarDisc.HALF_WIDTH / 2, 0, 0, false), RadarDisc.blip(32, 0, 0, 64));
        assertEquals(new RadarDisc.Blip(0, RadarDisc.HALF_HEIGHT / 2, 0, false), RadarDisc.blip(0, 0, -32, 64));
    }

    @Test
    void aStalkRisesToWhatIsOverYouAndHangsToWhatIsUnder() {
        assertEquals(RadarDisc.STALK / 2, RadarDisc.blip(0, 32, 10, 64).up());
        assertEquals(-RadarDisc.STALK / 2, RadarDisc.blip(0, -32, 10, 64).up());
    }

    @Test
    void aContactOutOfRangeStandsOnTheRimItsOwnWay() {
        RadarDisc.Blip far = RadarDisc.blip(200, 0, 0, 64);
        assertEquals(new RadarDisc.Blip(RadarDisc.HALF_WIDTH, 0, 0, true), far);
        assertTrue(RadarDisc.blip(0, 100, 1, 64).far(), "straight over you, past the range");
        assertEquals(RadarDisc.STALK, RadarDisc.blip(0, 100, 1, 64).up(), "a stalk no longer than its room");
    }

    @Test
    void noBlipLeavesThePiece() {
        Random random = new Random(20261223);
        int half = MarkerShape.HALF + 1;
        for (int i = 0; i < 20_000; i++) {
            RadarDisc.Blip blip = RadarDisc.blip(random.nextGaussian() * 150, random.nextGaussian() * 150, random.nextGaussian() * 150, 64);
            double onPlane = Math.pow((Math.abs(blip.x()) - 0.5) / RadarDisc.HALF_WIDTH, 2) + Math.pow((Math.abs(blip.y()) - 0.5) / RadarDisc.HALF_HEIGHT, 2);
            assertTrue(onPlane <= 1.0, "off the plane: " + blip);
            int head = blip.y() - blip.up();
            assertTrue(Math.abs(head) + half <= RadarDisc.HALF_HEIGHT + RadarDisc.STALK + half, "over the piece's edge: " + blip);
        }
    }

    @Test
    void theRangeGrowsWithSpeedAndDoesNotFlickerAtAStep() {
        assertEquals(64, RadarDisc.range(64, 0));
        assertEquals(64, RadarDisc.range(64, 6.4));
        assertEquals(128, RadarDisc.range(64, 6.5));
        assertEquals(256, RadarDisc.range(64, 100), "no farther than contacts are seen");
        assertEquals(128, RadarDisc.range(128, 6.3), "a little under the step: it stays");
        assertEquals(64, RadarDisc.range(128, 5.0));
    }

    @Test
    void aBlipOutOfRangeIsDimUnlessItIsAboutToHit() {
        assertEquals(0xFF000000 | Kit.OK, RadarDisc.colour(Double.POSITIVE_INFINITY, false));
        assertEquals(0x80, RadarDisc.colour(Double.POSITIVE_INFINITY, true) >>> 24);
        assertEquals(0xFF000000 | Kit.CAUTION, RadarDisc.colour(20, true));
    }

    @Test
    void theRimIsClosedAndEven() {
        Set<Long> set = new HashSet<>();
        for (int[] run : RadarDisc.ring(RadarDisc.HALF_WIDTH, RadarDisc.HALF_HEIGHT)) {
            for (int x = run[0]; x < run[1]; x++) {
                assertTrue(set.add(x * 1000L + run[2]), "drawn twice, so darker, at " + x + ", " + run[2]);
            }
        }
        for (long at : set) {
            int y = (int) (((at % 1000) + 1500) % 1000 - 500);
            int x = (int) ((at - y) / 1000);
            assertTrue(set.contains(-x * 1000L + y) && set.contains(x * 1000L - y), "not even at " + x + ", " + y);
            int beside = 0;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    beside += (dx != 0 || dy != 0) && set.contains((x + dx) * 1000L + y + dy) ? 1 : 0;
                }
            }
            assertTrue(beside >= 2, "a gap at " + x + ", " + y);
        }
    }

    @Test
    void itTakesNoMoreThanTheLowerHalfOfTheScreen() {
        assertTrue(RadarDisc.fits(0, 240), "alone, on the smallest screen");
        assertFalse(RadarDisc.fits(100, 240), "over a Helm's rows there");
        assertTrue(RadarDisc.fits(100, 360));
        assertTrue(RadarDisc.WIDTH <= HudSlots.rightOfHotbarRoom(320), "in the room beside the hotbar");
    }
}
