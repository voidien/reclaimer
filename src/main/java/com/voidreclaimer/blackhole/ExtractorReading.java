package com.voidreclaimer.blackhole;

import com.voidreclaimer.api.blackhole.VesselStanding;

/**
 * What a Matter Extractor's last pass read (black holes Phase 6): whether it works and, if not, why, where its vessel stands, and the
 * share of its black hole kind's full yield it earns. Made once a second by {@link MatterExtractors}; not saved, so an extractor just
 * loaded or placed has none until its first pass.
 *
 * @param why            what stops it, or {@link Why#WORKING}
 * @param standing       its vessel's standing; {@code NONE} with none
 * @param depth          how deep its vessel stands, in the black hole's edge radii; NaN with no standing
 * @param hole           the black hole's key ({@link VesselStanding#hole}); {@link VesselStanding#NO_HOLE} with none
 * @param share          the share of its kind's full yield it earns: 1 for a held station alone at the inner band's edge, twice that in
 *                       orbit by default; 0 unless working
 * @param sharing        how many extractors work that black hole, this one among them; 0 unless working
 * @param rollsPerMinute its kind's loot rolls a minute at that share; 0 unless working
 * @param workingBand    its kind's working band in edge radii, which {@link Why#OUT_OF_BAND} names; NaN with no kind
 */
public record ExtractorReading(Why why, VesselStanding.Standing standing, double depth, long hole, double share, int sharing,
                               double rollsPerMinute, double workingBand) {
    /** No reading at all: the pass has not looked yet. */
    public static final ExtractorReading NONE = stopped(Why.NOT_FORMED);

    /**
     * What stops an extractor, in the order the pass looks, or that nothing does. A fixed set: each is a rule the extractor's own line
     * and its CC peripheral name.
     */
    public enum Why {
        /** It earns its share. */
        WORKING,
        /** Its casing is not formed. */
        NOT_FORMED,
        /** It is aboard no ship or station. */
        NO_VESSEL,
        /** No black hole's pull reaches its vessel, or the server has not judged the vessel yet. */
        NO_BLACK_HOLE,
        /** Its vessel is neither in orbit nor held still by its Station Anchor. */
        NOT_IN_ORBIT_OR_HELD,
        /** Its black hole's kind has no yield (no {@code extractor} block in its data), or its standing is set to earn nothing. */
        YIELDS_NOTHING,
        /** Its vessel stands at or outside the kind's working band. */
        OUT_OF_BAND,
        /** Items it made wait for room in its output, or its dust store holds the most of every dust its kind's yield gives. */
        FULL,
        /** It has no Forge Energy. */
        UNPOWERED
    }

    /** A reading of an extractor that {@code why} stops, knowing nothing of a standing. */
    static ExtractorReading stopped(Why why) {
        return new ExtractorReading(why, VesselStanding.Standing.NONE, Double.NaN, VesselStanding.NO_HOLE, 0.0, 0, 0.0, Double.NaN);
    }

    /** A reading of an extractor that {@code why} stops, its vessel standing as {@code standing}. */
    static ExtractorReading stopped(Why why, VesselStanding standing, double workingBand) {
        return new ExtractorReading(why, standing.standing(), standing.depth(), standing.hole(), 0.0, 0, 0.0, workingBand);
    }

    /** Whether it earns anything. */
    public boolean working() {
        return why == Why.WORKING;
    }
}
