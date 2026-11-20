package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ShipStopsTest {
    /** As fast as a ship goes and still isn't swept (5/6 of a block a step at two steps a tick): Sable's own contacts are safe slower. */
    private static final double SAFE = 5.0 / 6.0 * 40.0;
    private static final int PASSES = 8;
    private static final int ROUNDS = 4;
    private static final ShipStops.Closing CENTRES = (hitter, hit, way) -> new Vector3d(hitter.velocity).sub(hit == null ? new Vector3d() : hit.velocity).dot(way);

    /** Two bodies touching ({@code b} -1: the world's blocks), {@code into} the way from {@code a} into the other. */
    private record Contact(int a, int b, Vector3d into) {}

    /** A world of bodies all touching at the start of a step, run through the sweep's passes and rounds as {@code ShipSweeper} does. */
    private static final class World {
        final List<ShipStops.Body> bodies = new ArrayList<>();
        final List<Contact> contacts = new ArrayList<>();
        final List<String> log = new ArrayList<>();
        boolean ranOut;
        /** Shuffles what each body sees every round, when set: the game's order is by box and obstacle, not the world first. */
        Random order;
        /** Gives every stop an addon may share a random share, when set: energy can grow then, by the addon's choice. */
        Random shares;

        ShipStops.Body body(double mass, double x, double y, double z) {
            ShipStops.Body body = new ShipStops.Body(mass, new Vector3d(x, y, z));
            bodies.add(body);
            return body;
        }

        void touch(int a, int b, Vector3d into) {
            contacts.add(new Contact(a, b, new Vector3d(into).normalize()));
        }

        double energy() {
            return bodies.stream().mapToDouble(body -> 0.5 * body.mass * body.velocity.lengthSquared()).sum();
        }

        /** The passes: each fast body, in order, stops against what it touches and closes on, the world's blocks first. */
        void run(Random bounces) {
            for (int pass = 0; pass < PASSES; pass++) {
                boolean changed = false;
                for (int i = 0; i < bodies.size(); i++) {
                    ShipStops.Body moving = bodies.get(i);
                    if (moving.velocity.length() <= SAFE) {
                        continue;
                    }
                    Set<Contact> skip = new HashSet<>();
                    for (int round = 0; round < ROUNDS; round++) {
                        boolean met = false;
                        for (Contact contact : seenFrom(i)) {
                            if (skip.contains(contact)) {
                                continue;
                            }
                            int other = contact.a() == i ? contact.b() : contact.a();
                            Vector3d into = contact.a() == i ? contact.into() : new Vector3d(contact.into()).negate();
                            ShipStops.Body otherBody = other < 0 ? null : bodies.get(other);
                            if (CENTRES.along(moving, otherBody, into) <= ShipStops.NOT_CLOSING) {
                                continue;
                            }
                            ShipStops.Stop stop = ShipStops.plan(moving, otherBody, into, CENTRES);
                            if (stop != null) {
                                if (stop.bounceable()) {
                                    stop.bounce = bounces.nextInt(3) / 2.0;
                                }
                                if (shares != null && stop.shareable()) {
                                    stop.share = shares.nextDouble();
                                }
                                log.add(String.format(Locale.ROOT, "pass %d body %d %s %s along %s closing %.1f%s bounce %.1f", pass, i,
                                        stop.fixed ? "fixed" : stop.sandwich ? "sandwich" : "shared", other < 0 ? "wall" : "body " + other, stop.way,
                                        stop.closing, stop.squeezed > 0 ? " squeezed " + stop.squeezed : "", stop.bounce));
                                boolean[] slow = new boolean[bodies.size()];
                                for (int b = 0; b < bodies.size(); b++) {
                                    slow[b] = bodies.get(b).velocity.length() <= SAFE;
                                }
                                changed |= ShipStops.apply(stop) > ShipStops.SETTLED;
                                // A ship the stop made fast is swept in the next pass, however small the change.
                                for (int b = 0; b < bodies.size(); b++) {
                                    changed |= slow[b] && bodies.get(b).velocity.length() > SAFE;
                                }
                            }
                            // Still closing where they touch (a stop along a wall leaves what slides along it): looked at again, as the sweep does.
                            double left = CENTRES.along(moving, otherBody, into);
                            changed |= left > ShipStops.SETTLED;
                            if (left <= ShipStops.NOT_CLOSING) {
                                skip.add(contact);
                            }
                            met = true;
                            break;
                        }
                        if (!met) {
                            break;
                        }
                    }
                }
                if (!changed) {
                    return;
                }
                if (pass == PASSES - 1) {
                    ranOut = true;
                }
            }
        }

        /** The contacts body {@code i} is in, the world's blocks first, as the sweep gathers them. */
        List<Contact> seenFrom(int i) {
            List<Contact> seen = new ArrayList<>();
            contacts.stream().filter(contact -> contact.a() == i && contact.b() < 0).forEach(seen::add);
            contacts.stream().filter(contact -> contact.b() >= 0 && (contact.a() == i || contact.b() == i)).forEach(seen::add);
            if (order != null) {
                java.util.Collections.shuffle(seen, order);
            }
            return seen;
        }

        /** The fastest closing left at a contact with a fast body in it, above a creep: Sable's own contacts could let that through. */
        double unsafeClosing() {
            double worst = 0.0;
            for (Contact contact : contacts) {
                ShipStops.Body a = bodies.get(contact.a());
                ShipStops.Body b = contact.b() < 0 ? null : bodies.get(contact.b());
                boolean fast = a.velocity.length() > SAFE || (b != null && b.velocity.length() > SAFE);
                if (fast) {
                    worst = Math.max(worst, CENTRES.along(a, b, contact.into()));
                    if (worst <= ShipStops.SETTLED) {
                        worst = 0.0;
                    }
                }
            }
            return worst;
        }

        String describe() {
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < bodies.size(); i++) {
                text.append(String.format(Locale.ROOT, "body %d mass %.1f now %s; ", i, bodies.get(i).mass, bodies.get(i).velocity));
            }
            return text + "contacts " + contacts + "; stops " + log;
        }
    }

    private static Vector3d randomUnit(Random random) {
        Vector3d v = new Vector3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
        return v.lengthSquared() < 1.0E-9 ? new Vector3d(1, 0, 0) : v.normalize();
    }

    private static double mass(Random random) {
        return Math.exp(random.nextDouble() * Math.log(300.0));
    }

    private static void check(World world, Random bounces, String what) {
        double before = world.energy();
        world.run(bounces);
        double after = world.energy();
        if (world.shares == null && after > before * (1.0 + 1.0E-9) + 1.0E-6) {
            fail(String.format(Locale.ROOT, "%s gained energy, %.1f to %.1f: %s", what, before, after, world.describe()));
        }
        if (world.ranOut || world.unsafeClosing() > ShipStops.NOT_CLOSING) {
            fail(String.format(Locale.ROOT, "%s didn't settle (ran out %s, still closing %.3f): %s", what, world.ranOut, world.unsafeClosing(), world.describe()));
        }
    }

    @Test
    void aShipPushedIntoAWallStopsAndSoDoesTheOnePushingIt() {
        World world = new World();
        world.body(100.0, 200, 0, 0);
        world.body(1.0, 0, 0, 0);
        world.touch(0, 1, new Vector3d(1, 0, 0));
        world.touch(1, -1, new Vector3d(1, 0, 0));
        world.run(new Random(0) {
            @Override
            public int nextInt(int bound) {
                return 0;
            }
        });
        assertTrue(!world.ranOut, world.describe());
        assertEquals(0.0, world.bodies.get(0).velocity.x, 1.0E-9, world.describe());
        assertEquals(0.0, world.bodies.get(1).velocity.x, 1.0E-9, world.describe());
    }

    @Test
    void aHeldShipSlidingAlongItsWallIsNoPaddleAtAnAngle() {
        // The reviewer's case: held against +x, sliding at 200 along its wall; a ship 100 times heavier meets it on a turned face.
        ShipStops.Body held = new ShipStops.Body(1.0, new Vector3d(0, 0, -200));
        held.heldInto = new Vector3d(1, 0, 0);
        ShipStops.Body ram = new ShipStops.Body(100.0, new Vector3d(40, 0, 0));
        double before = 0.5 * held.mass * held.velocity.lengthSquared() + 0.5 * ram.mass * ram.velocity.lengthSquared();
        ShipStops.Stop stop = ShipStops.plan(ram, held, new Vector3d(1, 0, 1).normalize(), CENTRES);
        assertNotNull(stop);
        assertTrue(stop.fixed, "pressed toward its wall, it stands for the wall");
        assertEquals(1.0, stop.way.x, 1.0E-9, "along the wall's way only, not the turned face");
        assertEquals(40.0, stop.closing, 1.0E-9, "the slide along the wall doesn't feed the closing");
        stop.bounce = 1.0;
        ShipStops.apply(stop);
        double after = 0.5 * held.mass * held.velocity.lengthSquared() + 0.5 * ram.mass * ram.velocity.lengthSquared();
        assertEquals(-40.0, ram.velocity.x, 1.0E-9);
        assertTrue(after <= before + 1.0E-6, "no energy gained: " + before + " to " + after);
    }

    @Test
    void aHeldShipHitSideOnAlongItsWallIsSharedByMass() {
        // Held against +x, still; an equal ship comes up from below along the wall, drifting toward it too.
        ShipStops.Body held = new ShipStops.Body(1.0, new Vector3d());
        held.heldInto = new Vector3d(1, 0, 0);
        ShipStops.Body rising = new ShipStops.Body(1.0, new Vector3d(50, 200, 0));
        ShipStops.Stop stop = ShipStops.plan(rising, held, new Vector3d(0, 1, 0), CENTRES);
        assertNotNull(stop);
        assertTrue(!stop.fixed && !stop.sandwich, "side-on, the held ship is like any other, though the other drifts toward its wall");
        ShipStops.apply(stop);
        assertEquals(100.0, held.velocity.y, 1.0E-9, "shoved along its wall");
        assertEquals(100.0, rising.velocity.y, 1.0E-9);
        assertEquals(50.0, rising.velocity.x, 1.0E-9, "its drift toward the wall is for the wall to stop, not the held ship");
    }

    @Test
    void aShipHeldAgainstTheFloorPushingAnotherIntoAWallStillStops() {
        // The reviewer's corner: the ram held against the floor (-y), pushing a block into a side wall (+x), 169 to 1.
        World world = new World();
        world.body(169.0, 200, -5, 0);
        world.body(1.0, 0, 0, 0);
        world.touch(0, -1, new Vector3d(0, -1, 0));
        world.touch(0, 1, new Vector3d(1, 0, 0));
        world.touch(1, -1, new Vector3d(1, 0, 0));
        check(world, new Random(1), "a corner");
    }

    @Test
    void twoShipsBetweenTwoWallsDontRattle() {
        World world = new World();
        world.body(1.0, -200, 0, 0);
        world.body(1.0, 200, 0, 0);
        world.touch(0, -1, new Vector3d(-1, 0, 0));
        world.touch(0, 1, new Vector3d(1, 0, 0));
        world.touch(1, -1, new Vector3d(1, 0, 0));
        // Every stop a full bounce.
        check(world, new Random(2) {
            @Override
            public int nextInt(int bound) {
                return bound - 1;
            }
        }, "a cradle");
    }

    /** Chains of two or three ships in a row against a wall, a second wall behind them half the time: by mass and any bounce. */
    @Test
    void chainsBetweenWallsNeverGainEnergyAndAlwaysSettle() {
        Random random = new Random(20261105L);
        for (int run = 0; run < 20_000; run++) {
            World world = new World();
            int count = 2 + random.nextInt(2);
            for (int i = 0; i < count; i++) {
                world.body(mass(random), random.nextDouble() * 400 - 200, random.nextDouble() * 20 - 10, 0);
            }
            for (int i = 0; i + 1 < count; i++) {
                world.touch(i, i + 1, new Vector3d(1, 0, 0));
            }
            world.touch(count - 1, -1, new Vector3d(1, 0, 0));
            if (random.nextBoolean()) {
                world.touch(0, -1, new Vector3d(-1, 0, 0));
            }
            check(world, random, "chain " + run);
        }
    }

    /**
     * Two or three ships touching at random angles, against walls at random angles: corners, slides and turned faces; what each sees in any
     * order, and a pair sometimes touching twice at turned angles, as a ship's merged boxes can.
     */
    @Test
    void shipsAtAnglesAgainstWallsAtAnglesNeverGainEnergyAndAlwaysSettle() {
        Random random = new Random(51101L);
        for (int run = 0; run < 20_000; run++) {
            World world = angled(random);
            check(world, random, "angled " + run);
        }
    }

    /** The same with every share an addon may set chosen at random, an armoured ram anywhere: energy can grow, but it always settles. */
    @Test
    void withAnyAddonShareEverythingStillSettles() {
        Random random = new Random(424242L);
        for (int run = 0; run < 20_000; run++) {
            World world = angled(random);
            world.shares = new Random(random.nextLong());
            check(world, random, "shared " + run);
        }
    }

    private static World angled(Random random) {
        {
            World world = new World();
            world.order = new Random(random.nextLong());
            int count = 2 + random.nextInt(2);
            for (int i = 0; i < count; i++) {
                Vector3d v = randomUnit(random).mul(random.nextDouble() * 200);
                world.body(mass(random), v.x, v.y, v.z);
            }
            for (int i = 0; i + 1 < count; i++) {
                world.touch(i, i + 1, randomUnit(random));
            }
            int walls = 1 + random.nextInt(3);
            for (int w = 0; w < walls; w++) {
                world.touch(random.nextInt(count), -1, randomUnit(random));
            }
            if (random.nextInt(3) == 0) {
                // A pair touching twice, at turned angles.
                Contact twice = world.contacts.get(random.nextInt(count - 1));
                world.touch(twice.a(), twice.b(), new Vector3d(twice.into()).add(randomUnit(random).mul(0.4)));
            }
            return world;
        }
    }

    /** How many random turns {@link #theTurnStopTakesOffOnlyTheTurnIntoTheWall} tries: a million before a change to it lands. */
    private static final int TURN_STOPS = 200_000;

    /**
     * The turn stop (n1116z-i113-turn-stop): whatever the spin, the arm, the wall and the ship's inertia, it takes off exactly the turn's
     * closing at the point (or what is asked, if less), by the smallest change of spin or as a push on that point would, never adds a
     * closing, and never adds turning energy; it leaves a turn that does not close alone.
     */
    @Test
    void theTurnStopTakesOffOnlyTheTurnIntoTheWall() {
        Random random = new Random(20261117L);
        int weighed = 0;
        for (int i = 0; i < TURN_STOPS; i++) {
            Vector3d spin = gaussian(random).mul(Math.exp(random.nextGaussian() * 2.0));
            Vector3d arm = gaussian(random).mul(Math.exp(random.nextGaussian() * 2.0));
            Vector3d way = gaussian(random).normalize();
            Matrix3d inverse = random.nextInt(5) == 0 ? null : randomInverseInertia(random);
            Vector3d u = new Vector3d(arm).cross(way);
            double own = spin.dot(u);
            int pick = random.nextInt(3);
            double asked = pick == 0 ? own : pick == 1 ? own * random.nextDouble() : own * (1.0 + 3.0 * random.nextDouble());
            ShipStops.TurnStop stop = ShipStops.turnStopBy(spin, arm, way, asked, inverse);
            Vector3d change = stop.change();
            assertEquals(0.0, change.distance(ShipStops.turnStop(spin, arm, way, asked, inverse)), 0.0, "turnStop is not what turnStopBy changed");
            Vector3d after = new Vector3d(spin).add(change);
            String what = String.format(Locale.ROOT, "spin %s arm %s way %s asked %.6f inverse %s", spin, arm, way, asked, inverse);
            if (asked <= ShipStops.NOT_CLOSING || own <= 0.0 || u.lengthSquared() < 1.0E-12) {
                assertEquals(0.0, change.length(), 0.0, "nothing to stop, but it turned: " + what);
                continue;
            }
            double scale = Math.max(1.0, Math.abs(own));
            assertEquals(own - Math.min(asked, own), after.dot(u), 1.0E-9 * scale, "it took off the wrong amount: " + what);
            Vector3d pushed = inverse == null ? new Vector3d(u) : inverse.transform(u, new Vector3d());
            boolean smallest = new Vector3d(change).cross(u).length() <= 1.0E-9 * change.length() * u.length() + 1.0E-15;
            boolean push = new Vector3d(change).cross(pushed).length() <= 1.0E-9 * change.length() * pushed.length() + 1.0E-15;
            assertTrue(smallest || push, "it turned another way than the smallest change or a push: " + what);
            assertTrue(stop.weighed() ? push : smallest, "it says " + (stop.weighed() ? "weighed" : "the smallest change") + " but did the other: " + what);
            weighed += stop.weighed() ? 1 : 0;
            assertTrue(after.dot(u) >= -1.0E-9 * scale, "it bounced the turn back out: " + what);
            Matrix3d inertia = inverse == null ? new Matrix3d() : new Matrix3d(inverse).invert();
            double before = spin.dot(inertia.transform(spin, new Vector3d()));
            double now = after.dot(inertia.transform(after, new Vector3d()));
            assertTrue(now <= before * (1.0 + 1.0E-9) + 1.0E-12, "the turn gained energy, " + before + " to " + now + ": " + what);
        }
        assertTrue(weighed > TURN_STOPS / 100 && weighed < TURN_STOPS / 2, "the weighed change was taken " + weighed + " times of " + TURN_STOPS + ": one branch is never or always taken");
    }

    /** n1117a-sweep-branch: the review's deck is the weighed branch, and a ship that turns alike every way never is. */
    @Test
    void aTurnStopSaysWhetherItWasWeighedByTheInertia() {
        double mass = 41 * 9;
        Matrix3d inverse = new Matrix3d().scaling(12.0 / (mass * (1 + 81)), 12.0 / (mass * (41 * 41 + 81)), 12.0 / (mass * (41 * 41 + 1)));
        Vector3d spin = new Vector3d(2, 0, 0);
        Vector3d way = new Vector3d(0, -1, 0);
        Vector3d corner = new Vector3d(20.5, -0.5, 4.5);
        double closing = new Vector3d(spin).cross(corner).dot(way);
        assertTrue(ShipStops.turnStopBy(spin, corner, way, closing, inverse).weighed(), "the deck rolled onto a floor is not weighed");
        assertTrue(!ShipStops.turnStopBy(spin, corner, way, closing, null).weighed(), "a ship with no inertia was weighed by it");
        assertTrue(!ShipStops.turnStopBy(spin, corner, way, 0.0, inverse).weighed(), "a stop of nothing was weighed");
    }

    /** n1117a-sweep-turn-lines: a turn's energy is half its spin through the inertia, and nothing without one. */
    @Test
    void aTurnsEnergyIsHalfItsSpinThroughTheInertia() {
        Matrix3d inverse = new Matrix3d().scaling(0.5, 0.25, 0.125);
        // The inertia is 2, 4 and 8 about x, y and z: 0.5 * (2 * 9 + 4 * 4 + 8 * 1).
        assertEquals(21.0, ShipStops.turnEnergy(new Vector3d(3, 2, 1), inverse), 1.0E-9);
        assertEquals(0.0, ShipStops.turnEnergy(new Vector3d(), inverse), 0.0);
        assertTrue(Double.isNaN(ShipStops.turnEnergy(new Vector3d(3, 2, 1), null)), "an energy with no inertia");
        assertTrue(Double.isNaN(ShipStops.turnEnergy(new Vector3d(3, 2, 1), new Matrix3d().zero())), "an energy with an inertia that cannot be inverted");
    }

    /**
     * The review's case (2026-11-17): a 41 x 1 x 9 deck rolling about its long axis at 2 rad/s with a corner on a floor. Stopping that
     * corner's turn by the smallest change of spin, unweighed, put spin on the heavy axes: 1.8 times the energy, and the far corner then
     * drove into the floor at 17 b/s from a 9 b/s touch. Weighed by its inertia, it keeps half its energy and the far corner closes at about
     * the 9 b/s it closed at already.
     */
    @Test
    void aDeckRolledOntoAFloorRocksNoHarderThanItTouched() {
        double mass = 41 * 9;
        Matrix3d inverse = new Matrix3d().scaling(12.0 / (mass * (1 + 81)), 12.0 / (mass * (41 * 41 + 81)), 12.0 / (mass * (41 * 41 + 1)));
        Vector3d spin = new Vector3d(2, 0, 0);
        Vector3d way = new Vector3d(0, -1, 0);
        Vector3d corner = new Vector3d(20.5, -0.5, 4.5);
        Vector3d far = new Vector3d(-20.5, -0.5, 4.5);
        double closing = new Vector3d(spin).cross(corner).dot(way);
        assertTrue(closing > 8.9, "the corner does not close: " + closing);
        Vector3d after = new Vector3d(spin).add(ShipStops.turnStop(spin, corner, way, closing, inverse));
        Matrix3d inertia = new Matrix3d(inverse).invert();
        double before = spin.dot(inertia.transform(spin, new Vector3d()));
        double now = after.dot(inertia.transform(after, new Vector3d()));
        assertTrue(now < before, "the touch added turning energy: " + before + " to " + now);
        assertTrue(new Vector3d(after).cross(corner).dot(way) <= 1.0E-9, "the corner still closes");
        double farClosing = new Vector3d(after).cross(far).dot(way);
        // The far corner was closing as fast before (the deck rolls flat onto the floor); it is met in its turn, with less energy each time.
        assertTrue(farClosing < 1.1 * closing, "the far corner drives in at " + farClosing + ", harder than the touch's " + closing);
    }

    /** A positive-definite inverse inertia, about any axes, from a nearly round ship to a long thin one, light or heavy. */
    private static Matrix3d randomInverseInertia(Random random) {
        Matrix3d a = new Matrix3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian(), random.nextGaussian(), random.nextGaussian(),
                random.nextGaussian(), random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
        Matrix3d m = new Matrix3d(a).mul(new Matrix3d(a).transpose());
        m.add(new Matrix3d().scaling(0.01 + random.nextDouble()));
        return m.scale(Math.exp(random.nextGaussian() * 3.0));
    }

    private static Vector3d gaussian(Random random) {
        return new Vector3d(random.nextGaussian(), random.nextGaussian(), random.nextGaussian());
    }
}
