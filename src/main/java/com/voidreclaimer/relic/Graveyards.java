package com.voidreclaimer.relic;

import com.voidreclaimer.VoidReclaimer;
import net.minecraft.resources.ResourceLocation;

/**
 * Where a graveyard lies (relic-graveyard; the owner's answer n1207d-graveyard-rarity: about one region in 40, beyond 20,000 blocks, config
 * numbers). Pure. A region either holds a graveyard, and then a design built from the {@link #SHAPE graveyard shape} lies there, or it holds any
 * other design: so a graveyard is still one relic in its region, and adding one moves no other wreck's lot.
 */
public final class Graveyards {
    /** The relic shape a graveyard design is built from. */
    public static final ResourceLocation SHAPE = VoidReclaimer.id("graveyard");
    private static final long SALT = 0x6A09E667F3BCC909L;

    private Graveyards() {}

    /** Whether the region whose spot has {@code seed}, {@code distance} blocks from spawn, holds a graveyard: a {@code share} of those at least {@code from} out. */
    public static boolean holds(long seed, double distance, double share, double from) {
        return distance >= from && unit(seed) < share;
    }

    /** A number from 0 up to 1, SplitMix's finish on the seed. */
    static double unit(long seed) {
        long z = seed ^ SALT;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z ^= z >>> 31;
        return (z >>> 11) / (double) (1L << 53);
    }
}
