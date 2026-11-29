package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Kepler's laws for an orbit that was unloaded and catches up when it loads (black holes Phase 5, n1129d-bh5-catch-up). */
class OrbitAdvanceTest {
    /** A medium black hole: an edge of 24 blocks and a pull a starter Drone just escapes at 3 r. */
    private static final double GM = 12.0 * 72 * 72;
    private static final Vec3 CENTRE = new Vec3(34410, 710, 22989);

    private static double energy(OrbitMath.Flight flight) {
        return flight.velocity().lengthSqr() / 2 - GM / flight.at().distanceTo(CENTRE);
    }

    private static Vec3 momentum(OrbitMath.Flight flight) {
        return flight.at().subtract(CENTRE).cross(flight.velocity());
    }

    private static void near(Vec3 expected, Vec3 actual, double within, String what) {
        assertTrue(expected.distanceTo(actual) <= within, what + ": expected " + expected + " but was " + actual);
    }

    @Test
    void aQuarterLapOfACircleTurnsItAQuarterRoundTheMiddleAtTheSameSpeed() {
        double r = 120;
        double v = Math.sqrt(GM / r);
        double lap = 2 * Math.PI * r / v;
        OrbitMath.Flight after = OrbitMath.advance(GM, CENTRE, CENTRE.add(r, 0, 0), new Vec3(0, 0, v), lap / 4);
        near(CENTRE.add(0, 0, r), after.at(), 1e-6, "a quarter lap on");
        near(new Vec3(-v, 0, 0), after.velocity(), 1e-6, "going the other way along x");
    }

    @Test
    void anEllipseComesBackToWhereItWasAfterALapAndKeepsItsEnergyAndMomentumOnTheWay() {
        Vec3 at = CENTRE.add(60, 5, -20);
        Vec3 velocity = new Vec3(4, 1, 28);
        OrbitMath.Elements orbit = OrbitMath.elements(GM, CENTRE, at, velocity);
        assertTrue(orbit.bound() && orbit.eccentricity() > 0.2, "an ellipse: " + orbit);
        OrbitMath.Flight start = new OrbitMath.Flight(at, velocity);
        OrbitMath.Flight lap = OrbitMath.advance(GM, CENTRE, at, velocity, orbit.period());
        near(at, lap.at(), 1e-6, "a whole lap on");
        near(velocity, lap.velocity(), 1e-6, "at the same speed");
        OrbitMath.Flight part = OrbitMath.advance(GM, CENTRE, at, velocity, 0.37 * orbit.period());
        assertEquals(energy(start), energy(part), 1e-6 * Math.abs(energy(start)), "its energy");
        near(momentum(start), momentum(part), 1e-6 * momentum(start).length(), "its angular momentum");
    }

    @Test
    void daysAwayAreTheSameAsTheLastPartOfALap() {
        Vec3 at = CENTRE.add(60, 5, -20);
        Vec3 velocity = new Vec3(4, 1, 28);
        double period = OrbitMath.elements(GM, CENTRE, at, velocity).period();
        OrbitMath.Flight soon = OrbitMath.advance(GM, CENTRE, at, velocity, 0.25 * period);
        OrbitMath.Flight later = OrbitMath.advance(GM, CENTRE, at, velocity, 5000.25 * period);
        near(soon.at(), later.at(), 1e-4, "5,000 laps later");
        near(soon.velocity(), later.velocity(), 1e-4, "at the same speed");
        // Where it must be, not only where a quarter lap puts it: a lap of the wrong length would land both alike.
        double r = 120;
        double v = Math.sqrt(GM / r);
        double lap = 2 * Math.PI * r / v;
        OrbitMath.Flight round = OrbitMath.advance(GM, CENTRE, CENTRE.add(r, 0, 0), new Vec3(0, 0, v), 1000.75 * lap);
        near(CENTRE.add(0, 0, -r), round.at(), 1e-3, "a circle 1,000 and three quarter laps on is three quarters round");
        near(new Vec3(v, 0, 0), round.velocity(), 1e-3, "going along x again");
    }

    @Test
    void itFollowsTheSamePathAsThePullStepByStep() {
        // The pull as the game gives it (OrbitMath.pull, inside the reach), in steps of a thousandth of a second, by velocity Verlet.
        Vec3 at = CENTRE.add(-50, 0, 70);
        Vec3 velocity = new Vec3(-18, 2, -9);
        double seconds = 12.0;
        double dt = 0.001;
        Vec3 x = at;
        Vec3 v = velocity;
        Vec3 a = OrbitMath.pull(CENTRE, x, GM, 1e9, 1.0);
        for (int i = 0; i < Math.round(seconds / dt); i++) {
            x = x.add(v.scale(dt)).add(a.scale(dt * dt / 2));
            Vec3 next = OrbitMath.pull(CENTRE, x, GM, 1e9, 1.0);
            v = v.add(a.add(next).scale(dt / 2));
            a = next;
        }
        OrbitMath.Flight kepler = OrbitMath.advance(GM, CENTRE, at, velocity, seconds);
        near(x, kepler.at(), 0.01, "where the steps took it");
        near(v, kepler.velocity(), 0.01, "how fast the steps had it go");
    }

    @Test
    void fasterThanEscapeItGoesOutOnAHyperbolaKeepingItsEnergyAndMomentum() {
        Vec3 at = CENTRE.add(100, 0, 0);
        Vec3 velocity = new Vec3(10, 0, 1.6 * Math.sqrt(2 * GM / 100));
        OrbitMath.Flight start = new OrbitMath.Flight(at, velocity);
        assertTrue(energy(start) > 0, "not bound");
        OrbitMath.Flight after = OrbitMath.advance(GM, CENTRE, at, velocity, 30);
        assertEquals(energy(start), energy(after), 1e-6 * energy(start), "its energy");
        near(momentum(start), momentum(after), 1e-6 * momentum(start).length(), "its angular momentum");
        assertTrue(after.at().distanceTo(CENTRE) > 600, "it has gone far out: " + after.at().distanceTo(CENTRE));
    }

    @Test
    void withNoTimeNoPullOrAtTheMiddleNothingBends() {
        Vec3 at = CENTRE.add(60, 0, 0);
        Vec3 velocity = new Vec3(0, 0, 20);
        near(at, OrbitMath.advance(GM, CENTRE, at, velocity, 0).at(), 0, "no time");
        near(at.add(0, 0, 200), OrbitMath.advance(0, CENTRE, at, velocity, 10).at(), 1e-9, "no pull: a straight line");
        near(CENTRE, OrbitMath.advance(GM, CENTRE, CENTRE, velocity, 10).at(), 0, "at the middle it stays");
    }
}
