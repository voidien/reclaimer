package com.voidreclaimer.asteroid;

import com.voidreclaimer.dust.DustKinds;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Hollow giants (IDEA-007, the ambience plan's hollow-giants): a share of the giant asteroids are hollow, a cavern inside entered through
 * a crack from the surface. An ice giant's is an ice cave, sparsely lit by ice crystals; any other's a crystal geode, its walls lined with
 * clusters of its kind. Which giants, where the cavern lies and where the crack runs come from the body's own seed alone, so every chunk
 * of the giant carves the same cavern. Config-free and pure, so it is unit-tested; {@link AsteroidChunkGenerator} carves it.
 */
public final class AsteroidHollows {
    private static final long SALT = 0x4A11_0C0F_FEE5_EEDL;
    /** A draw of its own for an ice cave's cache, apart from the hollow's. */
    private static final long CACHE_SALT = 0x1CE0_CAC4_E5EE_D5L;
    /** A draw of its own for where on the wall the cache lies. */
    private static final long SPOT_SALT = 0x5B07_0FCA_C4E1_CE5L;
    /** How many seeded directions are tried for the cache's spot before the far wall is taken. */
    public static final int CACHE_DRAWS = 16;
    /** The cavern's radius, as a share of the body's own half-widths along each axis. */
    public static final double CAVERN = 0.3;
    /** How far the cavern's middle lies from the body's, as a share of its half-widths: clear of the middle, where a Dense Core sits. */
    public static final double OFFSET = 0.35;
    /** Half the crack's width, in blocks: wide enough for a Mech to fly through. */
    public static final double CRACK_HALF_WIDTH = 3.0;
    /** The share of a geode's wall cells that grow a cluster. */
    public static final double GEODE_CRYSTALS = 0.35;
    /** The share of an ice cave's wall cells that grow a cluster: a pale glow here and there. */
    public static final double ICE_CAVE_CRYSTALS = 0.06;

    private AsteroidHollows() {}

    /**
     * A giant's hollow: its cavern's direction from the body's middle (a unit vector in the body's own scaled space), and whether it is an
     * ice cave rather than a geode.
     */
    public record Hollow(double dx, double dy, double dz, boolean iceCave) {
        /** Whether the block whose middle is at (x, y, z) is carved out of {@code body}: inside the cavern, or in the crack out of it. */
        public boolean carves(AsteroidBody body, double x, double y, double z) {
            double nx = (x - body.center().x) / body.rx();
            double ny = (y - body.center().y) / body.ry();
            double nz = (z - body.center().z) / body.rz();
            double cx = nx - OFFSET * dx;
            double cy = ny - OFFSET * dy;
            double cz = nz - OFFSET * dz;
            if (cx * cx + cy * cy + cz * cz < CAVERN * CAVERN) {
                return true;
            }
            // The crack: on the cavern's side, past its middle, within CRACK_HALF_WIDTH blocks of the line out from the body's middle.
            if (nx * dx + ny * dy + nz * dz <= OFFSET) {
                return false;
            }
            double bx = dx * body.rx();
            double by = dy * body.ry();
            double bz = dz * body.rz();
            double length = Math.sqrt(bx * bx + by * by + bz * bz);
            bx /= length;
            by /= length;
            bz /= length;
            double vx = x - body.center().x;
            double vy = y - body.center().y;
            double vz = z - body.center().z;
            double along = vx * bx + vy * by + vz * bz;
            double px = vx - along * bx;
            double py = vy - along * by;
            double pz = vz - along * bz;
            return px * px + py * py + pz * pz < CRACK_HALF_WIDTH * CRACK_HALF_WIDTH;
        }

        /** The middle of the cavern in {@code body}. */
        public Vec3 cavern(AsteroidBody body) {
            return body.center().add(OFFSET * dx * body.rx(), OFFSET * dy * body.ry(), OFFSET * dz * body.rz());
        }

        /**
         * Where this cave's frozen-in cache lies in {@code body} (cave-cache-place, row n1209c-cache-place): a spot on the cave wall drawn
         * from the body's seed, so it is the same at every load. From the cavern's middle a seeded direction is walked to the first cell left
         * uncarved; the cache's face ({@link Cache#open}) is the one of its sides whose neighbour is carved that looks most back along the
         * walk, so it opens onto the cavern. A draw whose walk leaves the body (out through the crack) or finds no open side is drawn again,
         * up to {@link #CACHE_DRAWS} times, and then the far wall from the crack is taken ({@link #farWall}). Null if the cavern's middle
         * block is not carved, or no wall is found at all.
         */
        @Nullable
        public Cache cacheAt(AsteroidBody body) {
            BlockPos middle = middle(body);
            if (!carves(body, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5)) {
                return null;
            }
            double reach = 2 * body.maxExtent();
            long hash = mix(body.noiseSeed() ^ SPOT_SALT);
            for (int draw = 0; draw < CACHE_DRAWS; draw++) {
                double up = unit(mix(hash + 2L * draw)) * 2.0 - 1.0;
                double turn = unit(mix(hash + 2L * draw + 1)) * 2.0 * Math.PI;
                double flat = Math.sqrt(1.0 - up * up);
                Cache cache = wallAlong(body, middle, flat * Math.cos(turn), up, flat * Math.sin(turn), reach);
                if (cache != null) {
                    return cache;
                }
            }
            return farWall(body);
        }

        /** The first uncarved cell walking from {@code middle}'s centre along the unit (vx, vy, vz), with its open face, or null. */
        @Nullable
        private Cache wallAlong(AsteroidBody body, BlockPos middle, double vx, double vy, double vz, double reach) {
            double ox = middle.getX() + 0.5;
            double oy = middle.getY() + 0.5;
            double oz = middle.getZ() + 0.5;
            for (double t = 0.25; t < reach; t += 0.25) {
                BlockPos at = BlockPos.containing(ox + vx * t, oy + vy * t, oz + vz * t);
                double x = at.getX() + 0.5;
                double y = at.getY() + 0.5;
                double z = at.getZ() + 0.5;
                if (!body.contains(x, y, z)) {
                    return null;
                }
                if (!carves(body, x, y, z)) {
                    Direction open = null;
                    double best = -Double.MAX_VALUE;
                    for (Direction side : Direction.values()) {
                        BlockPos next = at.relative(side);
                        if (carves(body, next.getX() + 0.5, next.getY() + 0.5, next.getZ() + 0.5)) {
                            double back = -(side.getStepX() * vx + side.getStepY() * vy + side.getStepZ() * vz);
                            if (back > best) {
                                best = back;
                                open = side;
                            }
                        }
                    }
                    return open == null ? null : new Cache(at, open);
                }
            }
            return null;
        }

        private BlockPos middle(AsteroidBody body) {
            return BlockPos.containing(body.center().x + OFFSET * dx * body.rx(), body.center().y + OFFSET * dy * body.ry(),
                    body.center().z + OFFSET * dz * body.rz());
        }

        /**
         * The far wall from the crack (where ice-cave-cache first put every cache): the first cell left uncarved going from the cavern's
         * middle block straight along the axis most against the crack, its face toward the cavern open. Null if the walk leaves the body
         * before it meets a wall, or the cavern's middle block is not carved.
         */
        @Nullable
        public Cache farWall(AsteroidBody body) {
            BlockPos middle = middle(body);
            if (!carves(body, middle.getX() + 0.5, middle.getY() + 0.5, middle.getZ() + 0.5)) {
                return null;
            }
            double ax = Math.abs(dx * body.rx());
            double ay = Math.abs(dy * body.ry());
            double az = Math.abs(dz * body.rz());
            Direction away = ax >= ay && ax >= az ? (dx > 0 ? Direction.WEST : Direction.EAST)
                    : ay >= az ? (dy > 0 ? Direction.DOWN : Direction.UP) : (dz > 0 ? Direction.NORTH : Direction.SOUTH);
            int steps = (int) Math.ceil(2 * body.maxExtent());
            BlockPos at = middle;
            for (int i = 0; i < steps; i++) {
                at = at.relative(away);
                double x = at.getX() + 0.5;
                double y = at.getY() + 0.5;
                double z = at.getZ() + 0.5;
                if (!body.contains(x, y, z)) {
                    return null;
                }
                if (!carves(body, x, y, z)) {
                    return new Cache(at, away.getOpposite());
                }
            }
            return null;
        }

        /** The share of the cavern's wall cells that grow a cluster. */
        public double crystalShare() {
            return iceCave ? ICE_CAVE_CRYSTALS : GEODE_CRYSTALS;
        }
    }

    /** An ice cave's cache: the cell it is frozen into, and its face open to the cavern. */
    public record Cache(BlockPos at, Direction open) {}

    /** Whether {@code body}'s cave holds a frozen-in cache: a {@code share} of them, drawn from its seed apart from whether it is hollow. */
    public static boolean holdsCache(AsteroidBody body, double share) {
        return unit(mix(body.noiseSeed() ^ CACHE_SALT)) < share;
    }

    /** {@code body}'s hollow, or null: only a giant, and a {@code share} of them, drawn from its seed. */
    @Nullable
    public static Hollow of(AsteroidBody body, double share) {
        if (body.size() != AsteroidBody.Size.GIANT) {
            return null;
        }
        long hash = mix(body.noiseSeed() ^ SALT);
        if (unit(hash) >= share) {
            return null;
        }
        // A direction spread evenly over the sphere.
        double up = unit(mix(hash + 1)) * 2.0 - 1.0;
        double turn = unit(mix(hash + 2)) * 2.0 * Math.PI;
        double flat = Math.sqrt(1.0 - up * up);
        return new Hollow(flat * Math.cos(turn), up, flat * Math.sin(turn), body.kind().equals(DustKinds.ICE));
    }

    /**
     * Where a wreck hides (hollow-hidden-wreck): the cavern middle of the hollow giant among {@code bodies} nearest {@code at} whose cavern
     * middle lies inside the box, or null with none. Pure.
     */
    @Nullable
    public static BlockPos hideaway(List<AsteroidBody> bodies, double share, BlockPos at, int minX, int maxX, int minZ, int maxZ, int floor, int ceiling) {
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (AsteroidBody body : bodies) {
            Hollow hollow = of(body, share);
            if (hollow == null) {
                continue;
            }
            Vec3 middle = hollow.cavern(body);
            BlockPos cavern = BlockPos.containing(middle);
            if (cavern.getX() < minX || cavern.getX() > maxX || cavern.getZ() < minZ || cavern.getZ() > maxZ || cavern.getY() < floor || cavern.getY() > ceiling) {
                continue;
            }
            double distance = cavern.distSqr(at);
            if (distance < bestDistance) {
                best = cavern;
                bestDistance = distance;
            }
        }
        return best;
    }

    private static long mix(long h) {
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }

    private static double unit(long h) {
        return (h >>> 11) * 0x1.0p-53;
    }
}
