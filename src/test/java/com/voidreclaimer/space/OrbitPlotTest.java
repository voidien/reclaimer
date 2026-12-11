package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Orbital Computer's maths, {@link OrbitPlot}: its readouts, the speed to add for a circle and the predicted path's points. */
class OrbitPlotTest {
    /** A medium black hole: an edge of 24 blocks, a pull a starter Drone just escapes at 3 r, reaching 20 r. */
    private static final double EDGE = 24;
    private static final double GM = OrbitMath.strength(EDGE);
    private static final Vec3 CENTRE = new Vec3(1200, 300, -800);
    private static final OrbitPlot.Hole HOLE = new OrbitPlot.Hole(CENTRE, GM, EDGE, OrbitMath.REACH * EDGE);
    /** A big rock: 0.2 of normal pull (taken as 9.8 blocks a second squared), 40 blocks round, reaching 1.5 times that. */
    private static final OrbitPlot.Rock ROCK = new OrbitPlot.Rock(CENTRE, 0.2 * 9.8, 40, 60);

    /** At {@code r} blocks out along x, going {@code speed} along z, tipped {@code tilt} radians up out of the plane. */
    private static Vec3 at(double r) {
        return CENTRE.add(r, 0, 0);
    }

    private static Vec3 across(double speed, double tilt) {
        return new Vec3(0, speed * Math.sin(tilt), speed * Math.cos(tilt));
    }

    @Test
    void aCircleNeedsNoSpeedAddedAndItsPassesAreEqual() {
        double r = 6 * EDGE;
        Vec3 v = across(OrbitMath.circularSpeed(GM, r), 0.3);
        OrbitPlot.Readout readout = OrbitPlot.readout(HOLE, at(r), v, 12);
        assertEquals(readout.circleSpeed(), readout.speed(), 1e-9);
        assertEquals(r - EDGE, readout.closest(), 1e-6);
        assertEquals(r - EDGE, readout.farthest(), 1e-6);
        assertEquals(0, readout.burn().size(), 1e-9);
        assertEquals(0, readout.burn().seconds(), 1e-9);
        assertTrue(readout.returns());
        assertEquals(2 * Math.PI * r / readout.circleSpeed(), readout.lap(), 1e-6);
    }

    @Test
    void anEllipsesPassesAndLapAreOrbitMaths() {
        double r = 5 * EDGE;
        Vec3 v = across(0.8 * OrbitMath.circularSpeed(GM, r), 0);
        OrbitMath.Elements orbit = OrbitMath.elements(GM, CENTRE, at(r), v);
        OrbitPlot.Readout readout = OrbitPlot.readout(HOLE, at(r), v, 12);
        assertEquals(orbit.periapsis() - EDGE, readout.closest(), 1e-9);
        assertEquals(orbit.apoapsis() - EDGE, readout.farthest(), 1e-9);
        assertEquals(r - EDGE, readout.farthest(), 1e-6, "slower than a circle, it is at its farthest");
        assertEquals(orbit.period(), readout.lap(), 1e-9);
        assertTrue(readout.returns());
    }

    @Test
    void anOrbitThatLeavesTheReachOrMeetsTheEdgeHasNoLap() {
        double r = 10 * EDGE;
        OrbitPlot.Readout away = OrbitPlot.readout(HOLE, at(r), across(1.3 * OrbitMath.circularSpeed(GM, r), 0), 12);
        assertFalse(away.returns());
        assertEquals(Double.POSITIVE_INFINITY, away.lap());
        OrbitPlot.Readout falling = OrbitPlot.readout(HOLE, at(r), across(0.1 * OrbitMath.circularSpeed(GM, r), 0), 12);
        assertTrue(falling.closest() < 0, "its closest pass is inside the edge");
        assertFalse(falling.returns());
        assertEquals(Double.POSITIVE_INFINITY, falling.lap());
    }

