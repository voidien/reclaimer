package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.OrbitMath;
import com.voidreclaimer.space.OrbitPath;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The orbit catch-up's verdict (black holes Phase 5; the owner's answers n1129j-catchup-* and n1129k-wake-*). */
class ShipCatchUpRulesTest {
    private static final double EDGE = 24;
    private static final double GM = 12.0 * 72 * 72;
    private static final Vec3 CENTRE = new Vec3(34410, 710, 22989);
    private static final OrbitPath.Hole HOLE = new OrbitPath.Hole(CENTRE, GM, EDGE, 2 * EDGE, 20 * EDGE);
    private static final ShipCatchUpRules.Row ROW = new ShipCatchUpRules.Row(true, true, false);
    private static final ShipCatchUpRules.Flags ON = new ShipCatchUpRules.Flags(true, false, false, false, false);
    private static final long CAP = 24_000;

    private static OrbitPath.Path path(Vec3 out, Vec3 velocity, double seconds) {
        return OrbitPath.walk(HOLE, new OrbitMath.Flight(CENTRE.add(out), velocity), seconds, OrbitPath.Limits.NONE, 0);
    }

    /** A circle 120 b out, 30 s on: an ordinary orbit to catch up. */
    private static final OrbitPath.Path CIRCLE = path(new Vec3(120, 0, 0), new Vec3(0, 0, Math.sqrt(GM / 120)), 30);
    private static final double CIRCLE_LAP = 2 * Math.PI * 120 / Math.sqrt(GM / 120);

    private static ShipCatchUpRules.Verdict verdict(ShipCatchUpRules.Row row, long away, long cap, ShipCatchUpRules.Flags flags, OrbitPath.Path path,
            boolean inReach) {
        return ShipCatchUpRules.verdict(row, away, cap, flags, path, inReach, CIRCLE_LAP, t -> false, true);
    }

    private static void stays(ShipCatchUpRules.Reason reason, ShipCatchUpRules.Verdict verdict) {
        assertEquals(new ShipCatchUpRules.Stay(reason), verdict);
    }

    @Test
    void theSecondsCaughtUpAreTheTicksAwayUpToTheCapTheRestForgotten() {
        assertEquals(-1, ShipCatchUpRules.seconds(-1, CAP), "no stamp: none");
        assertEquals(-1, ShipCatchUpRules.seconds(600, 0), "a cap of 0 turns it off");
        assertEquals(0, ShipCatchUpRules.seconds(0, CAP), 1e-12);
        assertEquals(30, ShipCatchUpRules.seconds(600, CAP), 1e-12, "600 ticks are 30 seconds");
        assertEquals(1200, ShipCatchUpRules.seconds(CAP, CAP), 1e-12, "a day away is a day");
        assertEquals(1200, ShipCatchUpRules.seconds(10 * CAP, CAP), 1e-12, "ten days away catch up one day and forget the rest");
    }

    @Test
    void eachGateStopsItForItsOwnReasonInOrder() {
        stays(ShipCatchUpRules.Reason.NO_STAMP, verdict(new ShipCatchUpRules.Row(false, true, false), 600, CAP, ON, CIRCLE, true));
        stays(ShipCatchUpRules.Reason.NO_TIME, verdict(ROW, 0, CAP, ON, CIRCLE, true));
        stays(ShipCatchUpRules.Reason.OFF, verdict(ROW, 600, CAP, new ShipCatchUpRules.Flags(false, false, false, false, false), CIRCLE, true));
        stays(ShipCatchUpRules.Reason.OFF, verdict(ROW, 600, 0, ON, CIRCLE, true));
        stays(ShipCatchUpRules.Reason.AWAY_FROM_ROW, verdict(new ShipCatchUpRules.Row(true, false, false), 600, CAP, ON, CIRCLE, true));
        stays(ShipCatchUpRules.Reason.CANCELLED, verdict(new ShipCatchUpRules.Row(true, true, true), 600, CAP, ON, CIRCLE, true));
        stays(ShipCatchUpRules.Reason.ATTRACTOR, verdict(ROW, 600, CAP, new ShipCatchUpRules.Flags(true, true, false, false, false), CIRCLE, true));
        stays(ShipCatchUpRules.Reason.JOINED, verdict(ROW, 600, CAP, new ShipCatchUpRules.Flags(true, false, false, true, false), CIRCLE, true));
        stays(ShipCatchUpRules.Reason.TOUCHING, verdict(ROW, 600, CAP, new ShipCatchUpRules.Flags(true, false, false, false, true), CIRCLE, true));
        stays(ShipCatchUpRules.Reason.NO_HOLE, verdict(ROW, 600, CAP, ON, null, true));
        stays(ShipCatchUpRules.Reason.OUT_OF_REACH, verdict(ROW, 600, CAP, ON, CIRCLE, false));
        assertEquals(new ShipCatchUpRules.Go(CIRCLE), verdict(ROW, 600, CAP, ON, CIRCLE, true), "with every gate open it goes");
    }

