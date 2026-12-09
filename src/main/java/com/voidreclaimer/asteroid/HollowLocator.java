package com.voidreclaimer.asteroid;

import javax.annotation.Nullable;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Finds the hollow giant nearest a point, for {@code /void_reclaimer asteroid locate hollow|ice_cave|geode} (locate-hollow): its cavern's
 * middle, the crack's mouth on the surface and, for an ice cave, its cache's cell. Read-only and pure: the same field, point and shares give
 * the same answer, so it is unit-tested; the command and its GameTest read the real field through it.
 */
public final class HollowLocator {
    /** Columns of cells searched each way: 48 cells is about 49,000 blocks, far enough to meet an ice cave in most worlds. */
    public static final int RINGS = 48;
    /** The step, in blocks, of the walk out along the crack to its mouth. */
    private static final double STEP = 0.5;

    private HollowLocator() {}

    /** A hollow giant found: the body, its hollow, the cavern's middle, the crack's mouth, and its cache's cell (null if it holds none). */
    public record Found(AsteroidBody body, AsteroidHollows.Hollow hollow, Vec3 cavern, Vec3 mouth, @Nullable AsteroidHollows.Cache cache) {}

    /**
     * Where {@code hollow}'s crack opens on {@code body}'s surface: the first point outside the body, going from the cavern's middle out
     * along the crack's line, which runs from the body's middle through the cavern's.
     */
    public static Vec3 mouth(AsteroidBody body, AsteroidHollows.Hollow hollow) {
        Vec3 cavern = hollow.cavern(body);
        Vec3 out = new Vec3(hollow.dx() * body.rx(), hollow.dy() * body.ry(), hollow.dz() * body.rz()).normalize();
        int steps = (int) Math.ceil(2 * body.maxExtent() / STEP);
        Vec3 at = cavern;
        for (int i = 0; i < steps && body.contains(at.x, at.y, at.z); i++) {
            at = at.add(out.scale(STEP));
        }
        return at;
    }

    /**
     * The hollow giant of {@code field} whose cavern middle is nearest {@code from}, within {@code rings} columns of cells each way, or null.
     * {@code iceCave} true wants only ice caves, false only geodes, null either; {@code minY} to {@code maxY} are the heights the world builds, as a
     * body whose middle lies outside them is never made.
     */
    @Nullable
    public static Found nearest(AsteroidField field, Vec3 from, int rings, double hollowShare, double cacheShare, @Nullable Boolean iceCave,
                                int minY, int maxY) {
        int cx0 = Mth.floor(from.x / AsteroidField.CELL);
        int cz0 = Mth.floor(from.z / AsteroidField.CELL);
        AsteroidBody best = null;
        AsteroidHollows.Hollow bestHollow = null;
        double bestDistance = Double.MAX_VALUE;
        for (int cx = cx0 - rings; cx <= cx0 + rings; cx++) {
            for (int cz = cz0 - rings; cz <= cz0 + rings; cz++) {
                for (int cy = Math.floorDiv(minY, AsteroidField.CELL); cy <= Math.floorDiv(maxY, AsteroidField.CELL); cy++) {
                    for (AsteroidBody body : field.bodiesIn(cx, cy, cz)) {
                        if (body.size() != AsteroidBody.Size.GIANT || body.center().y < minY || body.center().y >= maxY + 1) {
                            continue;
                        }
                        AsteroidHollows.Hollow hollow = AsteroidHollows.of(body, hollowShare);
                        if (hollow == null || (iceCave != null && hollow.iceCave() != iceCave)) {
                            continue;
                        }
                        double distance = hollow.cavern(body).distanceToSqr(from);
                        if (distance < bestDistance) {
                            best = body;
                            bestHollow = hollow;
                            bestDistance = distance;
                        }
                    }
                }
            }
        }
        if (best == null) {
            return null;
        }
        return new Found(best, bestHollow, bestHollow.cavern(best), mouth(best, bestHollow), IceCaches.cacheOf(best, hollowShare, cacheShare));
    }
}
