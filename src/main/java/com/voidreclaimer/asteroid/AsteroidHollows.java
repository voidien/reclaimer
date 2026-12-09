package com.voidreclaimer.asteroid;

import com.voidreclaimer.dust.DustKinds;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Hollow giants (IDEA-007, the ambience plan's hollow-giants): a share of the giant asteroids are hollow, a cavern inside entered through
 * a crack from the surface. An ice giant's is an ice cave, sparsely lit by ice crystals; any other's a crystal geode, its walls lined with
 * clusters of its kind. Which giants, where the cavern lies and where the crack runs come from the body's own seed alone, so every chunk
 * of the giant carves the same cavern. Config-free and pure, so it is unit-tested; {@link AsteroidChunkGenerator} carves it.
 */
public final class AsteroidHollows {
    private static final long SALT = 0x4A11_0C0F_FEE5_EEDL;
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

        /** The share of the cavern's wall cells that grow a cluster. */
        public double crystalShare() {
            return iceCave ? ICE_CAVE_CRYSTALS : GEODE_CRYSTALS;
        }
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
