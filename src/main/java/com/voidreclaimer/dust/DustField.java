package com.voidreclaimer.dust;

import com.voidreclaimer.blackhole.BlackHoleGravity;
import com.voidreclaimer.registry.ModAttachments;
import com.voidreclaimer.space.ModDimensions;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.phys.Vec3;

/**
 * The invisible cosmic dust clouds of deep space, generated deterministically from a seed.
 *
 * <p>Space is divided into cubic cells of {@link #CELL} blocks. Each cell holds at most one cloud (large and rare),
 * with a random center inside the cell, a radius of {@link #MIN_RADIUS}..{@link #MAX_RADIUS} and a dominant kind.
 * Because a cloud never reaches further than one cell from its own, a lookup only checks the 27 surrounding cells.
 *
 * <p>Worlds created with the starter nebula also get {@link StarterNebula#pockets} near spawn.
 *
 * <p>Generation constants are deliberately not configurable: client (drag prediction, sensor HUD) and server (dust
 * gain, drag) must agree exactly. The client gets the seed through the synced {@link DustFieldSeed} level attachment.
 *
 * <p>Near a black hole the field bends toward it ({@link DustBend}): {@link #sample} reads the clouds at {@link #read}'s point, and
 * {@link #shown} maps a cloud's own point back to where it is seen. {@link #density(DustCloud, Vec3)}, {@link #cloudsAround},
 * {@link #nearest} and a cloud's own sphere are the field's own, unbent space. The field {@link #of(Level)} gives bends by the black hole
 * that side knows of ({@link BlackHoleGravity#bendSource}); a field made directly bends by none.
 */
public final class DustField {
    public static final int CELL = 1024;
    public static final double MIN_RADIUS = 150;
    public static final double MAX_RADIUS = 400;
    static final double CLOUD_CHANCE = 0.32;
    /** Noise feature size relative to the cloud radius. */
    private static final double DETAIL_SCALE = 0.3;
    private static final long NOISE_SALT = 0x5D05_7C10_D5EEDL;

    private static volatile DustField cached;
    /** How many cells' clouds a field keeps ({@link #cells}): far more than its readings ask for at once; it starts over when full. */
    static final int CELLS_KEPT = 4096;

    private final long seed;
    private final SimplexNoise noise;
    @Nullable
    private final Vec3 nebulaCenter;
    private final List<DustCloud> nebula;
    private final List<DustKinds.Entry> kinds;
    /** The list {@link #kinds} was last found equal to ({@link #of(Level)}): the same list again needs no compare. */
    private volatile List<DustKinds.Entry> kindsSeen;
    private final DustBend.Source bend;
    /**
     * Each cell's cloud once worked out ({@link #cloudInCell}), shared with this field's views: a cloud is the seed's and the kinds'
     * alone, and every reading asks for up to eight cells. Both sides read it.
     */
    private final Map<Long, Optional<DustCloud>> cells;
    /** The same field bending by the server's and the client's black holes, made once per field ({@link #of(Level)}). */
    @Nullable
    private volatile DustField serverView, clientView;

    /** A field with the built-in dust kinds and no nebula (tests, tools). */
    public DustField(long seed) {
        this(seed, null, DustKinds.builtinEntries());
    }

    /**
     * @param nebulaCenter center of the {@link StarterNebula}, or null if the world has none
     * @param kinds        registered dust kinds in {@link DustKinds#ORDER}; clouds pick from them by weight
     */
    public DustField(long seed, @Nullable Vec3 nebulaCenter, List<DustKinds.Entry> kinds) {
        this.seed = seed;
        this.noise = new SimplexNoise(RandomSource.create(seed ^ NOISE_SALT));
        this.nebulaCenter = nebulaCenter;
        this.nebula = nebulaCenter == null ? List.of() : StarterNebula.pockets(nebulaCenter);
        this.kinds = List.copyOf(kinds);
        this.kindsSeen = kinds;
        this.bend = DustBend.Source.NONE;
        this.cells = new ConcurrentHashMap<>();
    }

    private DustField(DustField of, DustBend.Source bend) {
        this.seed = of.seed;
        this.noise = of.noise;
        this.nebulaCenter = of.nebulaCenter;
        this.nebula = of.nebula;
        this.kinds = of.kinds;
        this.kindsSeen = of.kindsSeen;
        this.bend = bend;
        this.cells = of.cells;
    }

