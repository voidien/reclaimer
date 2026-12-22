package com.voidreclaimer.ship.motion;

import com.voidreclaimer.space.OrbitPath;
import java.util.function.DoublePredicate;

/**
 * Whether a vessel that was unloaded catches up when it wakes, and how far (black holes Phase 5, the orbit catch-up's verdict, the
 * owner's answers n1129d-bh5-catch-up, n1129j-catchup-* and n1129k-wake-*). Pure: the wake gathers the facts and the path
 * ({@link OrbitPath#walk}) and asks here: {@link ShipCatchUp} does, as a vessel wakes behind.
 */
public final class ShipCatchUpRules {
    private ShipCatchUpRules() {}

    /** How many points along a path are looked at for dust (n1129j-catchup-dust: frozen when any is in a cloud). */
    public static final int DUST_LOOKS = 32;

    /**
     * Why a vessel does not catch up. A fixed set by design ({@code extension-points.md}, "Fixed sets"): the owner's answers name these
     * and no others. NOT_READY, BURIED and SPARED are the wake's, found as it carries a plan out: its landing never loaded ({@code NOT_READY}), it
     * lies buried with no point to meet as a crash (n1129k-wake-buried), or an addon spared it from the edge (n1129k-wake-spared).
     */
    public enum Reason {
        NO_STAMP, NO_TIME, OFF, AWAY_FROM_ROW, CANCELLED, ATTRACTOR, ANCHOR_HOLDS, JOINED, TOUCHING, NO_HOLE, OUT_OF_REACH, DUST, BAD_PLAN,
        NOT_READY, BURIED, SPARED,
        /** A parked Helm aboard holds it (the owner's yes to n1212c-idea-parked-helm-holds-catchup); after the others, so old ids keep their places. */
        HELM_PARKED
    }

    /**
     * What the vessel's remembered row says: it has a time stamp ({@code stamped}), it woke within half a block of its row's place
     * ({@code samePlace}, else Sable's 90% is all it gets), and an addon cancelled its resume ({@code cancelled}, ShipResumeEvent).
     */
    public record Row(boolean stamped, boolean samePlace, boolean cancelled) {}

    /**
     * The live facts: the catch-up is switched on (config, n1129j-catchup-switch), the level has the test attractor (its scene stays
     * frozen, 2026-11-08), an Anchor aboard holds the vessel (it stays, as held: n1129k-wake-anchor-short), and it is joined to another
     * vessel by a clamp, a tow, a rope, a spring or a docking connector (n1129j-catchup-joined, catchup-joined), or it touches another loaded vessel joined to it by nothing, as a ship parked on a
     * station's pad (it stays where it woke: the owner, n1129l-wake-touching, 2026-11-29); and a Helm aboard holds it with its parking hold
     * ({@code helmParked}: nobody seated, no script, no clamp holding it, a thruster aboard able to push; it stays where it woke, as an Anchor's does, n1212c-idea-parked-helm-holds-catchup).
     */
    public record Flags(boolean on, boolean attractor, boolean anchorHolds, boolean joined, boolean touching, boolean helmParked) {
        /** The flags with no parked Helm aboard. */
        public Flags(boolean on, boolean attractor, boolean anchorHolds, boolean joined, boolean touching) {
            this(on, attractor, anchorHolds, joined, touching, false);
        }
    }

    /** The verdict: go along {@code path}, or stay where it woke for {@code reason}. */
    public sealed interface Verdict permits Go, Stay {}

    public record Go(OrbitPath.Path path) implements Verdict {}

    public record Stay(Reason reason) implements Verdict {}

    /**
     * The seconds a vessel catches up: its whole ticks away ({@link ShipSpeeds#awayTicks}) up to the cap, the rest forgotten
     * (n1129k-wake-cap-rest; the cap is config, n1129j-catchup-far-clock and n1129k-wake-cap-number); -1 with no stamp, or with a cap of 0,
     * which turns the catch-up off.
     */
    public static double seconds(long awayTicks, long capTicks) {
        if (awayTicks < 0 || capTicks <= 0) {
            return -1;
        }
        return Math.min(awayTicks, capTicks) / 20.0;
    }

    /**
     * Whether a vessel catches up: the row's gates, then the live ones, then where it is, then the path. {@code path} is its path for
     * {@link #seconds} (null with no black hole whose pull reaches near it); {@code inReach} whether it woke in that black hole's reach
     * (a vessel drifting outside every reach stays frozen, n1129k-wake-drifters); {@code lap} its orbit's lap in seconds, infinite when not
     * bound; {@code dusty} whether the path at a second is in a dust cloud, asked {@link #DUST_LOOKS} times over the path up to its fate
     * (past a crossing of the edge it is gone; one lap at most, as an orbit repeats), only while {@code dragOn} (cloud drag is on).
     */
    public static Verdict verdict(Row row, long awayTicks, long capTicks, Flags flags, OrbitPath.Path path, boolean inReach, double lap,
            DoublePredicate dusty, boolean dragOn) {
        if (!row.stamped() || awayTicks < 0) {
            return new Stay(Reason.NO_STAMP);
        }
        if (awayTicks == 0) {
            return new Stay(Reason.NO_TIME);
        }
        if (!flags.on() || capTicks <= 0) {
            return new Stay(Reason.OFF);
        }
        if (!row.samePlace()) {
            return new Stay(Reason.AWAY_FROM_ROW);
        }
        if (row.cancelled()) {
            return new Stay(Reason.CANCELLED);
        }
        if (flags.attractor()) {
            return new Stay(Reason.ATTRACTOR);
        }
        if (flags.anchorHolds()) {
            return new Stay(Reason.ANCHOR_HOLDS);
        }
        if (flags.joined()) {
            return new Stay(Reason.JOINED);
        }
        // After the joins: a docked Helm does not park (the clamp holds it), and a clamp or a tow reads truer as why it stayed.
        if (flags.helmParked()) {
            return new Stay(Reason.HELM_PARKED);
        }
        if (flags.touching()) {
            return new Stay(Reason.TOUCHING);
        }
        if (path == null) {
            return new Stay(Reason.NO_HOLE);
        }
        if (!inReach) {
            return new Stay(Reason.OUT_OF_REACH);
        }
        if (dragOn && dustOnTheWay(path, lap, dusty)) {
            return new Stay(Reason.DUST);
        }
        var end = path.end().at();
        if (!Double.isFinite(path.endsAt()) || !Double.isFinite(end.x) || !Double.isFinite(end.y) || !Double.isFinite(end.z)) {
            return new Stay(Reason.BAD_PLAN);
        }
        return new Go(path);
    }

    /** Whether any of {@link #DUST_LOOKS} evenly spaced seconds in (0, the fate's time, one lap at most] is in dust. */
    static boolean dustOnTheWay(OrbitPath.Path path, double lap, DoublePredicate dusty) {
        double span = Math.min(path.endsAt(), lap > 0 ? lap : Double.POSITIVE_INFINITY);
        if (!(span > 0)) {
            return false;
        }
        boolean found = false;
        for (int i = 1; i <= DUST_LOOKS; i++) {
            if (dusty.test(span * i / DUST_LOOKS)) {
                found = true;
            }
        }
        return found;
    }
}
