package com.voidreclaimer.monolith;

import com.voidreclaimer.earth.Sectors;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

/** Where houses stand around a Data Monolith: rings of eight, the nearest first, with room to walk between them. Pure, so it can be unit tested. */
public final class HouseSites {
    private static final int FIRST_RING = 16;
    private static final int RING_GAP = 13;
    private static final int PER_RING = 8;
    private static final int RINGS = 3;
    /** A house this far from the sector's edge keeps its walls on healed ground. */
    private static final int MARGIN = 1;

    private HouseSites() {}

    /** How many sites there are to try around a Monolith. */
    public static int count() {
        return RINGS * PER_RING;
    }

    /** The middle of site {@code index}, as a step east and south of the Monolith. */
    public static BlockPos offset(int index) {
        int ring = index / PER_RING;
        double angle = Math.toRadians((index % PER_RING) * 360.0 / PER_RING + ring * 360.0 / PER_RING / 2.0);
        double radius = FIRST_RING + ring * RING_GAP;
        return new BlockPos(Mth.floor(radius * Math.cos(angle)), 0, Mth.floor(radius * Math.sin(angle)));
    }

    /** Whether a house {@code width} by {@code depth} with its corner at (x, z) lies wholly in {@code sector}. */
    public static boolean inSector(int sector, int x, int z, int width, int depth) {
        return Sectors.at(x - MARGIN, z - MARGIN) == sector && Sectors.at(x + width + MARGIN, z - MARGIN) == sector
                && Sectors.at(x - MARGIN, z + depth + MARGIN) == sector && Sectors.at(x + width + MARGIN, z + depth + MARGIN) == sector;
    }

    /** Whether a house there would stand clear of every house in {@code taken}, as {@code {x, z, width, depth}}. */
    public static boolean clear(int x, int z, int width, int depth, List<int[]> taken) {
        for (int[] house : taken) {
            if (x <= house[0] + house[2] && house[0] <= x + width && z <= house[1] + house[3] && house[1] <= z + depth) {
                return false;
            }
        }
        return true;
    }
}
