package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.flight.FlightPhysics;
import com.voidreclaimer.api.body.FlightStats;
import com.voidreclaimer.space.OrbitMath;
import java.util.ArrayDeque;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * A fall into a black hole is not capped at the body's top speed (the owner's answer of 2026-11-14), and the server's speed check
 * widens by {@link BlackHoleGravity#mostFall}: here, that no fall the flight step makes, on the starting numbers of each kind, moves a
 * body farther over the check's one-second window than its top speed and that widening allow, with no tolerance and no slack.
 */
class BlackHoleFallTest {
    private static final double EPS = 1.0E-9;
    private static final double EDGE = 8.0;
    private static final double GM = OrbitMath.strength(EDGE);
    private static final double REACH = OrbitMath.REACH * EDGE;
    /** Starter drone defaults: accel 0.03, brake 0.04, top speed 0.5 blocks/tick. */
    private static final FlightStats STARTER = new FlightStats(1.0, 0.03, 0.04, 0.5);
    private static final int WINDOW = 20;

    private static double fallAt(double distance) {
        return Math.sqrt(2.0 * GM / distance) / 20.0;
    }

    @Test
    void straightInItIsTheFallFromFarOffToTheNearerEnd() {
        assertEquals(fallAt(50), BlackHoleGravity.mostFall(Vec3.ZERO, EDGE, GM, REACH, new Vec3(100, 0, 0), new Vec3(50, 0, 0)), EPS);
        assertEquals(fallAt(50), BlackHoleGravity.mostFall(Vec3.ZERO, EDGE, GM, REACH, new Vec3(0, 50, 0), new Vec3(0, 100, 0)), EPS,
                "either way along the line");
    }

    @Test
    void aLinePastTheMiddleTakesItsNearestPointNoNearerThanTheEdge() {
        assertEquals(fallAt(30), BlackHoleGravity.mostFall(Vec3.ZERO, EDGE, GM, REACH, new Vec3(-60, 30, 0), new Vec3(60, 30, 0)), EPS,
                "a pass 30 blocks from the middle, though both ends are farther");
        assertEquals(fallAt(EDGE), BlackHoleGravity.mostFall(Vec3.ZERO, EDGE, GM, REACH, new Vec3(-40, 0, 0), new Vec3(40, 0, 0)), EPS,
                "through the middle, the fall to the edge");
        assertEquals(fallAt(EDGE), BlackHoleGravity.mostFall(Vec3.ZERO, EDGE, GM, REACH, new Vec3(2, 0, 0), new Vec3(2, 0, 0)), EPS);
    }

    @Test
    void noneForALineThatKeepsBeyondTheReach() {
        assertEquals(0.0, BlackHoleGravity.mostFall(Vec3.ZERO, EDGE, GM, REACH, new Vec3(REACH + 10, 0, 0), new Vec3(REACH + 5, 0, 0)), EPS);
        assertEquals(fallAt(REACH - 1), BlackHoleGravity.mostFall(Vec3.ZERO, EDGE, GM, REACH, new Vec3(-REACH, REACH - 1, 0),
                new Vec3(REACH, REACH - 1, 0)), EPS, "both ends beyond it, but the line between them within it");
        assertEquals(0.0, BlackHoleGravity.mostFall(Vec3.ZERO, EDGE, 0.0, REACH, new Vec3(10, 0, 0), new Vec3(9, 0, 0)), EPS, "no strength");
    }

    @Test
    void theNearestPointOfALineIsOnIt() {
        assertEquals(5.0, BlackHoleGravity.nearestOnLine(new Vec3(0, 5, 0), new Vec3(-10, 0, 0), new Vec3(10, 0, 0)), EPS);
        assertEquals(5.0, BlackHoleGravity.nearestOnLine(Vec3.ZERO, new Vec3(3, 4, 0), new Vec3(30, 40, 0)), EPS, "an end, the nearest");
        assertEquals(5.0, BlackHoleGravity.nearestOnLine(Vec3.ZERO, new Vec3(3, 4, 0), new Vec3(3, 4, 0)), EPS, "a line of no length");
    }

    @Test
    void aFallFromTheReachPassesTheTopSpeedAndKeepsWithinTheCheck() {
        for (double edge : new double[] {8.0, 24.0, 64.0}) {
            double fastest = fall(edge, new Vec3(OrbitMath.REACH * edge - 1.0, 0, 0), Vec3.ZERO);
            assertTrue(fastest > 2.0 * STARTER.maxSpeed(), "a body falling into an edge of " + edge + " got to only " + fastest);
        }
    }

    @Test
    void aBodyPassingByKeepsWithinTheCheckToo() {
        for (double edge : new double[] {8.0, 24.0, 64.0}) {
            fall(edge, new Vec3(10 * edge, 0, 0), new Vec3(0, 0, 0.45));
            fall(edge, new Vec3(4 * edge, 0, 3 * edge), new Vec3(-0.3, 0, -0.3));
        }
    }

    @Test
    void aBodyComingInAtItsTopSpeedKeepsWithinTheCheck() {
        for (double edge : new double[] {8.0, 24.0, 64.0}) {
            fall(edge, new Vec3(OrbitMath.REACH * edge - 1.0, 0, 0), new Vec3(-STARTER.maxSpeed(), 0, 0));
        }
    }

    @Test
    void speedBroughtInIsLostWithinTheCheck() {
        for (double edge : new double[] {8.0, 24.0, 64.0}) {
            double reach = OrbitMath.REACH * edge;
            double fastest = fall(edge, new Vec3(0.75 * reach, 0, 0), new Vec3(-3.0, 0, 0));
            assertTrue(fastest <= STARTER.maxSpeed() + BlackHoleGravity.mostFall(Vec3.ZERO, edge, OrbitMath.strength(edge), reach,
                    Vec3.ZERO, Vec3.ZERO) + 1.0E-9, "a body leaving a vessel's frame at 3 blocks a tick into an edge of " + edge + " went " + fastest);
        }
    }

    @Test
    void theEscapeHereIsTheFallFromFarOffToThisPlace() {
        assertEquals(fallAt(50), BlackHoleGravity.escape(Vec3.ZERO, EDGE, GM, REACH, new Vec3(0, 50, 0)), EPS);
        assertEquals(0.0, BlackHoleGravity.escape(Vec3.ZERO, EDGE, GM, REACH, new Vec3(REACH + 1, 0, 0)), EPS, "none beyond the reach");
        assertEquals(0.0, BlackHoleGravity.escape(Vec3.ZERO, EDGE, GM, REACH, new Vec3(EDGE - 1, 0, 0)), EPS, "none inside the edge");
    }

    /**
     * Flies a body with its dampener off (nothing braked, nothing held) from {@code from} at {@code velocity} toward a black hole of
     * edge {@code edge} on its kind's starting numbers, as the client moves it, until the edge takes it or 4,000 ticks pass, checking
     * every window as the server does; returns the fastest it went.
     */
    private static double fall(double edge, Vec3 from, Vec3 velocity) {
        double gm = OrbitMath.strength(edge);
        double reach = OrbitMath.REACH * edge;
        ArrayDeque<Vec3> window = new ArrayDeque<>();
        Vec3 at = from;
        Vec3 v = velocity;
        double fastest = 0.0;
        window.addLast(at);
        for (int tick = 0; tick < 4000 && at.length() > edge; tick++) {
            Vec3 pull = BlackHoleGravity.perTick(Vec3.ZERO, edge, gm, reach, at);
            v = FlightPhysics.step(v, Vec3.ZERO, true, false, STARTER, FlightPhysics.CloudDrag.NONE, 0.0, FlightPhysics.DOWN, Vec3.ZERO, 0.0,
                    pull, 0.0, BlackHoleGravity.escape(Vec3.ZERO, edge, gm, reach, at));
            at = at.add(v);
            fastest = Math.max(fastest, v.length());
            window.addLast(at);
            if (window.size() > WINDOW + 1) {
                window.removeFirst();
            }
            if (window.size() == WINDOW + 1) {
                Vec3 start = window.peekFirst();
                double allowed = FlightPhysics.allowedDistance(WINDOW, STARTER.maxSpeed()
                        + BlackHoleGravity.mostFall(Vec3.ZERO, edge, gm, reach, start, at), 1.0, 0.0);
                assertTrue(start.distanceTo(at) <= allowed, "an edge of " + edge + ": moved " + start.distanceTo(at) + " blocks in a second from "
                        + start + " to " + at + ", allowed " + allowed);
            }
        }
        return fastest;
    }
}
