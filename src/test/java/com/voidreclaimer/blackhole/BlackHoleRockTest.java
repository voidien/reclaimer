package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class BlackHoleRockTest {
    @Test
    void aSmallBandIsTriedByItsVolumeAndTheChance() {
        // A small one's band, 16 blocks out: 17,157 blocks, 2% a second, a quarter of a second: 85.8 places.
        assertEquals(85, BlackHoleRock.tries(16, 0.02, 0.25, 0.0));
        assertEquals(86, BlackHoleRock.tries(16, 0.02, 0.25, 0.9));
    }

    @Test
    void aBigBandIsTriedNoMoreThanTheMost() {
        assertEquals(BlackHoleRock.MOST_TRIES, BlackHoleRock.tries(128, 0.05, 0.25, 0.5));
    }

    @Test
    void aTinyChanceStillTriesNowAndThen() {
        // Under one place a look: the roll decides, so the band's rate is kept on average.
        assertEquals(0, BlackHoleRock.tries(16, 0.0001, 0.25, 0.5));
        assertEquals(1, BlackHoleRock.tries(16, 0.0001, 0.25, 0.99999));
    }

    @Test
    void noChanceOrNoTimeTriesNothing() {
        assertEquals(0, BlackHoleRock.tries(16, 0.0, 0.25, 0.99));
        assertEquals(0, BlackHoleRock.tries(16, 0.02, 0.0, 0.99));
        assertEquals(0, BlackHoleRock.tries(16, Double.NaN, 0.25, 0.99));
    }

    @Test
    void deeperRockBreaksSooner() {
        // Stone-hard rock (cost one): its chance is its depth.
        assertTrue(BlackHoleRock.breaks(0.8, 1.5, 1.5, 0.7));
        assertFalse(BlackHoleRock.breaks(0.6, 1.5, 1.5, 0.7));
    }

    @Test
    void harderRockLastsLonger() {
        // Asteroid rock, hardness 3 over stone's 1.5, costs two: half the chance.
        assertTrue(BlackHoleRock.breaks(1.0, 3.0, 1.5, 0.49));
        assertFalse(BlackHoleRock.breaks(1.0, 3.0, 1.5, 0.51));
        // A scale of 0 makes every block alike.
        assertTrue(BlackHoleRock.breaks(1.0, 3.0, 0.0, 0.99));
    }

    @Test
    void rockOutsideTheBandNeverBreaks() {
        assertFalse(BlackHoleRock.breaks(0.0, 1.5, 1.5, 0.0));
    }

    @Test
    void aPlaceTriedIsInsideTheBall() {
        Vec3 centre = new Vec3(100.5, -20.0, 7.25);
        Random random = new Random(7);
        for (int i = 0; i < 1_000; i++) {
            Vec3 at = BlackHoleRock.pointInBall(centre, 48, random.nextDouble(), random.nextDouble(), random.nextDouble());
            assertTrue(at.distanceTo(centre) <= 48 + 1e-9, "outside the ball: " + at);
        }
        assertEquals(48, BlackHoleRock.pointInBall(centre, 48, 1.0, 0.3, 0.6).distanceTo(centre), 1e-9);
    }

    @Test
    void placesSpreadEvenlyThroughTheBall() {
        // Even by volume: half the ball's volume lies within 0.794 of its radius, so about half the places do.
        Random random = new Random(11);
        int inner = 0;
        int all = 20_000;
        for (int i = 0; i < all; i++) {
            Vec3 at = BlackHoleRock.pointInBall(Vec3.ZERO, 1.0, random.nextDouble(), random.nextDouble(), random.nextDouble());
            if (at.length() <= Math.cbrt(0.5)) {
                inner++;
            }
        }
        assertEquals(0.5, inner / (double) all, 0.02);
    }
}