    /** This field, bent by the black holes {@code bend} gives. */
    public DustField withBend(DustBend.Source bend) {
        return new DustField(this, bend);
    }

    /** The field of a deep space level, or null anywhere else (or before the seed has been synced). */
    @Nullable
    public static DustField of(Level level) {
        if (!ModDimensions.isDeepSpace(level)) {
            return null;
        }
        DustFieldSeed fieldSeed = level.getExistingDataOrNull(ModAttachments.DUST_FIELD_SEED);
        if (fieldSeed == null) {
            return null;
        }
        DustField field = cached;
        Vec3 nebula = fieldSeed.nebula().orElse(null);
        List<DustKinds.Entry> kinds = DustKinds.all(level.registryAccess());
        if (field == null || field.seed != fieldSeed.seed() || !java.util.Objects.equals(field.nebulaCenter, nebula)
                || field.kindsSeen != kinds && !field.kinds.equals(kinds)) {
            field = new DustField(fieldSeed.seed(), nebula, kinds);
            cached = field;
        } else if (field.kindsSeen != kinds) {
            field.kindsSeen = kinds;
        }
        return field.view(level);
    }

    /**
     * This field bent by the black holes {@code level}'s side knows of. The server and the client of one game share {@link #cached}, so
     * each side keeps its own view of it.
     */
    private DustField view(Level level) {
        boolean client = level.isClientSide();
        DustField view = client ? clientView : serverView;
        if (view == null) {
            view = withBend(BlackHoleGravity.bendSource(client));
            if (client) {
                clientView = view;
            } else {
                serverView = view;
            }
        }
        return view;
    }

    /** The black hole that bends the dust at {@code at}, or null. */
    @Nullable
    public DustBend.Hole bendAt(Vec3 at) {
        return bend.at(at);
    }

    /**
     * What the bend answers by now ({@link DustBend.Source#state}): while it stays equal, {@link #shown} and {@link #read} answer alike
     * for every point.
     */
    public Object bendState() {
        return bend.state();
    }

    /** The point of the field's own space the dust at {@code at} is read at: {@code at} itself away from black holes. */
    public Vec3 read(Vec3 at) {
        return DustBend.read(bend.at(at), at);
    }

    /** Where the field's own point {@code fieldPoint} (a cloud's centre, a scanner mark's vertex) is seen. */
    public Vec3 shown(Vec3 fieldPoint) {
        return DustBend.shown(bend.at(fieldPoint), fieldPoint);
    }

    /**
     * How far from {@code from}, inside {@code cloud}, its edge lies the way {@code way} (a unit vector) goes, as the dust is seen: the
     * field's own {@code radius − distance} away from black holes. Near one the way out is bent, so the edge is found along the way, to
     * a hundredth of a block, no farther than {@link #EDGE_SEARCH} times the field's own distance (the bend stretches a cloud along the
     * way in by about three times at the most). 0 when {@code from} is not inside.
     */
    public double edgeAhead(DustCloud cloud, Vec3 from, Vec3 way) {
        double own = cloud.radius() - read(from).distanceTo(cloud.center());
        if (!(own > 0.0)) {
            return 0.0;
        }
        if (bend == DustBend.Source.NONE) {
            return own;
        }
        double in = 0.0;
        double out = own;
        while (inside(cloud, from.add(way.scale(out)))) {
            in = out;
            out *= 2.0;
            if (out > own * EDGE_SEARCH) {
                return own * EDGE_SEARCH;
            }
        }
        while (out - in > 0.01) {
            double mid = (in + out) * 0.5;
            if (inside(cloud, from.add(way.scale(mid)))) {
                in = mid;
            } else {
                out = mid;
            }
        }
        return (in + out) * 0.5;
    }

