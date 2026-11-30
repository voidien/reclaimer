package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.blackhole.VesselStanding;
import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/**
 * The Matter Extractor's rules (black holes Phase 6 PR 4), pure and config-free so they are unit tested: how much of its black hole
 * kind's yield (the kind's {@code extractor} block, what a held station earns at the inner band's edge) an extractor earns, from how deep
 * it works, where its vessel stands, how many extractors work the same black hole and how much of the power it wants it has; and what one
 * pass earns, with the fraction of a roll carried to the next. The numbers are the recommended defaults of the Running page's rows
 * {@code n1130a-bh6-depth}, {@code -orbit-bonus}, {@code -share} and {@code -power}; the server pass that reads them comes later.
 */
public final class ExtractorRules {
    /** The depth curve's power: the last few radii before the inner band pay most (row n1130a-bh6-depth). */
    public static final double DEPTH_POWER = 1.5;
    /** A carried fraction this close under a whole roll is that roll: sixty passes of a sixtieth add to 0.999…, not 1. */
    private static final double WHOLE = 1e-9;

    private ExtractorRules() {}

    /**
     * How much of its kind's yield an extractor this deep earns, depths in the black hole's edge radii: nothing at or beyond the working
     * band, rising as {@code ((working - depth) / (working - inner))^1.5} to all of it at the inner band's edge, and no more inside it (the
     * inner band only tears). A band of no width earns nothing.
     */
    public static double depthShare(double depth, double innerBand, double workingBand) {
        if (!(depth < workingBand) || !(innerBand < workingBand)) {
            return 0.0;
        }
        if (depth <= innerBand) {
            return 1.0;
        }
        return Math.pow((workingBand - depth) / (workingBand - innerBand), DEPTH_POWER);
    }

    /** What its vessel's standing earns: {@code orbit} in orbit, {@code held} held still by its Station Anchor, nothing otherwise. */
    public static double standingShare(VesselStanding.Standing standing, double orbit, double held) {
        return switch (standing) {
            case ORBIT -> Math.max(0.0, orbit);
            case HELD -> Math.max(0.0, held);
            case NONE -> 0.0;
        };
    }

    /**
     * The share of the power it wants that it has, from 0 to 1: unpowered it stops, part powered it runs at that share (row
     * n1130a-bh6-power). Wanting none, it always has all.
     */
    public static double powerShare(long held, long wanted) {
        if (wanted <= 0) {
            return 1.0;
        }
        return Math.max(0.0, Math.min(1.0, (double) held / wanted));
    }

    /**
     * The whole share of its kind's yield an extractor earns: its depth, standing and power shares together, and its own divided among the
     * {@code working} extractors on that black hole (row n1130a-bh6-share: a second one on the same hole adds nothing). Fewer than one
     * working counts as one.
     */
    public static double share(double depth, double standing, double power, int working) {
        double share = depth * standing * power / Math.max(1, working);
        return share > 0.0 && Double.isFinite(share) ? share : 0.0;
    }

    /**
     * What a pass of {@code seconds} at {@code share} of a yield of {@code rollsPerMinute} and {@code dustPerMinute} earns: the whole
     * rolls of its loot table, with the fraction left carried to the next pass, and the dust of each kind (none of a kind that earns
     * nothing). A pass that earns nothing keeps what was carried.
     */
    public static Pass pass(double rollsPerMinute, Map<ResourceLocation, Float> dustPerMinute, double share, double seconds,
                            double carriedRolls) {
        double carried = Double.isFinite(carriedRolls) && carriedRolls > 0.0 ? carriedRolls : 0.0;
        double minutes = share * seconds / 60.0;
        if (!(minutes > 0.0) || !Double.isFinite(minutes)) {
            return new Pass(0, carried, Map.of());
        }
        double rolls = carried + Math.max(0.0, rollsPerMinute) * minutes;
        int whole = (int) Math.min(Integer.MAX_VALUE, Math.floor(rolls + WHOLE));
        Map<ResourceLocation, Float> dust = new TreeMap<>();
        dustPerMinute.forEach((kind, perMinute) -> {
            float earned = (float) (perMinute * minutes);
            if (earned > 0f) {
                dust.put(kind, earned);
            }
        });
        return new Pass(whole, Math.max(0.0, rolls - whole), dust);
    }

    /**
     * What one pass earns.
     *
     * @param rolls        how many times to roll the kind's loot table now
     * @param carriedRolls the fraction of a roll carried to the next pass, under 1
     * @param dust         dust kind id to the amount earned
     */
    public record Pass(int rolls, double carriedRolls, Map<ResourceLocation, Float> dust) {
        public Pass {
            dust = Collections.unmodifiableMap(new TreeMap<>(dust));
        }
    }
}
