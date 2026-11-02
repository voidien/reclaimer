package com.voidreclaimer.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class ArtifactRollsTest {
    private static final int ROLLS = 20_000;

    private static int[] tiers(int wreck) {
        int[] counts = new int[6];
        RandomSource random = RandomSource.create(5L);
        for (int i = 0; i < ROLLS; i++) {
            counts[ArtifactRolls.tierFor(wreck, random)]++;
        }
        return counts;
    }

    @Test
    void onlyAHugeWreckGivesAnAncient() {
        assertEquals(0, tiers(ArtifactRolls.SMALL)[ArtifactRolls.ANCIENT]);
        assertEquals(0, tiers(ArtifactRolls.MEDIUM)[ArtifactRolls.ANCIENT]);
        assertEquals(0, tiers(ArtifactRolls.LARGE)[ArtifactRolls.ANCIENT]);
        assertTrue(tiers(ArtifactRolls.HUGE)[ArtifactRolls.ANCIENT] > 0);
    }

    @Test
    void biggerWrecksGiveBetterTiers() {
        double last = 0.0;
        for (int wreck = ArtifactRolls.SMALL; wreck <= ArtifactRolls.HUGE; wreck++) {
            int[] counts = tiers(wreck);
            double mean = 0.0;
            for (int tier = 1; tier <= ArtifactRolls.ANCIENT; tier++) {
                mean += tier * counts[tier] / (double) ROLLS;
            }
            assertTrue(mean > last, "wreck " + wreck + " averages tier " + mean);
            last = mean;
        }
    }

    @Test
    void aHigherTierHasMoreAndStrongerBuffs() {
        for (int tier = ArtifactRolls.SOUND; tier <= ArtifactRolls.ANCIENT; tier++) {
            assertTrue(ArtifactRolls.buffs(tier) >= ArtifactRolls.buffs(tier - 1));
            assertTrue(ArtifactRolls.strength(tier) > ArtifactRolls.strength(tier - 1));
        }
        assertEquals(1f, ArtifactRolls.strength(ArtifactRolls.WORN));
        assertEquals(3f, ArtifactRolls.strength(ArtifactRolls.ANCIENT));
    }

    @Test
    void debuffsComeByChanceAndThereAreNeverMoreThanTwo() {
        RandomSource random = RandomSource.create(6L);
        int[] counts = new int[3];
        for (int i = 0; i < ROLLS; i++) {
            counts[ArtifactRolls.debuffs(random)]++;
        }
        assertTrue(counts[0] > 0 && counts[1] > 0 && counts[2] > 0, java.util.Arrays.toString(counts));
    }
}
