package com.voidreclaimer.relic;

import com.voidreclaimer.space.FieldHeight;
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
    /** How far from a region's edge a wreck lies in open space: more than the longest wreck reaches from its middle. */
    private static final int MARGIN = 220;
    /** The same on a planet, whose wrecks are short. */
    private static final int GROUND_MARGIN = 64;
    private static final long SALT = 0x5E1C_0FA7_11EDL;
    private static final int TURNS = 4;

    private final long seed;
    private final Vec3 spawn;
    private final double clearance;
    private final int region;
    private final int edge;
    private final int heightRange;
    private final int floor;
    @Nullable
    private Hideaway hideaway;
    private final int ceiling;
    /** The ground's height at a column, and whether a wreck can lie there, for a field on a planet; null in open space. */
    @Nullable
    private final Ground ground;

    /** A planet under the wrecks: they lie half in the ground, and only where it says. */
    public interface Ground {
        int surfaceY(int x, int z);

        boolean holds(int x, int z);
    }

    /**
     * Where a region's wreck hides instead of its open spot (hollow-hidden-wreck): given the spot and the box it must stay in (the region
     * less its margin, the field's floor and ceiling), a place inside that box, or null to leave the wreck where it is.
     */
    public interface Hideaway {
        @Nullable
        BlockPos hide(BlockPos at, int minX, int maxX, int minZ, int maxZ, int floor, int ceiling);
    }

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
        this(worldSeed, spawn, clearance, region, heightRange, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    /** As above, never lower than {@code floor} or higher than {@code ceiling} ({@link FieldHeight}). */
    public RelicField(long worldSeed, Vec3 spawn, double clearance, int region, int heightRange, int floor, int ceiling) {
        this(worldSeed, spawn, clearance, Math.max(region, 2 * MARGIN + 1), MARGIN, heightRange, floor, ceiling, null);
    }

    private RelicField(long worldSeed, Vec3 spawn, double clearance, int region, int edge, int heightRange, int floor, int ceiling,
            @Nullable Ground ground) {
        this.seed = worldSeed ^ SALT;
        this.spawn = spawn;
        this.clearance = clearance;
        this.region = region;
        this.edge = edge;
        this.heightRange = heightRange;
        this.floor = floor;
        this.ceiling = ceiling;
        this.ground = ground;
    }

    /** Crashed wrecks on a planet, each with {@code region} blocks square to itself. */
    public static RelicField onGround(long worldSeed, Vec3 arrival, double clearance, int region, Ground ground) {
        return new RelicField(worldSeed + 1L, arrival, clearance, Math.max(region, 2 * GROUND_MARGIN + 1), GROUND_MARGIN, 0,
                Integer.MIN_VALUE, Integer.MAX_VALUE, ground);
    }

    /** This field with its wrecks hiding where {@code hideaway} says. */
    public RelicField hidingIn(@Nullable Hideaway hideaway) {
        this.hideaway = hideaway;
        return this;
    }

    public int regionOf(int blockCoordinate) {
        return Math.floorDiv(blockCoordinate, region);
    }

    /** The wreck of a region, or null when it would lie too near spawn. */
    @Nullable
    public Spot in(int regionX, int regionZ) {
        long own = Mth.getSeed(regionX, 0, regionZ) ^ seed;
        RandomSource random = RandomSource.create(own);
        int span = region - 2 * edge;
        int x = regionX * region + edge + random.nextInt(span);
        int z = regionZ * region + edge + random.nextInt(span);
        if (ground != null && !ground.holds(x, z)) {
            return null;
        }
        int y = ground != null ? ground.surfaceY(x, z) : FieldHeight.pick(random, Mth.floor(spawn.y), heightRange, floor, ceiling);
        BlockPos at = new BlockPos(x, y, z);
        if (distance(at) < clearance) {
            return null;
        }
        BlockPos hidden = hideaway == null ? null : hideaway.hide(at, regionX * region + edge, regionX * region + region - edge - 1,
                regionZ * region + edge, regionZ * region + region - edge - 1, floor, ceiling);
        if (hidden != null && distance(hidden) >= clearance) {
            at = hidden;
        }
        return new Spot(regionX, regionZ, at, random.nextLong(), random.nextInt(TURNS));
    }

    /** How wide a region is, in blocks: each holds one wreck at most. */
    public int region() {
        return region;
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
