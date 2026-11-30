package com.voidreclaimer.api.blackhole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

/**
 * A kind of black hole, from the synced datapack registry {@code void_reclaimer:black_hole_kind}
 * ({@code data/<namespace>/void_reclaimer/black_hole_kind/<name>.json}). Every distance is in edge radii, so a kind is its size and
 * how its bands sit around it (`docs/design/plans.md`, "Black holes and the Matter Extractor").
 *
 * @param radius     the edge's radius in blocks, the black shadow: whatever crosses it is gone for good
 * @param weight     how often a placed black hole is this kind, against the others' weights; 0 never places it, only a command does
 * @param pull       how hard it pulls, as a share of the usual pull for its size: at 1, a body with 12 blocks a second squared of thrust
 *                   (a starter Drone) can just escape at three edge radii
 * @param innerBand  hull blocks break inside this many edge radii
 * @param workingBand a Matter Extractor works inside this many edge radii, more the closer it is
 * @param reach      nothing is pulled beyond this many edge radii
 * @param sight      how far off, in blocks, it is seen as a black disc in a glowing ring (black holes Phase 3), past the render distance;
 *                   0 is never from afar
 * @param extractor  what a Matter Extractor working it yields at full output (black holes Phase 6); without one it yields nothing
 */
public record BlackHoleKind(double radius, int weight, double pull, double innerBand, double workingBand, double reach, double sight,
                            Optional<ExtractorYield> extractor) {
    public static final double DEFAULT_INNER_BAND = 2.0;
    public static final double DEFAULT_WORKING_BAND = 10.0;
    public static final double DEFAULT_REACH = 20.0;
    /** A medium one's: a kind's file that names none is seen from this far. */
    public static final double DEFAULT_SIGHT = 8_000.0;
    /** The farthest a kind can be seen from, so the server's once-a-second look stays a few regions wide. */
    public static final double MAX_SIGHT = 50_000.0;

    public static final Codec<BlackHoleKind> CODEC = RecordCodecBuilder.<BlackHoleKind>create(instance -> instance.group(
            Codec.doubleRange(1.0, 512.0).fieldOf("radius").forGetter(BlackHoleKind::radius),
            Codec.intRange(0, 1_000_000).optionalFieldOf("weight", 1).forGetter(BlackHoleKind::weight),
            Codec.doubleRange(0.01, 100.0).optionalFieldOf("pull", 1.0).forGetter(BlackHoleKind::pull),
            Codec.doubleRange(1.0, 1000.0).optionalFieldOf("inner_band", DEFAULT_INNER_BAND).forGetter(BlackHoleKind::innerBand),
            Codec.doubleRange(1.0, 1000.0).optionalFieldOf("working_band", DEFAULT_WORKING_BAND).forGetter(BlackHoleKind::workingBand),
            Codec.doubleRange(1.0, 1000.0).optionalFieldOf("reach", DEFAULT_REACH).forGetter(BlackHoleKind::reach),
            Codec.doubleRange(0.0, MAX_SIGHT).optionalFieldOf("sight", DEFAULT_SIGHT).forGetter(BlackHoleKind::sight),
            ExtractorYield.CODEC.optionalFieldOf("extractor").forGetter(BlackHoleKind::extractor)
    ).apply(instance, BlackHoleKind::new)).validate(BlackHoleKind::check);

    /** A kind that yields nothing to a Matter Extractor: the shape every kind had before {@code extractor} came. */
    public BlackHoleKind(double radius, int weight, double pull, double innerBand, double workingBand, double reach, double sight) {
        this(radius, weight, pull, innerBand, workingBand, reach, sight, Optional.empty());
    }

    /** A kind seen from the usual {@link #DEFAULT_SIGHT}: the shape every kind had before {@code sight} came. */
    public BlackHoleKind(double radius, int weight, double pull, double innerBand, double workingBand, double reach) {
        this(radius, weight, pull, innerBand, workingBand, reach, DEFAULT_SIGHT);
    }

    /** A kind of this size with the usual pull, bands and sight. */
    public static BlackHoleKind of(double radius, int weight) {
        return of(radius, weight, DEFAULT_SIGHT);
    }

    /** A kind of this size with the usual pull and bands, seen from {@code sight} blocks off. */
    public static BlackHoleKind of(double radius, int weight, double sight) {
        return new BlackHoleKind(radius, weight, 1.0, DEFAULT_INNER_BAND, DEFAULT_WORKING_BAND, DEFAULT_REACH, sight);
    }

    /** This kind, yielding {@code yield} to a Matter Extractor. */
    public BlackHoleKind withExtractor(ExtractorYield yield) {
        return new BlackHoleKind(radius, weight, pull, innerBand, workingBand, reach, sight, Optional.of(yield));
    }

    private static DataResult<BlackHoleKind> check(BlackHoleKind kind) {
        if (kind.innerBand >= kind.workingBand || kind.workingBand > kind.reach) {
            return DataResult.error(() -> "a black hole kind's bands go out in order: inner_band (" + kind.innerBand + ") under working_band ("
                    + kind.workingBand + "), and working_band no farther than reach (" + kind.reach + ")");
        }
        return DataResult.success(kind);
    }
}
