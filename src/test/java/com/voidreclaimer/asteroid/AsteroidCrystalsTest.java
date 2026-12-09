package com.voidreclaimer.asteroid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class AsteroidCrystalsTest {
    /** A ball of rock of radius 8 round the origin. */
    private static final AsteroidCrystals.Rock BALL = (x, y, z) -> x * x + y * y + z * z <= 64;

    private static boolean touches(int x, int y, int z) {
        return BALL.at(x + 1, y, z) || BALL.at(x - 1, y, z) || BALL.at(x, y + 1, z) || BALL.at(x, y - 1, z) || BALL.at(x, y, z + 1)
                || BALL.at(x, y, z - 1);
    }

    @Test
    void crystalsGrowOnlyInEmptyCellsAgainstTheRock() {
        int grown = 0;
        for (long seed = 0; seed < 20; seed++) {
            for (int x = -10; x <= 10; x++) {
                for (int y = -10; y <= 10; y++) {
                    for (int z = -10; z <= 10; z++) {
                        if (AsteroidCrystals.at(seed, x, y, z, 0.2, BALL)) {
                            grown++;
                            assertFalse(BALL.at(x, y, z), "a crystal inside the rock at " + x + "," + y + "," + z);
                            assertTrue(touches(x, y, z), "a crystal touching no rock at " + x + "," + y + "," + z);
                        }
                    }
                }
            }
        }
        assertTrue(grown > 100, "only " + grown + " crystals grew");
    }

    @Test
    void theShareOfCellsAgainstTheRockIsTheConfigs() {
        int against = 0;
        int grown = 0;
        for (long seed = 0; seed < 200; seed++) {
            for (int x = -9; x <= 9; x++) {
                for (int y = -9; y <= 9; y++) {
                    for (int z = -9; z <= 9; z++) {
                        if (!BALL.at(x, y, z) && touches(x, y, z)) {
                            against++;
                            if (AsteroidCrystals.at(seed, x, y, z, 0.01, BALL)) {
                                grown++;
                            }
                        }
                    }
                }
            }
        }
        double share = (double) grown / against;
        assertTrue(Math.abs(share - 0.01) < 0.001, grown + " of " + against + " cells against the rock grew a crystal");
    }

    @Test
    void aShareOfNoneGrowsNone() {
        for (int x = -10; x <= 10; x++) {
            for (int y = -10; y <= 10; y++) {
                for (int z = -10; z <= 10; z++) {
                    assertFalse(AsteroidCrystals.at(3, x, y, z, 0.0, BALL));
                }
            }
        }
    }

    @Test
    void theSameSeedGrowsTheSameCrystalsAndAnotherDoesNot() {
        int differ = 0;
        for (int x = -10; x <= 10; x++) {
            for (int y = -10; y <= 10; y++) {
                for (int z = -10; z <= 10; z++) {
                    assertEquals(AsteroidCrystals.at(5, x, y, z, 0.3, BALL), AsteroidCrystals.at(5, x, y, z, 0.3, BALL));
                    if (AsteroidCrystals.at(5, x, y, z, 0.3, BALL) != AsteroidCrystals.at(6, x, y, z, 0.3, BALL)) {
                        differ++;
                    }
                }
            }
        }
        assertTrue(differ > 50, "seeds 5 and 6 grew the same crystals (" + differ + " cells differ)");
    }
}