    @Test
    void theSpeedToAddTurnsAnEllipseIntoACircle() {
        double r = 7 * EDGE;
        double thrust = 18;
        Vec3 v = new Vec3(-4, 9, 0.7 * OrbitMath.circularSpeed(GM, r));
        OrbitPlot.Readout readout = OrbitPlot.readout(HOLE, at(r), v, thrust);
        OrbitPlot.Burn burn = readout.burn();
        assertEquals(4, burn.radial(), 1e-9, "it takes away the fall toward the middle");
        assertTrue(burn.prograde() > 0, "slower than a circle, it speeds up");
        assertEquals(burn.size() / thrust, burn.seconds(), 1e-12);
        assertEquals(burn.size(), Math.hypot(burn.prograde(), burn.radial()), 1e-9, "the two parts are the whole change");
        OrbitMath.Elements after = OrbitMath.elements(GM, CENTRE, at(r), v.add(burn.change()));
        assertEquals(0, after.eccentricity(), 1e-6);
        assertEquals(r, after.periapsis(), 1e-4);
        assertEquals(r, after.apoapsis(), 1e-4);
        Vec3 normalBefore = at(r).subtract(CENTRE).cross(v).normalize();
        Vec3 normalAfter = at(r).subtract(CENTRE).cross(v.add(burn.change())).normalize();
        assertEquals(1, normalBefore.dot(normalAfter), 1e-9, "the circle stays in the plane it flew in");
        assertEquals(Double.POSITIVE_INFINITY, OrbitPlot.readout(HOLE, at(r), v, 0).burn().seconds(), "with no thrust no burn ends");
    }

    @Test
    void aBodyFallingStraightInIsSentRoundSideways() {
        double r = 8 * EDGE;
        OrbitPlot.Burn burn = OrbitPlot.readout(HOLE, at(r), new Vec3(-5, 0, 0), 12).burn();
        OrbitMath.Elements after = OrbitMath.elements(GM, CENTRE, at(r), new Vec3(-5, 0, 0).add(burn.change()));
        assertEquals(0, after.eccentricity(), 1e-6);
        assertEquals(5, burn.radial(), 1e-9);
    }

    @Test
    void theNoReturnWarningFlipsAtThePointOfNoReturn() {
        double thrust = 2 * OrbitMath.ESCAPE_THRUST;
        double point = OrbitMath.noReturn(GM, thrust, EDGE, HOLE.reach());
        assertEquals(Math.sqrt(GM / thrust), point, 1e-9);
        OrbitPlot.Readout outside = OrbitPlot.readout(HOLE, at(point + 0.01), across(OrbitMath.circularSpeed(GM, point + 0.01), 0), thrust);
        OrbitPlot.Readout inside = OrbitPlot.readout(HOLE, at(point - 0.01), across(OrbitMath.circularSpeed(GM, point - 0.01), 0), thrust);
        assertFalse(outside.dipsNoReturn());
        assertTrue(inside.dipsNoReturn());
        assertEquals(point, inside.noReturn(), 1e-9);
        double far = 10 * EDGE;
        OrbitPlot.Readout diving = OrbitPlot.readout(HOLE, at(far), across(0.3 * OrbitMath.circularSpeed(GM, far), 0), thrust);
        assertTrue(diving.dipsNoReturn(), "far out, its closest pass still dips inside the point");
    }

