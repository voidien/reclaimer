package com.voidreclaimer.debug.showcase.factory;

import com.voidreclaimer.dust.DustCloud;
import com.voidreclaimer.dust.DustField;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/**
 * Where the showcase's Cloud Siphon stands: the densest spot of the nearest dust cloud that is dense enough for a siphon, worked out from
 * the field alone, so it is the same in every build of one world and needs no chunk loaded. Pure, so it can be unit tested.
 */
public final class DenseSpot {
    /** Grid points from the middle of a cloud to its edge, each way, that the search tries. */
    private static final int STEPS = 8;
    /** How far out from a cloud's middle the search looks, as a share of its radius: density falls off fast beyond it. */
    private static final double SHARE = 0.7;
    /**
     * How close to a cloud's middle the spot may come: the deep space wing's {@code dust_cloud} exhibit stands there, and two rooms that
     * overlap would clear each other.
     */
    static final double MIDDLE_GAP = 48;

    private DenseSpot() {}

    /**
     * The densest spot, at least {@code minDensity}, of the nearest cloud whose surface is within {@code reach} of {@code from}, with y
     * from {@code minY} to {@code maxY}, {@link #MIDDLE_GAP} or more from the cloud's middle and not where {@code keepOut} says; empty if
     * no cloud in reach has one.
     */
    public static Optional<BlockPos> find(DustField field, Vec3 from, double reach, double minDensity, int minY, int maxY, Predicate<BlockPos> keepOut) {
        List<DustCloud> clouds = field.cloudsAround(from, reach).stream()
                .filter(cloud -> Math.max(0, cloud.surfaceDistance(from)) <= reach)
                .sorted(Comparator.<DustCloud>comparingDouble(cloud -> Math.max(0, cloud.surfaceDistance(from)))
                        .thenComparingDouble(cloud -> cloud.center().x).thenComparingDouble(cloud -> cloud.center().z))
                .toList();
        for (DustCloud cloud : clouds) {
            Optional<BlockPos> spot = densest(field, cloud, minDensity, minY, maxY, keepOut);
            if (spot.isPresent()) {
                return spot;
            }
        }
        return Optional.empty();
    }

    /** The densest grid point of {@code cloud} that the field's own sample agrees is at least {@code minDensity}. */
    static Optional<BlockPos> densest(DustField field, DustCloud cloud, double minDensity, int minY, int maxY, Predicate<BlockPos> keepOut) {
        double step = cloud.radius() * SHARE / STEPS;
        BlockPos best = null;
        double bestDensity = -1;
        for (int i = -STEPS; i <= STEPS; i++) {
            for (int j = -STEPS; j <= STEPS; j++) {
                for (int k = -STEPS; k <= STEPS; k++) {
                    BlockPos at = BlockPos.containing(cloud.center().add(i * step, j * step, k * step));
                    if (at.getY() < minY || at.getY() > maxY || Vec3.atCenterOf(at).distanceTo(cloud.center()) < MIDDLE_GAP || keepOut.test(at)) {
                        continue;
                    }
                    double density = field.density(cloud, Vec3.atCenterOf(at));
                    if (density > bestDensity) {
                        best = at;
                        bestDensity = density;
                    }
                }
            }
        }
        if (best == null || bestDensity < minDensity) {
            return Optional.empty();
        }
        // Where two clouds overlap the siphon reads the denser, which must be dense too, and the other's middle must be clear as well.
        Vec3 spot = Vec3.atCenterOf(best);
        boolean clear = field.cloudsAround(spot, 0).stream().allMatch(other -> other.center().distanceTo(spot) >= MIDDLE_GAP);
        return clear && field.sample(spot).density() >= minDensity ? Optional.of(best) : Optional.empty();
    }
}
