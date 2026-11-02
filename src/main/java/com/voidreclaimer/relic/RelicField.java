package com.voidreclaimer.relic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Where the wrecks of a world lie: a pure function of the world seed, so a chunk, the beacons and the Relic Scanner all agree with nothing
 * saved. Space is cut into square regions and each holds one wreck, far enough from its edges that a wreck never leaves its region, so a
 * chunk need only ask about its own.
 */
public final class RelicField {
    /** How far from a region's edge a wreck lies: more than the longest wreck reaches from its middle. */
    private static final int MARGIN = 220;
    private static final long SALT = 0x5E1C_0FA7_11EDL;
    private static final int TURNS = 4;

    private final long seed;
    private final Vec3 spawn;
    private final double clearance;
    private final int region;
    private final int heightRange;

    /**
     * One wreck.
     *
     * @param regionX the region it lies in
     * @param regionZ the region it lies in
     * @param at      its middle
     * @param seed    what makes it itself
     * @param turns   quarter turns about y
     */
    public record Spot(int regionX, int regionZ, BlockPos at, long seed, int turns) {}

    /**
     * @param worldSeed   the world seed
     * @param spawn       the spawn point
     * @param clearance   no wreck lies this near spawn
     * @param region      a region's size in blocks, and more than twice {@value #MARGIN}
     * @param heightRange how far above or below spawn a wreck lies
     */
    public RelicField(long worldSeed, Vec3 spawn, double clearance, int region, int heightRange) {
        this.seed = worldSeed ^ SALT;
        this.spawn = spawn;
        this.clearance = clearance;
        this.region = Math.max(region, 2 * MARGIN + 1);
        this.heightRange = heightRange;
    }

    public int regionOf(int blockCoordinate) {
        return Math.floorDiv(blockCoordinate, region);
    }

    /** The wreck of a region, or null when it would lie too near spawn. */
    @Nullable
    public Spot in(int regionX, int regionZ) {
        long own = Mth.getSeed(regionX, 0, regionZ) ^ seed;
        RandomSource random = RandomSource.create(own);
        int span = region - 2 * MARGIN;
        int x = regionX * region + MARGIN + random.nextInt(span);
        int z = regionZ * region + MARGIN + random.nextInt(span);
        int y = Mth.floor(spawn.y) + random.nextInt(2 * heightRange + 1) - heightRange;
        BlockPos at = new BlockPos(x, y, z);
        return distance(at) < clearance ? null : new Spot(regionX, regionZ, at, random.nextLong(), random.nextInt(TURNS));
    }

    /** How far {@code at} is from spawn, across the plane: a wreck's height doesn't make it richer. */
    public double distance(BlockPos at) {
        return Math.hypot(at.getX() + 0.5 - spawn.x, at.getZ() + 0.5 - spawn.z);
    }

    /** The wrecks within {@code range} blocks of ({@code x}, {@code z}) across the plane, nearest first. */
    public List<Spot> near(int x, int z, int range) {
        List<Spot> spots = new ArrayList<>();
        for (int rx = regionOf(x - range); rx <= regionOf(x + range); rx++) {
            for (int rz = regionOf(z - range); rz <= regionOf(z + range); rz++) {
                Spot spot = in(rx, rz);
                if (spot != null && Math.hypot(spot.at().getX() - x, spot.at().getZ() - z) <= range) {
                    spots.add(spot);
                }
            }
        }
        spots.sort(Comparator.comparingDouble(spot -> Math.hypot(spot.at().getX() - x, spot.at().getZ() - z)));
        return spots;
    }
}