    @Test
    void aHolesPathIsItsEllipseRoundOneLap() {
        double r = 5 * EDGE;
        Vec3 v = across(0.9 * OrbitMath.circularSpeed(GM, r), 0.4);
        OrbitMath.Elements orbit = OrbitMath.elements(GM, CENTRE, at(r), v);
        OrbitPlot.Path path = OrbitPlot.path(HOLE, at(r), v, 120);
        List<Vec3> points = path.points();
        assertEquals(120, points.size());
        assertFalse(path.meetsEdge());
        assertFalse(path.leavesReach());
        assertEquals(0, points.getFirst().distanceTo(at(r)), 1e-6, "it starts where it is");
        assertEquals(0, points.getLast().distanceTo(at(r)), 1e-6, "and ends there a lap later");
        Vec3 normal = at(r).subtract(CENTRE).cross(v).normalize();
        double least = Double.POSITIVE_INFINITY;
        for (Vec3 point : points) {
            double d = point.distanceTo(CENTRE);
            assertTrue(d >= orbit.periapsis() - 1e-6 && d <= orbit.apoapsis() + 1e-6, "every point lies between the passes");
            assertEquals(0, point.subtract(CENTRE).dot(normal), 1e-6, "in the orbit's plane");
            least = Math.min(least, d);
        }
        assertEquals(orbit.periapsis(), least, 0.01 * orbit.periapsis(), "it goes round past its closest pass");
        OrbitMath.Flight later = OrbitMath.advance(GM, CENTRE, at(r), v, 1.0);
        Vec3 second = points.get(1);
        assertTrue(second.subtract(at(r)).dot(later.at().subtract(at(r))) > 0, "the way it flies");
    }

    @Test
    void aHolesPathIsCutAtTheEdgeAndTheReach() {
        double r = 6 * EDGE;
        OrbitPlot.Path falling = OrbitPlot.path(HOLE, at(r), across(0.2 * OrbitMath.circularSpeed(GM, r), 0), 64);
        assertTrue(falling.meetsEdge());
        assertEquals(EDGE, falling.points().getLast().distanceTo(CENTRE), 1e-6, "cut where it meets the edge");
        for (Vec3 point : falling.points()) {
            assertTrue(point.distanceTo(CENTRE) >= EDGE - 1e-6);
        }
        OrbitPlot.Path diving = OrbitPlot.path(HOLE, at(r), new Vec3(-10, 0, 0.2 * OrbitMath.circularSpeed(GM, r)), 64);
        assertTrue(diving.meetsEdge(), "coming in, before its closest pass");
        assertEquals(EDGE, diving.points().getLast().distanceTo(CENTRE), 1e-6);
        for (Vec3 point : diving.points()) {
            assertTrue(point.distanceTo(CENTRE) >= EDGE - 1e-6, "never inside the edge");
        }
        OrbitPlot.Path leaving = OrbitPlot.path(HOLE, at(r), across(2 * OrbitMath.circularSpeed(GM, r), 0), 64);
        assertTrue(leaving.leavesReach());
        assertFalse(leaving.meetsEdge());
        assertEquals(HOLE.reach(), leaving.points().getLast().distanceTo(CENTRE), 1e-6, "cut where it leaves the reach");
        OrbitPlot.Path straight = OrbitPlot.path(HOLE, at(r), new Vec3(-3, 0, 0), 64);
        assertTrue(straight.meetsEdge());
        assertEquals(EDGE, straight.points().getLast().distanceTo(CENTRE), 1e-6, "straight in, to the edge");
    }

    @Test
    void pathPointsStayFiniteAndFewWhateverComesIn() {
        double r = 6 * EDGE;
        Vec3[] velocities = {Vec3.ZERO, new Vec3(0, 0, 1e-9), new Vec3(1e-7, 0, 0), new Vec3(-50, 0, 1e-12), new Vec3(0, 0, 1e4),
                across(Math.sqrt(2) * OrbitMath.circularSpeed(GM, r), 0), new Vec3(3, -2, 1)};
        for (Vec3 v : velocities) {
            for (int asked : new int[] {-5, 0, 1, 7, 100000}) {
                List<Vec3> points = OrbitPlot.path(HOLE, at(r), v, asked).points();
                assertTrue(points.size() <= OrbitPlot.MOST_POINTS, "at most the cap");
                for (Vec3 point : points) {
                    assertTrue(Double.isFinite(point.x) && Double.isFinite(point.y) && Double.isFinite(point.z), "finite for " + v);
                    double d = point.distanceTo(CENTRE);
                    assertTrue(d >= EDGE - 1e-6 && d <= HOLE.reach() + 1e-6, "between the edge and the reach for " + v);
                }
            }
            List<Vec3> rock = OrbitPlot.path(ROCK, at(50), v).points();
            assertTrue(rock.size() <= OrbitPlot.MOST_STEPS + 1);
            for (Vec3 point : rock) {
                double d = point.distanceTo(CENTRE);
                assertTrue(Double.isFinite(d) && d >= ROCK.radius() - 1e-6 && d <= ROCK.reach() + 1e-6, "round the rock for " + v);
            }
        }
    }

