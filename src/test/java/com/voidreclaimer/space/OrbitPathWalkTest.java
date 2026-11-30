package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The catch-up's path (black holes Phase 5, n1129j-catchup-unsafe): its fate, end and inner band spans, against the step oracle. */
class OrbitPathWalkTest {
    private static final double EDGE = 24;
    private static final double GM = 12.0 * 72 * 72;
    private static final Vec3 CENTRE = new Vec3(34410, 710, 22989);
    private static final OrbitPath.Hole HOLE = new OrbitPath.Hole(CENTRE, GM, EDGE, 2 * EDGE, 20 * EDGE);

    private static OrbitPath.Path walk(Vec3 out, Vec3 velocity, double seconds) {
        return OrbitPath.walk(HOLE, new OrbitMath.Flight(CENTRE.add(out), velocity), seconds, OrbitPath.Limits.NONE, 0);
    }

    @Test
    void itEndsAsTheGamesOwnPullSteppedByAThousandthOfASecondDoes() {
        Random random = new Random(1129);
        int lost = 0, left = 0, on = 0;
        for (int i = 0; i < 150; i++) {
            double r = EDGE * (1.5 + 13 * random.nextDouble());
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.3, random.nextGaussian()).normalize();
            Vec3 side = dir.cross(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian())).normalize();
            double speed = Math.sqrt(GM / r) * (0.2 + 2.2 * random.nextDouble());
            Vec3 velocity = side.scale(speed * random.nextDouble()).add(dir.scale(speed * (random.nextDouble() - 0.5)));
            double seconds = 1 + 29 * random.nextDouble();
            OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(dir.scale(r)), velocity);
            OrbitPath.Path path = OrbitPath.walk(HOLE, start, seconds, OrbitPath.Limits.NONE, 0);
            StepOracle.End oracle = StepOracle.run(HOLE, start, seconds, Double.POSITIVE_INFINITY);
            String what = "seed " + i + ": " + path + " against " + oracle;
            assertEquals(oracle.fate(), path.fate(), what);
            if (path.fate() == OrbitPath.Fate.LOST) {
                lost++;
                assertEquals(oracle.time(), path.endsAt(), 2e-3, "the crossing's time, " + what);
            } else {
                if (path.fate() == OrbitPath.Fate.LEFT) {
                    left++;
                } else {
                    on++;
                }
                assertTrue(oracle.at().distanceTo(path.end().at()) <= 0.5, "the end, " + what);
            }
        }
        assertTrue(lost > 5 && left > 5 && on > 5, "every fate is met: lost " + lost + ", left " + left + ", on " + on);
    }

    @Test
    void fallingFromRestFiveRadiiOutIsLostAtTheFreeFallTimeAndOnBeforeIt() {
        double big = 5 * EDGE;
        double scale = Math.sqrt(big * big * big / (2 * GM));
        double x = EDGE / big;
        double fall = scale * (Math.sqrt(x * (1 - x)) + Math.acos(Math.sqrt(x)));
        OrbitPath.Path lost = walk(new Vec3(0, 0, big), Vec3.ZERO, fall + 5);
        assertEquals(OrbitPath.Fate.LOST, lost.fate());
        assertEquals(fall, lost.endsAt(), 1e-6, "lost as it crosses the edge");
        assertEquals(EDGE, lost.end().at().distanceTo(CENTRE), 1e-6, "where it crosses the edge");
        OrbitPath.Path before = walk(new Vec3(0, 0, big), Vec3.ZERO, fall - 0.1);
        assertEquals(OrbitPath.Fate.ON, before.fate(), "a moment before, it is still on its way in");
    }

    @Test
    void anEllipseThatDipsInsideTheEdgeIsLostOnlyAtItsPass() {
        // At its farthest pass, 300 b out, on an ellipse whose closest pass would be 12 b: half a lap to the pass, less the last stretch.
        double ra = 300, rp = 12, a = (ra + rp) / 2;
        Vec3 velocity = new Vec3(Math.sqrt(GM * (2 / ra - 1 / a)), 0, 0);
        OrbitPath.Path path = walk(new Vec3(0, 0, ra), velocity, 100);
        double half = Math.PI * Math.sqrt(a * a * a / GM);
        assertEquals(OrbitPath.Fate.LOST, path.fate());
        assertTrue(path.endsAt() < half && path.endsAt() > half * 0.9, "lost just before its closest pass: " + path.endsAt() + " of " + half);
        assertEquals(EDGE, path.end().at().distanceTo(CENTRE), 1e-6);
        assertEquals(OrbitPath.Fate.ON, walk(new Vec3(0, 0, ra), velocity, half * 0.5).fate(), "halfway down it is not lost yet");
    }

    @Test
    void anExactGrazeOfTheEdgeIsLost() {
        // Half a second before a closest pass 24 b out, with the edge exactly at that pass as worked out, so rounding cannot put the
        // pass on either side of it, nor the start inside it.
        OrbitMath.Flight start = OrbitMath.advance(GM, CENTRE, CENTRE.add(EDGE, 0, 0), new Vec3(0, 0, Math.sqrt(GM * 1.5 / EDGE)), -0.5);
        double rp = OrbitPath.of(GM, CENTRE, start.at(), start.velocity()).rp();
        OrbitPath.Hole grazed = new OrbitPath.Hole(CENTRE, GM, rp, 2 * EDGE, 20 * EDGE);
        OrbitPath.Path path = OrbitPath.walk(grazed, start, 5, OrbitPath.Limits.NONE, 0);
        assertEquals(OrbitPath.Fate.LOST, path.fate(), "a closest pass at the edge itself is a crossing: " + path);
        assertEquals(0.5, path.endsAt(), 1e-6, "at the pass");
    }

    @Test
    void anUnboundOrbitLeavesTheReachAndGoesOnInAStraightLine() {
        Vec3 velocity = new Vec3(0, 0, 1.3 * Math.sqrt(2 * GM / 100));
        OrbitPath.Path path = walk(new Vec3(100, 0, 0), velocity, 60);
        assertEquals(OrbitPath.Fate.LEFT, path.fate());
        assertEquals(HOLE.reach(), path.exit().at().distanceTo(CENTRE), 1e-6, "it left at the reach");
        double out = OrbitPath.of(GM, CENTRE, CENTRE.add(100, 0, 0), velocity).firstAt(HOLE.reach(), true);
        Vec3 straight = path.exit().at().add(path.exit().velocity().scale(60 - out));
        assertTrue(straight.distanceTo(path.end().at()) < 1e-6, "on the straight line from its exit, at the speed it left with");
        assertEquals(path.exit().velocity(), path.end().velocity(), "no pull bends it past the reach");
    }

    @Test
    void aPathsFlightGoesAtItsConicsSpeedThenAtTheSpeedItLeftWith() {
        Vec3 velocity = new Vec3(0, 0, 1.3 * Math.sqrt(2 * GM / 100));
        OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(100, 0, 0), velocity);
        OrbitPath.Path path = OrbitPath.walk(HOLE, start, 60, OrbitPath.Limits.NONE, 0);
        double out = OrbitPath.of(GM, CENTRE, start.at(), velocity).firstAt(HOLE.reach(), true);
        OrbitMath.Flight before = OrbitPath.flight(HOLE, start, path, out / 2);
        OrbitMath.Flight conic = OrbitMath.advance(GM, CENTRE, start.at(), velocity, out / 2);
        assertTrue(before.velocity().distanceTo(conic.velocity()) < 1e-6 && before.at().distanceTo(conic.at()) < 1e-6, "its conic's before it leaves");
        OrbitMath.Flight after = OrbitPath.flight(HOLE, start, path, (out + 60) / 2);
        assertTrue(after.velocity().distanceTo(path.exit().velocity()) < 1e-9, "the speed it left with on its tail");
        assertTrue(after.at().distanceTo(OrbitPath.at(HOLE, start, path, (out + 60) / 2)) < 1e-9, "where at() says it is");
    }

    @Test
    void aPathIsOnItsConicTillItLeavesTheReachThenOnItsStraightTail() {
        Vec3 velocity = new Vec3(0, 0, 1.3 * Math.sqrt(2 * GM / 100));
        OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(100, 0, 0), velocity);
        OrbitPath.Path path = OrbitPath.walk(HOLE, start, 60, OrbitPath.Limits.NONE, 0);
        double out = OrbitPath.of(GM, CENTRE, start.at(), velocity).firstAt(HOLE.reach(), true);
        Vec3 before = OrbitPath.at(HOLE, start, path, out / 2);
        assertTrue(before.distanceTo(OrbitMath.advance(GM, CENTRE, start.at(), velocity, out / 2).at()) < 1e-6, "on its conic before it leaves");
        double later = (out + 60) / 2;
        Vec3 after = OrbitPath.at(HOLE, start, path, later);
        assertTrue(after.distanceTo(path.exit().at().add(path.exit().velocity().scale(later - out))) < 1e-6, "on its straight tail after");
        assertTrue(after.distanceTo(OrbitMath.advance(GM, CENTRE, start.at(), velocity, later).at()) > 0.01, "where the conic, bent on, is not");
        assertTrue(OrbitPath.at(HOLE, start, path, 60).distanceTo(path.end().at()) < 1e-6, "and at its end, the path's end");
        // A start already out of the reach is on its straight line from the first second.
        OrbitMath.Flight far = new OrbitMath.Flight(CENTRE.add(HOLE.reach() + 50, 0, 0), velocity);
        OrbitPath.Path straight = OrbitPath.walk(HOLE, far, 10, OrbitPath.Limits.NONE, 0);
        assertTrue(OrbitPath.at(HOLE, far, straight, 4).distanceTo(far.at().add(velocity.scale(4))) < 1e-6, "straight from a start outside the reach");
    }

    @Test
    void aCircleStaysOnItWhereKeplerPutsIt() {
        double r = 120;
        Vec3 velocity = new Vec3(0, 0, Math.sqrt(GM / r));
        OrbitPath.Path path = walk(new Vec3(r, 0, 0), velocity, 50);
        assertEquals(OrbitPath.Fate.ON, path.fate());
        assertEquals(OrbitMath.advance(GM, CENTRE, CENTRE.add(r, 0, 0), velocity, 50).at(), path.end().at());
        assertEquals(List.of(), path.bandWindows(), "a circle outside the inner band spends no time in it");
    }

    @Test
    void aTailAimedAtAnotherReachOrPastTheTopIsStoppedThere() {
        Vec3 velocity = new Vec3(0, 0, 1.3 * Math.sqrt(2 * GM / 100));
        OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(100, 0, 0), velocity);
        OrbitPath.Path free = OrbitPath.walk(HOLE, start, 60, OrbitPath.Limits.NONE, 0);
        Vec3 ahead = free.exit().at().add(free.exit().velocity().normalize().scale(800));
        OrbitPath.Ball other = new OrbitPath.Ball(ahead, 300);
        OrbitPath.Path met = OrbitPath.walk(HOLE, start, 60, new OrbitPath.Limits(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY, List.of(other)), 0);
        assertEquals(OrbitPath.Fate.CLIPPED, met.fate());
        assertEquals(300, met.end().at().distanceTo(ahead), 1e-6, "stopped at the other reach's surface");
        OrbitMath.Flight rising = new OrbitMath.Flight(CENTRE.add(100, 0, 0), new Vec3(0, 20, velocity.z));
        double top = CENTRE.y + 600;
        OrbitPath.Path capped = OrbitPath.walk(HOLE, rising, 60, new OrbitPath.Limits(Double.NEGATIVE_INFINITY, top, List.of()), 0);
        assertEquals(OrbitPath.Fate.CLIPPED, capped.fate(), "past the top: " + capped);
        assertEquals(top, capped.end().at().y, 1e-6, "stopped at the top");
    }

    @Test
    void anInclinedOrbitThatRisesPastTheTopIsStoppedOnItsConicToo() {
        double r = 120;
        Vec3 velocity = new Vec3(0, Math.sqrt(GM / r), 0);
        double top = CENTRE.y + 60;
        OrbitMath.Flight start = new OrbitMath.Flight(CENTRE.add(r, 0, 0), velocity);
        OrbitPath.Path path = OrbitPath.walk(HOLE, start, 30, new OrbitPath.Limits(Double.NEGATIVE_INFINITY, top, List.of()), 0);
        assertEquals(OrbitPath.Fate.CLIPPED, path.fate());
        assertEquals(top, path.end().at().y, 1e-6);
        StepOracle.End oracle = StepOracle.run(HOLE, start, 30, top);
        assertEquals(oracle.time(), path.endsAt(), 2e-3, "when the steps reach the top");
    }

    @Test
    void twoLapsThroughTheInnerBandAreTwoSpansAndAStartInItGoingOutIsHalfOne() {
        // An ellipse from 40 to 160 b (the band is 48 b), at its closest pass.
        double rp = 40, e = 0.6;
        Vec3 velocity = new Vec3(0, 0, Math.sqrt(GM * (1 + e) / rp));
        OrbitPath.Conic conic = OrbitPath.of(GM, CENTRE, CENTRE.add(rp, 0, 0), velocity);
        double half = conic.sinceClosest(2 * EDGE);
        OrbitPath.Path path = walk(new Vec3(rp, 0, 0), velocity, conic.period() * 1.5);
        assertEquals(2, path.bandWindows().size(), "the pass it starts at and the next: " + path.bandWindows());
        assertEquals(0, path.bandWindows().get(0).from(), 1e-9, "starting at its closest pass, the first span starts now");
        assertEquals(half, path.bandWindows().get(0).seconds(), 1e-6, "half a span: the way out of the band");
        assertEquals(2 * half, path.bandWindows().get(1).seconds(), 1e-6, "a whole span on the next pass");
        assertEquals(conic.period() - half, path.bandWindows().get(1).from(), 1e-6);
        OrbitPath.Path wider = OrbitPath.walk(HOLE, new OrbitMath.Flight(CENTRE.add(rp, 0, 0), velocity), conic.period() * 1.5, OrbitPath.Limits.NONE, 10);
        assertTrue(wider.bandWindows().get(1).seconds() > path.bandWindows().get(1).seconds(), "a hull reaching 10 b out spends longer in the band");
    }
}
