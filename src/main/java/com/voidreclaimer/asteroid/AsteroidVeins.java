package com.voidreclaimer.asteroid;

import com.voidreclaimer.api.asteroid.AsteroidVein;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import javax.annotation.Nullable;

/** Which vein a block of an asteroid belongs to. Pure and worked out from the body alone, so it can be asked without loading a chunk. */
public final class AsteroidVeins {
    /** A share of the rock, and the noise value that many blocks lie above: measured, since the noise bunches round the middle. */
    private static final double[][] SHARE_TO_NOISE = {{0.0, 1.0}, {0.005, 0.841}, {0.01, 0.791}, {0.02, 0.727}, {0.03, 0.681}, {0.04, 0.643}, {0.05, 0.611},
            {0.06, 0.583}, {0.08, 0.534}, {0.1, 0.491}, {0.15, 0.403}, {0.2, 0.331}, {0.3, 0.208}, {0.5, 0.0}, {1.0, -1.0}};

    private AsteroidVeins() {}

    /** The veins that can run through {@code body}, in a fixed order, so a pack that adds one doesn't move the others. */
    public static List<AsteroidVein> of(AsteroidBody body, Collection<AsteroidVein> all) {
        return all.stream()
                .filter(vein -> body.radius() >= vein.minRadius() && (vein.kinds().isEmpty() || vein.kinds().contains(body.kind())))
                .sorted(Comparator.comparing(vein -> vein.block().toString()))
                .toList();
    }

    /** The vein at the block centred on (x, y, z), of {@code veins} from {@link #of}, or null for plain rock, as near spawn. */
    @Nullable
    public static AsteroidVein at(AsteroidBody body, List<AsteroidVein> veins, double x, double y, double z) {
        return at(body, veins, 1.0, x, y, z);
    }

    /**
     * The same in a body {@code richness} times as rich as near spawn ({@link #richness}): each vein fills its {@link #share} of the
     * rock there.
     */
    @Nullable
    public static AsteroidVein at(AsteroidBody body, List<AsteroidVein> veins, double richness, double x, double y, double z) {
        double out = body.outwards(x, y, z);
        for (AsteroidVein vein : veins) {
            // Surface noise pushes rock out past 1, and a vein with no depth goes all the way out with it.
            if (vein.depth() <= 0.0 || out <= 1.0 - vein.depth()) {
                long seed = body.noiseSeed() ^ (vein.block().hashCode() * 0x9E3779B97F4A7C15L);
                double width = vein.width();
                if (AsteroidBody.noise(seed, x / width, y / width, z / width) > noiseAbove(share(vein, richness))) {
                    return vein;
                }
            }
        }
        return null;
    }

    /**
     * How many times as rich as near spawn a body {@code distance} blocks out is: 1 up to {@code from}, 2 at {@code doubleAt}, and on
     * in a straight line up to {@code most}. A {@code doubleAt} no further than {@code from} turns it off.
     */
    public static double richness(double distance, double from, double doubleAt, double most) {
        if (!(distance > from) || doubleAt <= from) {
            return 1.0;
        }
        return Math.min(Math.max(1.0, most), 1.0 + (distance - from) / (doubleAt - from));
    }

    /** The share of the rock {@code vein} fills where the rock is {@code richness} times as rich, by its own {@code richer_far}; all of it at most. */
    public static double share(AsteroidVein vein, double richness) {
        return Math.min(1.0, vein.share() * (1.0 + (Math.max(1.0, richness) - 1.0) * vein.richerFar()));
    }

    /** The noise value that {@code share} of the rock lies above. */
    static double noiseAbove(double share) {
        for (int i = 1; i < SHARE_TO_NOISE.length; i++) {
            double[] high = SHARE_TO_NOISE[i];
            if (share <= high[0]) {
                double[] low = SHARE_TO_NOISE[i - 1];
                return low[1] + (high[1] - low[1]) * (share - low[0]) / (high[0] - low[0]);
            }
        }
        return -1.0;
    }
}