    @Test
    void aRocksCircleHoldsItsRadiusForALap() {
        double r = 50;
        double circle = OrbitPlot.rockCircleSpeed(ROCK.acceleration(), r);
        assertEquals(Math.sqrt(ROCK.acceleration() * r), circle, 1e-12);
        Vec3 v = across(circle, 0.7);
        OrbitPlot.Path path = OrbitPlot.path(ROCK, at(r), v);
        assertFalse(path.meetsEdge());
        assertFalse(path.leavesReach());
        for (Vec3 point : path.points()) {
            assertEquals(r, point.distanceTo(CENTRE), 0.01 * r, "it keeps its radius");
        }
        OrbitPlot.Readout readout = OrbitPlot.readout(ROCK, at(r), v, 12);
        assertEquals(r - ROCK.radius(), readout.closest(), 1e-6);
        assertEquals(r - ROCK.radius(), readout.farthest(), 1e-6);
        assertEquals(0, readout.burn().size(), 1e-9);
        assertTrue(readout.returns());
        assertEquals(2 * Math.PI * r / circle, readout.lap(), 0.01 * readout.lap());
        assertFalse(readout.dipsNoReturn(), "a rock's pull has no point of no return");
    }

    @Test
    void aRocksPassesAreWhereTheRunTurns() {
        double r = 55;
        Vec3 v = across(0.9 * OrbitPlot.rockCircleSpeed(ROCK.acceleration(), r), 0);
        double[] passes = OrbitPlot.rockPasses(ROCK.acceleration(), at(r).subtract(CENTRE), v);
        assertEquals(r, passes[1], 1e-6, "slower than a circle, it is at its farthest");
        assertTrue(passes[0] < r);
        double least = Double.POSITIVE_INFINITY;
        for (Vec3 point : OrbitPlot.path(ROCK, at(r), v).points()) {
            least = Math.min(least, point.distanceTo(CENTRE));
        }
        assertEquals(passes[0], least, 0.01 * passes[0], "the run's closest is the closest pass");
        double[] thrown = OrbitPlot.rockPasses(ROCK.acceleration(), at(r).subtract(CENTRE), new Vec3(3, 0, 0));
        assertEquals(r + 9 / (2 * ROCK.acceleration()), thrown[1], 1e-6, "straight up, it climbs v^2 / 2a");
        assertEquals(0, thrown[0], 1e-6);
    }

    @Test
    void aRocksPathIsCutAtTheRockAndTheReach() {
        double r = 50;
        OrbitPlot.Path falling = OrbitPlot.path(ROCK, at(r), Vec3.ZERO);
        assertTrue(falling.meetsEdge());
        assertEquals(ROCK.radius(), falling.points().getLast().distanceTo(CENTRE), 0.05);
        OrbitPlot.Readout readout = OrbitPlot.readout(ROCK, at(r), Vec3.ZERO, 12);
        assertFalse(readout.returns());
        assertEquals(-ROCK.radius(), readout.closest(), 1e-6);
        OrbitPlot.Path leaving = OrbitPlot.path(ROCK, at(r), new Vec3(20, 0, 0));
        assertTrue(leaving.leavesReach());
        assertEquals(ROCK.reach(), leaving.points().getLast().distanceTo(CENTRE), 0.05);
        assertEquals(Double.POSITIVE_INFINITY, OrbitPlot.readout(ROCK, at(r), new Vec3(20, 0, 0), 12).farthest());
    }
}
