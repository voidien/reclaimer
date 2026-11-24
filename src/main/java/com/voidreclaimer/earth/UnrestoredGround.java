package com.voidreclaimer.earth;

import java.util.function.IntPredicate;
import javax.annotation.Nullable;

/**
 * Where the nearest ground not yet restored lies from a column, pure: how many blocks off and which way, by the compass. A Genesis
 * Pulse turns its whole sector to grass and leaves no Ashen Slag in it, and each later pulse needs slag for its slurry, so a Spire in
 * a restored sector says where the ruin begins (the owner's answer of 2026-11-23, row n1123n-sector-edge-shown).
 */
public final class UnrestoredGround {
    /** The eight ways a line names, clockwise from north; each is the end of a lang key, {@code direction.void_reclaimer.<way>}. */
    static final String[] WAYS = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};

    private UnrestoredGround() {}

    /** The nearest unrestored column: {@code blocks} off, level, and {@code way} by the compass (one of {@link #WAYS}). */
    public record Near(int blocks, String way) {}

    /**
     * The nearest column to (x, z) in a sector {@code restored} does not hold, or null when it holds every sector. Under the column
     * itself the distance is 0 and the way is north, which no line shows.
     */
    @Nullable
    public static Near from(int x, int z, IntPredicate restored) {
        long best = Long.MAX_VALUE;
        int bestX = 0;
        int bestZ = 0;
        for (int sector = 0; sector < Sectors.COUNT; sector++) {
            if (restored.test(sector)) {
                continue;
            }
            int nearX = Math.clamp(x, Sectors.minX(sector), Sectors.minX(sector) + Sectors.SIZE - 1);
            int nearZ = Math.clamp(z, Sectors.minZ(sector), Sectors.minZ(sector) + Sectors.SIZE - 1);
            long square = (long) (nearX - x) * (nearX - x) + (long) (nearZ - z) * (nearZ - z);
            if (square < best) {
                best = square;
                bestX = nearX;
                bestZ = nearZ;
            }
        }
        return best == Long.MAX_VALUE ? null : new Near((int) Math.round(Math.sqrt(best)), way(bestX - x, bestZ - z));
    }

    /** The compass way of a step of (dx, dz): east is +x and south is +z, as on the game's map. */
    static String way(int dx, int dz) {
        // Clockwise from north, in eighths of a turn, each way taking the eighth centred on it.
        double turn = Math.atan2(dx, -dz) / (2 * Math.PI);
        return WAYS[Math.floorMod((int) Math.round(turn * WAYS.length), WAYS.length)];
    }
}