    /**
     * A parked Helm aboard keeps the vessel where it woke, as an Anchor does (n1212c-idea-parked-helm-holds-catchup): after the joins, which
     * read truer (a docked Helm does not park), and before touching, its reach and the path; without it the same vessel goes.
     */
    @Test
    void aParkedHelmKeepsItsVesselWhereItWokeAfterTheJoinsAndBeforeTheRest() {
        ShipCatchUpRules.Flags parked = new ShipCatchUpRules.Flags(true, false, false, false, false, true);
        stays(ShipCatchUpRules.Reason.HELM_PARKED, verdict(ROW, 600, CAP, parked, CIRCLE, true));
        assertEquals(new ShipCatchUpRules.Go(CIRCLE), verdict(ROW, 600, CAP, new ShipCatchUpRules.Flags(true, false, false, false, false, false), CIRCLE, true),
                "with its Helm not parked it goes");
        stays(ShipCatchUpRules.Reason.ANCHOR_HOLDS, verdict(ROW, 600, CAP, new ShipCatchUpRules.Flags(true, false, true, false, false, true), CIRCLE, true));
        stays(ShipCatchUpRules.Reason.JOINED, verdict(ROW, 600, CAP, new ShipCatchUpRules.Flags(true, false, false, true, false, true), CIRCLE, true));
        stays(ShipCatchUpRules.Reason.HELM_PARKED, verdict(ROW, 600, CAP, new ShipCatchUpRules.Flags(true, false, false, false, true, true), CIRCLE, true));
        stays(ShipCatchUpRules.Reason.HELM_PARKED, verdict(ROW, 600, CAP, parked, null, false));
        stays(ShipCatchUpRules.Reason.CANCELLED, verdict(new ShipCatchUpRules.Row(true, true, true), 600, CAP, parked, CIRCLE, true));
    }

    @Test
    void aHeldStationStaysWhereAnUnheldDeckAtRestIsLost() {
        OrbitPath.Path fall = path(new Vec3(0, 0, 5 * EDGE), Vec3.ZERO, 60);
        stays(ShipCatchUpRules.Reason.ANCHOR_HOLDS, verdict(ROW, 1200, CAP, new ShipCatchUpRules.Flags(true, false, true, false, false), fall, true));
        ShipCatchUpRules.Verdict go = verdict(ROW, 1200, CAP, ON, fall, true);
        assertTrue(go instanceof ShipCatchUpRules.Go g && g.path().fate() == OrbitPath.Fate.LOST, "unheld, at rest, it falls in: " + go);
    }

    @Test
    void dustOnTheWayFreezesItButNotPastTheEdgeNorWithDragOff() {
        // In a cloud only from 10 to 11 s along a 30 s orbit: one of the 32 looks finds it.
        assertEquals(new ShipCatchUpRules.Stay(ShipCatchUpRules.Reason.DUST),
                ShipCatchUpRules.verdict(ROW, 600, CAP, ON, CIRCLE, true, CIRCLE_LAP, t -> t >= 10 && t <= 11, true));
        assertTrue(ShipCatchUpRules.verdict(ROW, 600, CAP, ON, CIRCLE, true, CIRCLE_LAP, t -> t >= 10 && t <= 11, false) instanceof ShipCatchUpRules.Go,
                "with cloud drag off, dust is not looked at");
        // A tail out past the reach, in a cloud only past its exit.
        OrbitPath.Path left = path(new Vec3(100, 0, 0), new Vec3(0, 0, 1.3 * Math.sqrt(2 * GM / 100)), 60);
        assertEquals(OrbitPath.Fate.LEFT, left.fate());
        double out = OrbitPath.of(GM, CENTRE, CENTRE.add(100, 0, 0), new Vec3(0, 0, 1.3 * Math.sqrt(2 * GM / 100))).firstAt(HOLE.reach(), true);
        assertEquals(new ShipCatchUpRules.Stay(ShipCatchUpRules.Reason.DUST),
                ShipCatchUpRules.verdict(ROW, 1200, CAP, ON, left, true, Double.POSITIVE_INFINITY, t -> t > out + 5, true), "dust on the tail freezes it too");
        // Lost at its crossing: dust after it does not matter.
        OrbitPath.Path fall = path(new Vec3(0, 0, 5 * EDGE), Vec3.ZERO, 60);
        assertTrue(ShipCatchUpRules.verdict(ROW, 1200, CAP, ON, fall, true, Double.POSITIVE_INFINITY, t -> t > fall.endsAt(), true) instanceof ShipCatchUpRules.Go,
                "dust past the crossing is never met");
    }

    @Test
    void dustIsAskedThirtyTwoTimesOverOneLapAtMost() {
        OrbitPath.Path long_ = path(new Vec3(120, 0, 0), new Vec3(0, 0, Math.sqrt(GM / 120)), 10 * CIRCLE_LAP);
        List<Double> asked = new ArrayList<>();
        ShipCatchUpRules.verdict(ROW, 600, CAP, ON, long_, true, CIRCLE_LAP, t -> asked.add(t) && false, true);
        assertEquals(32, asked.size(), "32 looks");
        assertTrue(asked.stream().allMatch(t -> t > 0 && t <= CIRCLE_LAP + 1e-9), "one lap at most: " + asked.get(asked.size() - 1));
    }

    /**
     * An armed guest's client came back from the logout at rest, so the catch-up sends them the hull's speed less what they have made
     * since, not the hull's change of speed (bh5-rejoin-kick): one still at rest gets the whole of the hull's speed, and one already
     * keeping up with it gets nothing.
     */
    @Test
    void anArmedGuestIsGivenTheHullsSpeedLessTheirOwn() {
        Vec3 hull = new Vec3(-13.7, 0.0, -7.6);
        Vec3 atRest = ShipCatchUp.guestKick(hull, Vec3.ZERO);
        assertTrue(atRest.distanceTo(hull) < 1e-9, "a guest at rest was sent " + atRest + ", not the hull's speed " + hull);
        Vec3 keeping = ShipCatchUp.guestKick(hull, hull.scale(1 / 20.0));
        assertTrue(keeping.length() < 1e-9, "a guest keeping up with the hull was sent " + keeping);
        Vec3 half = ShipCatchUp.guestKick(hull, new Vec3(0.5, 0.0, 0.0));
        assertTrue(half.distanceTo(new Vec3(-23.7, 0.0, -7.6)) < 1e-9, "a guest going 10 b/s along x was sent " + half);
    }
}
