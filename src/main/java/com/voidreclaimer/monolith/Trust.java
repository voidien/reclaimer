package com.voidreclaimer.monolith;

import net.minecraft.util.Mth;

/** How far the villagers around a Data Monolith trust you, from 0 to {@link #MOST}. Pure, so it can be unit tested. */
public final class Trust {
    public static final int MOST = 100;
    /** Below this they are wary, and it takes this many again for each word after that. */
    private static final int STEP = 25;

    private Trust() {}

    /** Trust with {@code sectors} healed and a Monolith that has stood {@code days} Minecraft days. */
    public static int of(int sectors, long days, double perSector, double perDay) {
        return Mth.clamp((int) Math.floor(sectors * perSector + days * perDay), 0, MOST);
    }

    /** How much of something a village has at {@code trust}, from {@code fewest} at none to {@code most} at full: houses, or shares of a tribute. */
    public static int scale(int trust, int fewest, int most) {
        return fewest + (most - fewest) * trust / MOST;
    }

    /** Which word for {@code trust}, from 0 for wary up to 3. */
    public static int word(int trust) {
        return Math.min(trust / STEP, 3);
    }
}
