package com.voidreclaimer.relic;

import net.minecraft.util.RandomSource;

/** The odds of artifacts, pure: which tier a wreck gives, how many buffs that means, and how strong they are. */
public final class ArtifactRolls {
    public static final int WORN = 1;
    public static final int SOUND = 2;
    public static final int FINE = 3;
    public static final int EXCEPTIONAL = 4;
    public static final int ANCIENT = 5;
    public static final String[] WORDS = {"worn", "sound", "fine", "exceptional", "ancient"};
    /** How much more a buff does a tier: Ancient's are three times Worn's. */
    private static final float STRENGTH_PER_TIER = 0.5f;
    private static final float DEBUFF_CHANCE = 0.45f;
    private static final int MOST_DEBUFFS = 2;
    /** Wreck sizes, from small to huge. */
    public static final int SMALL = 0;
    public static final int MEDIUM = 1;
    public static final int LARGE = 2;
    public static final int HUGE = 3;
    private static final int[] BUFFS = {1, 1, 2, 3, 4};
    /** Out of 100, the tiers each size of wreck gives. Ancient comes only from huge ones. */
    private static final int[][] ODDS = {{60, 40, 0, 0, 0}, {20, 50, 30, 0, 0}, {0, 30, 50, 20, 0}, {0, 0, 40, 50, 10}};

    private ArtifactRolls() {}

    public static int tierFor(int wreck, RandomSource random) {
        int roll = random.nextInt(100);
        int[] odds = ODDS[wreck];
        for (int tier = 0; tier < odds.length; tier++) {
            roll -= odds[tier];
            if (roll < 0) {
                return tier + 1;
            }
        }
        return WORN;
    }

    public static int buffs(int tier) {
        return BUFFS[tier - 1];
    }

    /** How many debuffs: they come by chance, whatever the tier. */
    public static int debuffs(RandomSource random) {
        int count = 0;
        while (count < MOST_DEBUFFS && random.nextFloat() < DEBUFF_CHANCE) {
            count++;
        }
        return count;
    }

    /** What a tier multiplies a buff's effect by. */
    public static float strength(int tier) {
        return 1f + STRENGTH_PER_TIER * (tier - 1);
    }

    public static String word(int tier) {
        return WORDS[tier - 1];
    }
}
