package com.voidreclaimer.blackhole;

import com.voidreclaimer.space.FieldHeight;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Where the black holes of a world lie: a pure function of the world seed and the kinds' weights, as wrecks are ({@code relic/RelicField}),
 * so the server, a sensor and a command all agree with nothing saved. Space is cut into square regions, each holding one black hole far
 * enough inside it that no two pulls meet, and none lies within the clearance of spawn.
 */
public final class BlackHoleField {
    private static final long SALT = 0xB1AC_401E_5EEDL;

    /** A kind that can be placed, by id, and how often against the others. */
    public record Weighted(ResourceLocation kind, int weight) {}

    /**
     * One black hole.
     *
     * @param regionX the region it lies in
     * @param regionZ the region it lies in
     * @param centre  its middle
     * @param kind    its kind's id
     */
    public record Spot(int regionX, int regionZ, Vec3 centre, ResourceLocation kind) {
        /** Its key in a level's saved masses. */
        public long key() {
            return BlackHoleField.key(regionX, regionZ);
        }
    }

    private final long seed;
    private final Vec3 spawn;
    private final double clearance;
    private final int region;
    private final int margin;
    private final int heightRange;
    private final int floor;
    private final int ceiling;
    private final List<Weighted> kinds;
    private final int total;

    /**
     * @param worldSeed   the world seed
     * @param spawn       the spawn point
     * @param clearance   no black hole lies this near spawn, across the plane
     * @param region      a region's size in blocks
     * @param margin      how far from a region's edge a black hole lies at least, and under half the region
     * @param heightRange how far above or below spawn one lies
     * @param kinds       the kinds that can be placed; sorted by id here, so the order they came in changes nothing
     */
    public BlackHoleField(long worldSeed, Vec3 spawn, double clearance, int region, int margin, int heightRange, List<Weighted> kinds) {
        this(worldSeed, spawn, clearance, region, margin, heightRange, Integer.MIN_VALUE, Integer.MAX_VALUE, kinds);
    }

    /** As above, never lower than {@code floor} or higher than {@code ceiling} ({@link FieldHeight}). */
    public BlackHoleField(long worldSeed, Vec3 spawn, double clearance, int region, int margin, int heightRange, int floor, int ceiling,
            List<Weighted> kinds) {
        this.seed = worldSeed ^ SALT;
        this.spawn = spawn;
        this.clearance = clearance;
        this.region = region;
        this.margin = Mth.clamp(margin, 0, (region - 1) / 2);
        this.heightRange = heightRange;
        this.floor = floor;
        this.ceiling = ceiling;
        List<Weighted> sorted = new ArrayList<>();
        for (Weighted kind : kinds) {
            if (kind.weight() > 0) {
                sorted.add(kind);
            }
        }
        sorted.sort(Comparator.comparing(kind -> kind.kind().toString()));
        this.kinds = List.copyOf(sorted);
        this.total = sorted.stream().mapToInt(Weighted::weight).sum();
    }

    public static long key(int regionX, int regionZ) {
        return ((long) regionX << 32) | (regionZ & 0xFFFF_FFFFL);
    }

    public int regionOf(double blockCoordinate) {
        return Mth.floor(blockCoordinate / region);
    }

    /** The black hole of a region, or null when it would lie too near spawn or no kind can be placed. */
    @Nullable
    public Spot in(int regionX, int regionZ) {
        if (total <= 0) {
            return null;
        }
        RandomSource random = RandomSource.create(Mth.getSeed(regionX, 0, regionZ) ^ seed);
        int span = region - 2 * margin;
        double x = (double) regionX * region + margin + random.nextInt(span) + 0.5;
        double z = (double) regionZ * region + margin + random.nextInt(span) + 0.5;
        double y = FieldHeight.pick(random, Mth.floor(spawn.y), heightRange, floor, ceiling) + 0.5;
        int pick = random.nextInt(total);
        ResourceLocation kind = kinds.get(kinds.size() - 1).kind();
        for (Weighted weighted : kinds) {
            pick -= weighted.weight();
            if (pick < 0) {
                kind = weighted.kind();
                break;
            }
        }
        Vec3 centre = new Vec3(x, y, z);
        return Math.hypot(x - spawn.x, z - spawn.z) < clearance ? null : new Spot(regionX, regionZ, centre, kind);
    }

    /** The black holes within {@code range} blocks of ({@code x}, {@code z}) across the plane, nearest first. */
    public List<Spot> near(double x, double z, double range) {
        List<Spot> spots = new ArrayList<>();
        for (int rx = regionOf(x - range); rx <= regionOf(x + range); rx++) {
            for (int rz = regionOf(z - range); rz <= regionOf(z + range); rz++) {
                Spot spot = in(rx, rz);
                if (spot != null && Math.hypot(spot.centre().x - x, spot.centre().z - z) <= range) {
                    spots.add(spot);
                }
            }
        }
        spots.sort(Comparator.comparingDouble(spot -> Math.hypot(spot.centre().x - x, spot.centre().z - z)));
        return spots;
    }

    /**
     * The black holes of the regions the straight line from {@code from} to {@code to} passes over and of the regions round them, each once:
     * every one whose edge the line could cross, since an edge is far narrower than a region. Walked in half-region steps, so a long shot
     * looks at a narrow strip of regions, not the whole square round it.
     */
    public List<Spot> along(Vec3 from, Vec3 to) {
        List<Spot> spots = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(to.x - from.x, to.z - from.z) / (region / 2.0)));
        for (int step = 0; step <= steps; step++) {
            double share = step / (double) steps;
            int rx = regionOf(from.x + (to.x - from.x) * share);
            int rz = regionOf(from.z + (to.z - from.z) * share);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (seen.add(key(rx + dx, rz + dz))) {
                        Spot spot = in(rx + dx, rz + dz);
                        if (spot != null) {
                            spots.add(spot);
                        }
                    }
                }
            }
        }
        return spots;
    }

    /** Where each region's black hole is: {@link #in}, or a cache of it. */
    @FunctionalInterface
    public interface Regions {
        @Nullable
        Spot in(int regionX, int regionZ);
    }

    /** The nearest black hole to ({@code x}, {@code z}) across the plane, looking out one ring of regions at a time, or null past {@code most} rings. */
    @Nullable
    public Spot nearest(double x, double z, int most) {
        return nearest(x, z, most, this::in);
    }

    /** {@link #nearest(double, double, int)}, each region's black hole taken from {@code regions}: a cache of {@link #in}, for many lookups a tick. */
    @Nullable
    public Spot nearest(double x, double z, int most, Regions regions) {
        int cx = regionOf(x);
        int cz = regionOf(z);
        Spot best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int ring = 0; ring <= most; ring++) {
            for (int rx = cx - ring; rx <= cx + ring; rx++) {
                for (int rz = cz - ring; rz <= cz + ring; rz++) {
                    if (Math.max(Math.abs(rx - cx), Math.abs(rz - cz)) != ring) {
                        continue;
                    }
                    Spot spot = regions.in(rx, rz);
                    if (spot != null) {
                        double distance = Math.hypot(spot.centre().x - x, spot.centre().z - z);
                        if (distance < bestDistance) {
                            best = spot;
                            bestDistance = distance;
                        }
                    }
                }
            }
            // Anything in a farther ring is at least (ring) whole regions off: stop once the best found is nearer than that.
            if (best != null && bestDistance <= (double) ring * region) {
                return best;
            }
        }
        return best;
    }
}