    /**
     * How far from {@code from}, outside {@code cloud}, its surface lies on the way to where its centre is seen, as the dust is seen: the
     * field's own surface distance away from black holes. Near one the cloud is moved and stretched, so the surface is found along that
     * line, to a hundredth of a block: the line ends at the centre as seen, which is inside. 0 when {@code from} is inside.
     */
    public double surfaceAhead(DustCloud cloud, Vec3 from) {
        if (inside(cloud, from)) {
            return 0.0;
        }
        if (bend == DustBend.Source.NONE) {
            return Math.max(0.0, cloud.surfaceDistance(from));
        }
        Vec3 core = shown(cloud.center());
        double length = core.distanceTo(from);
        Vec3 way = core.subtract(from).scale(1.0 / length);
        double out = 0.0;
        double in = length;
        while (in - out > 0.01) {
            double mid = (in + out) * 0.5;
            if (inside(cloud, from.add(way.scale(mid)))) {
                in = mid;
            } else {
                out = mid;
            }
        }
        return (in + out) * 0.5;
    }

    /**
     * The cloud nearest {@code from} within {@code range}, as the dust is seen: found in the field's own space (near a black hole the
     * two differ), with where its centre is seen and the way to its surface as seen ({@link #surfaceAhead}, 0 inside).
     *
     * @param excludeContaining skip a cloud {@code from} is inside (for "find the next cloud")
     */
    public Optional<Sighting> sight(Vec3 from, double range, boolean excludeContaining) {
        return sight(from, range, excludeContaining, cloud -> true);
    }

    /** {@link #sight(Vec3, double, boolean)} among the clouds {@code wanted} accepts only. */
    public Optional<Sighting> sight(Vec3 from, double range, boolean excludeContaining, Predicate<DustCloud> wanted) {
        return nearest(read(from), range, excludeContaining, wanted)
                .map(cloud -> new Sighting(cloud, shown(cloud.center()), surfaceAhead(cloud, from)));
    }

    /** A cloud found by {@link #sight}: where its centre is seen, and how far its surface is as seen. */
    public record Sighting(DustCloud cloud, Vec3 centre, double distance) {
    }

    /** How many times the field's own distance {@link #edgeAhead} looks for a bent edge. */
    static final double EDGE_SEARCH = 8.0;

    private boolean inside(DustCloud cloud, Vec3 at) {
        return read(at).distanceTo(cloud.center()) <= cloud.radius();
    }

    public long seed() {
        return seed;
    }

    /** The cloud generated in a cell, if any: worked out once a cell ({@link #cells}). */
    public Optional<DustCloud> cloudInCell(int cx, int cy, int cz) {
        if (!keyed(cx) || !keyed(cy) || !keyed(cz)) {
            return cloudMadeIn(cx, cy, cz);
        }
        long key = ((long) (cx & 0x1F_FFFF) << 42) | ((long) (cy & 0x1F_FFFF) << 21) | (cz & 0x1F_FFFF);
        Optional<DustCloud> cloud = cells.get(key);
        if (cloud == null) {
            if (cells.size() >= CELLS_KEPT) {
                cells.clear();
            }
            cloud = cloudMadeIn(cx, cy, cz);
            cells.put(key, cloud);
        }
        return cloud;
    }

    /** Whether a cell coordinate fits the 21 bits {@link #cloudInCell} keys it by: every cell of a world, many times over. */
    private static boolean keyed(int cell) {
        return cell >= -0x10_0000 && cell < 0x10_0000;
    }

    /** The cloud generated in a cell, if any, worked out now. */
    Optional<DustCloud> cloudMadeIn(int cx, int cy, int cz) {
        RandomSource random = RandomSource.create(cellSeed(cx, cy, cz));
        if (random.nextDouble() >= CLOUD_CHANCE) {
            return Optional.empty();
        }
        double radius = Mth.lerp(random.nextDouble(), MIN_RADIUS, MAX_RADIUS);
        Vec3 center = new Vec3(
                (cx + random.nextDouble()) * CELL,
                (cy + random.nextDouble()) * CELL,
                (cz + random.nextDouble()) * CELL);
        ResourceLocation kind = DustKinds.pick(kinds, random.nextDouble());
        if (kind == null) {
            return Optional.empty();
        }
        double intensity = 0.6 + 0.4 * random.nextDouble();
        Vec3 offset = new Vec3(random.nextDouble() * 10_000, random.nextDouble() * 10_000, random.nextDouble() * 10_000);
        return Optional.of(new DustCloud(center, radius, kind, intensity, offset));
    }

