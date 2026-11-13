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

    /**
     * The fewest whole days a Monolith must have stood for {@link #of} to reach {@code trust} with {@code sectors} healed: 0 when the
     * sectors alone give it, -1 when days can't (nothing a day). For the debug command that sets a village's trust (i092).
     */
    public static long daysFor(int trust, int sectors, double perSector, double perDay) {
        int wanted = Mth.clamp(trust, 0, MOST);
        if (of(sectors, 0L, perSector, perDay) >= wanted) {
            return 0L;
        }
        if (perDay <= 0.0) {
            return -1L;
        }
        long days = Math.max(1L, (long) Math.ceil((wanted - sectors * perSector) / perDay));
        // Rounding in the division can leave it a day short or over.
        while (days > 1L && of(sectors, days - 1L, perSector, perDay) >= wanted) {
            days--;
        }
        while (of(sectors, days, perSector, perDay) < wanted) {
            days++;
        }
        return days;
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