    /** All clouds whose cells lie within {@code range} (plus the maximum radius) of {@code pos}. */
    public List<DustCloud> cloudsAround(Vec3 pos, double range) {
        double reach = range + MAX_RADIUS;
        int minX = Mth.floor((pos.x - reach) / CELL), maxX = Mth.floor((pos.x + reach) / CELL);
        int minY = Mth.floor((pos.y - reach) / CELL), maxY = Mth.floor((pos.y + reach) / CELL);
        int minZ = Mth.floor((pos.z - reach) / CELL), maxZ = Mth.floor((pos.z + reach) / CELL);
        List<DustCloud> clouds = new ArrayList<>();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    cloudInCell(x, y, z).ifPresent(clouds::add);
                }
            }
        }
        if (nebulaCenter != null && pos.distanceTo(nebulaCenter) <= reach + StarterNebula.POCKET_SPREAD) {
            clouds.addAll(nebula);
        }
        return clouds;
    }

    /** Density 0..1 of one cloud at a position. */
    public double density(DustCloud cloud, Vec3 pos) {
        double d2 = pos.distanceToSqr(cloud.center()) / (cloud.radius() * cloud.radius());
        if (d2 >= 1.0) {
            return 0.0;
        }
        double falloff = (1.0 - d2) * (1.0 - d2);
        double scale = cloud.radius() * DETAIL_SCALE;
        Vec3 o = cloud.noiseOffset();
        double detail = 0.65 + 0.35 * noise.getValue(pos.x / scale + o.x, pos.y / scale + o.y, pos.z / scale + o.z);
        return Mth.clamp(cloud.intensity() * falloff * detail, 0.0, 1.0);
    }

    /**
     * The densest cloud at a position, bent toward a black hole near it ({@link DustBend}). Clouds rarely touch; when they do the denser
     * one wins.
     */
    public Sample sample(Vec3 pos) {
        DustBend.Hole hole = bend.at(pos);
        Vec3 at = DustBend.read(hole, pos);
        DustCloud best = null;
        double bestDensity = 0.0;
        for (DustCloud cloud : cloudsAround(at, 0)) {
            double density = density(cloud, at);
            if (density > bestDensity) {
                best = cloud;
                bestDensity = density;
            }
        }
        return best == null ? Sample.NONE : new Sample(best, Mth.clamp(bestDensity * DustBend.thicken(hole, pos), 0.0, 1.0));
    }

    /**
     * The cloud whose surface is closest to {@code pos}, within {@code range} blocks of it.
     *
     * @param excludeContaining skip clouds that contain {@code pos} (for "find the next cloud")
     */
    public Optional<DustCloud> nearest(Vec3 pos, double range, boolean excludeContaining) {
        return nearest(pos, range, excludeContaining, cloud -> true);
    }

    /** {@link #nearest(Vec3, double, boolean)} among the clouds {@code wanted} accepts only. */
    public Optional<DustCloud> nearest(Vec3 pos, double range, boolean excludeContaining, Predicate<DustCloud> wanted) {
        DustCloud best = null;
        double bestDistance = Double.MAX_VALUE;
        for (DustCloud cloud : cloudsAround(pos, range)) {
            if (!wanted.test(cloud) || excludeContaining && cloud.contains(pos)) {
                continue;
            }
            double distance = Math.max(0.0, cloud.surfaceDistance(pos));
            if (distance <= range && distance < bestDistance) {
                best = cloud;
                bestDistance = distance;
            }
        }
        return Optional.ofNullable(best);
    }

    private long cellSeed(int x, int y, int z) {
        long h = seed;
        h = mix(h ^ (x * 0x9E3779B97F4A7C15L));
        h = mix(h ^ (y * 0xC2B2AE3D27D4EB4FL));
        h = mix(h ^ (z * 0x165667B19E3779F9L));
        return h;
    }

    private static long mix(long h) {
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        return h ^ (h >>> 33);
    }

    /** A density reading: the dominant cloud (null when outside every cloud) and its density there. */
    public record Sample(@Nullable DustCloud cloud, double density) {
        public static final Sample NONE = new Sample(null, 0.0);

        public boolean inCloud() {
            return cloud != null && density > 0.0;
        }
    }
}
