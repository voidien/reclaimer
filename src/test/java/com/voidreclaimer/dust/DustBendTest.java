package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The dust bend near a black hole ({@link DustBend}): drawn in, never folded, smooth at the reach, and the field and marks agree. */
class DustBendTest {
    private static final Vec3 CENTRE = new Vec3(5000, 40, -3000);
    private static final double REACH = 480;
    private static final DustBend.Hole HOLE = new DustBend.Hole(CENTRE, REACH);

    @Test
    void aSourcesStateIsKeptOnlyWhereItSaysSo() {
        DustBend.Source source = at -> at.distanceTo(CENTRE) < REACH ? HOLE : null;
        assertNotEquals(source.state(), source.state(), "by default each call's state is its own, so nothing is kept");
        assertEquals(DustBend.Source.NONE, DustBend.Source.NONE.state(), "no black holes answer alike always");
    }

    @Test
    void beyondTheReachNothingBends() {
        for (double r : new double[] {REACH, REACH + 0.01, REACH * 2, 50_000}) {
            Vec3 at = CENTRE.add(r, 0, 0);
            assertEquals(at, DustBend.read(HOLE, at));
            assertEquals(at, DustBend.shown(HOLE, at));
            assertEquals(1.0, DustBend.thicken(HOLE, at));
        }
        Vec3 near = CENTRE.add(10, 0, 0);
        assertEquals(near, DustBend.read(null, near));
        assertEquals(near, DustBend.shown(null, near));
        assertEquals(1.0, DustBend.thicken(null, near));
    }

    @Test
    void theBendIsSmoothAtTheReach() {
        Vec3 way = new Vec3(0.3, -0.5, 0.8).normalize();
        Vec3 inside = CENTRE.add(way.scale(REACH - 0.001));
        assertEquals(0.0, DustBend.read(HOLE, inside).distanceTo(inside), 1.0E-3);
        assertEquals(1.0, DustBend.thicken(HOLE, inside), 1.0E-6);
    }

    @Test
    void aPointReadsTheFieldFartherOutAlongItsOwnRay() {
        RandomSource random = RandomSource.create(7);
        for (int i = 0; i < 500; i++) {
            Vec3 at = CENTRE.add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize()
                    .scale(1 + random.nextDouble() * (REACH - 2)));
            Vec3 read = DustBend.read(HOLE, at);
            double r = at.distanceTo(CENTRE), rf = read.distanceTo(CENTRE);
            assertTrue(rf > r, "read " + rf + " not past " + r);
            assertTrue(rf - r <= DustBend.DRAW * REACH + 1.0E-9, "drawn too far: " + (rf - r));
            Vec3 a = at.subtract(CENTRE).normalize(), b = read.subtract(CENTRE).normalize();
            assertEquals(1.0, a.dot(b), 1.0E-9, "left its ray");
        }
    }

    @Test
    void theMiddleReadsTheShellTheDrawGives() {
        assertEquals(DustBend.DRAW * REACH, DustBend.read(HOLE, CENTRE).distanceTo(CENTRE), 1.0E-9);
        assertEquals(1.0 + DustBend.THICKEN, DustBend.thicken(HOLE, CENTRE), 1.0E-9);
    }

    @Test
    void theBendNeverFolds() {
        double last = DustBend.outward(0, REACH);
        for (double r = 0.5; r <= REACH; r += 0.5) {
            double now = DustBend.outward(r, REACH);
            assertTrue(now - last >= (1.0 - 2.0 * DustBend.DRAW) * 0.5 - 1.0E-9, "folds at " + r);
            last = now;
        }
        assertEquals(REACH, last, 1.0E-9);
    }

    @Test
    void whereAPointIsShownReadsBackToIt() {
        RandomSource random = RandomSource.create(11);
        for (int i = 0; i < 500; i++) {
            Vec3 at = CENTRE.add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize()
                    .scale(1 + random.nextDouble() * (REACH * 1.2)));
            Vec3 round = DustBend.shown(HOLE, DustBend.read(HOLE, at));
            assertEquals(0.0, round.distanceTo(at), 1.0E-6, "at " + at.distanceTo(CENTRE));
        }
    }

    @Test
    void whatTheHoleDrewInIsShownAtItsMiddle() {
        assertEquals(CENTRE, DustBend.shown(HOLE, CENTRE.add(0, DustBend.DRAW * REACH * 0.5, 0)));
        assertEquals(CENTRE, DustBend.shown(HOLE, CENTRE));
        // Just past the drawn-in shell shows just off the middle.
        Vec3 shown = DustBend.shown(HOLE, CENTRE.add(0, DustBend.DRAW * REACH + 0.01, 0));
        assertTrue(shown.distanceTo(CENTRE) < 0.1, "shown " + shown.distanceTo(CENTRE) + " out");
    }

    @Test
    void aCloudNearTheHoleIsDrawnInStretchedAlongAndNarrowedAcross() {
        // A stretch of the field from 200 to 260 blocks out, and one 60 blocks across at 230.
        Vec3 way = new Vec3(1, 0, 0);
        Vec3 across = new Vec3(0, 0, 1);
        Vec3 near = DustBend.shown(HOLE, CENTRE.add(way.scale(200))), far = DustBend.shown(HOLE, CENTRE.add(way.scale(260)));
        assertTrue(near.distanceTo(CENTRE) < 200 && far.distanceTo(CENTRE) < 260, "not drawn in");
        assertTrue(near.distanceTo(far) > 60, "not stretched along: " + near.distanceTo(far));
        Vec3 left = DustBend.shown(HOLE, CENTRE.add(way.scale(230)).add(across.scale(-30)));
        Vec3 right = DustBend.shown(HOLE, CENTRE.add(way.scale(230)).add(across.scale(30)));
        assertTrue(left.distanceTo(right) < 60, "not narrowed across: " + left.distanceTo(right));
    }

    @Test
    void aBentFieldReadsItsCloudsThroughTheBendAndThicker() {
        DustField plain = new DustField(1234L);
        // A hole at the middle of a cloud's reach, so its points near the middle read the cloud.
        Optional<DustCloud> found = Optional.empty();
        for (int x = 0; x < 20 && found.isEmpty(); x++) {
            found = plain.cloudInCell(x, 0, 0);
        }
        DustCloud cloud = found.orElseThrow();
        Vec3 centre = cloud.center().add(-REACH * 0.5, 0, 0);
        DustBend.Hole hole = new DustBend.Hole(centre, REACH);
        DustField bent = plain.withBend(at -> at.distanceTo(centre) < REACH ? hole : null);
        int differ = 0;
        for (double r = 0; r < REACH * 1.5; r += 7) {
            Vec3 at = centre.add(r, 3, -2);
            Vec3 read = DustBend.read(hole, at);
            assertEquals(read, bent.read(at));
            double expected = Math.min(1.0, plain.sample(read).density() * DustBend.thicken(hole, at));
            assertEquals(expected, bent.sample(at).density(), 1.0E-12, "at " + r);
            if (r >= REACH) {
                assertEquals(plain.sample(at), bent.sample(at), "bent beyond the reach at " + r);
            } else if (Math.abs(bent.sample(at).density() - plain.sample(at).density()) > 1.0E-6) {
                differ++;
            }
        }
        assertTrue(differ > 5, "the bend changed almost nothing: " + differ);
        // A field made directly bends by nothing.
        assertEquals(cloud.center(), plain.read(cloud.center()));
        assertEquals(cloud.center(), plain.shown(cloud.center()));
    }

    @Test
    void theEdgeIsMeasuredTheWayOutAsTheDustIsSeen() {
        DustCloud cloud = new DustCloud(CENTRE.add(300, 0, 0), 80, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic"), 1.0, Vec3.ZERO);
        // Away from black holes: the field's own distance, exactly.
        DustField plain = new DustField(1234L);
        Vec3 east = new Vec3(1, 0, 0);
        assertEquals(70.0, plain.edgeAhead(cloud, cloud.center().add(10, 0, 0), east), 1.0E-12);
        assertEquals(0.0, plain.edgeAhead(cloud, cloud.center().add(81, 0, 0), east));

        DustField bent = plain.withBend(at -> at.distanceTo(CENTRE) < REACH ? HOLE : null);
        Vec3 core = bent.shown(cloud.center());
        // Straight out from the hole and straight in, the edge is where the field's radii 380 and 220 are shown.
        assertEquals(DustBend.inward(380, REACH) - DustBend.inward(300, REACH), bent.edgeAhead(cloud, core, east), 0.02);
        assertEquals(DustBend.inward(300, REACH) - DustBend.inward(220, REACH), bent.edgeAhead(cloud, core, east.scale(-1)), 0.02);
        assertTrue(Math.abs(bent.edgeAhead(cloud, core, east) - 80) > 5, "measured in the field's own space");
        // Any way out: just short of the distance is in the cloud, just past it is out.
        RandomSource random = RandomSource.create(11);
        for (int i = 0; i < 200; i++) {
            Vec3 way = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            Vec3 from = core.add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).scale(8));
            double edge = bent.edgeAhead(cloud, from, way);
            assertTrue(edge > 0, "inside, so an edge ahead");
            assertTrue(bent.read(from.add(way.scale(edge - 0.02))).distanceTo(cloud.center()) <= cloud.radius(), "short of it is in");
            assertTrue(bent.read(from.add(way.scale(edge + 0.02))).distanceTo(cloud.center()) > cloud.radius(), "past it is out");
        }
        assertEquals(0.0, bent.edgeAhead(cloud, bent.shown(cloud.center().add(90, 0, 0)), east));
    }

    @Test
    void theWayToACloudIsMeasuredAsTheDustIsSeen() {
        DustCloud cloud = new DustCloud(CENTRE.add(300, 0, 0), 80, ResourceLocation.fromNamespaceAndPath("void_reclaimer", "metallic"), 1.0, Vec3.ZERO);
        // Away from black holes: the field's own distance, exactly; 0 inside.
        DustField plain = new DustField(1234L);
        assertEquals(20.0, plain.surfaceAhead(cloud, cloud.center().add(100, 0, 0)), 1.0E-12);
        assertEquals(0.0, plain.surfaceAhead(cloud, cloud.center().add(10, 0, 0)));

        DustField bent = plain.withBend(at -> at.distanceTo(CENTRE) < REACH ? HOLE : null);
        // Straight out from the hole: the near side is where the field's radius 380 is shown.
        Vec3 out = CENTRE.add(DustBend.inward(400, REACH), 0, 0);
        assertEquals(DustBend.inward(400, REACH) - DustBend.inward(380, REACH), bent.surfaceAhead(cloud, out), 0.02);
        assertTrue(Math.abs(bent.surfaceAhead(cloud, out) - Math.max(0.0, cloud.surfaceDistance(bent.read(out)))) > 1, "measured as seen");
        // From anywhere outside: just short of the distance is out of the cloud, just past it is in.
        Vec3 core = bent.shown(cloud.center());
        RandomSource random = RandomSource.create(12);
        int tried = 0;
        for (int i = 0; i < 400 && tried < 200; i++) {
            Vec3 from = core.add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(60 + random.nextDouble() * 140));
            if (bent.read(from).distanceTo(cloud.center()) <= cloud.radius()) {
                continue;
            }
            tried++;
            Vec3 way = core.subtract(from).normalize();
            double surface = bent.surfaceAhead(cloud, from);
            assertTrue(surface > 0, "outside, so a way to go");
            assertTrue(bent.read(from.add(way.scale(surface - 0.02))).distanceTo(cloud.center()) > cloud.radius(), "short of it is out");
            assertTrue(bent.read(from.add(way.scale(surface + 0.02))).distanceTo(cloud.center()) <= cloud.radius(), "past it is in");
        }
        assertTrue(tried > 100, "too few points outside: " + tried);
        assertEquals(0.0, bent.surfaceAhead(cloud, core));
    }

    @Test
    void aSightingFindsTheCloudAndTellsItAsTheDustIsSeen() {
        DustField plain = new DustField(1234L);
        DustCloud real = plain.nearest(Vec3.ZERO, 5000, false).orElseThrow();
        // Away from black holes: the field's own cloud, centre and distance.
        Vec3 from = real.center().add(real.radius() + 40, 0, 0);
        DustField.Sighting flat = plain.sight(from, 5000, false).orElseThrow();
        assertEquals(plain.nearest(from, 5000, false).orElseThrow(), flat.cloud());
        assertEquals(flat.cloud().center(), flat.centre());
        assertEquals(Math.max(0.0, flat.cloud().surfaceDistance(from)), flat.distance(), 1.0E-9);

        // Near one: found where the dust is read, its centre where it is seen, the way to it as seen.
        Vec3 middle = real.center().add(real.radius() + 300, 0, 0);
        DustBend.Hole hole = new DustBend.Hole(middle, 1300);
        DustField bent = plain.withBend(at -> at.distanceTo(middle) < 1300 ? hole : null);
        // On the cloud's far side from the hole (between the two, the cloud as seen reaches the hole, so it is all inside).
        Vec3 near = real.center().add(-(real.radius() + 40), 0, 0);
        DustField.Sighting seen = bent.sight(near, 5000, false).orElseThrow();
        assertEquals(real, seen.cloud(), "just past the cloud, it is the nearest");
        assertTrue(seen.distance() > 0, "outside, so a way to go");
        assertTrue(Math.abs(seen.distance() - 40) > 0.5, "the way is told as seen, not the field's own 40: " + seen.distance());
        assertEquals(bent.nearest(bent.read(near), 5000, false).orElseThrow(), seen.cloud());
        assertEquals(bent.shown(seen.cloud().center()), seen.centre());
        assertEquals(bent.surfaceAhead(seen.cloud(), near), seen.distance(), 1.0E-9);
        assertTrue(seen.centre().distanceTo(seen.cloud().center()) > 1, "the centre is told where it is seen: " + seen.centre());
        // Right by the hole the cloud as seen reaches it, though the field's own cloud is 300 blocks off: "the next cloud" skips it.
        Vec3 byTheHole = middle.add(-1, 0, 0);
        assertTrue(bent.read(byTheHole).distanceTo(real.center()) <= real.radius(), "the cloud as seen reaches the hole");
        assertTrue(bent.sight(byTheHole, 5000, true).map(DustField.Sighting::cloud).filter(real::equals).isEmpty(), "the next cloud skips the one it is in");
        assertEquals(0.0, bent.sight(byTheHole, 5000, false).orElseThrow().distance(), "inside as seen");
    }

    @Test
    void thePulsesEchoIsTimedByTheWayAsTheDustIsSeen() {
        DustField plain = new DustField(1234L);
        DustCloud real = plain.nearest(Vec3.ZERO, 5000, false).orElseThrow();
        // A large black hole just past a real cloud of the field, so the cloud and the space round it are bent.
        Vec3 middle = real.center().add(real.radius() + 300, 0, 0);
        DustBend.Hole hole = new DustBend.Hole(middle, 1300);
        DustField bent = plain.withBend(at -> at.distanceTo(middle) < 1300 ? hole : null);
        RandomSource random = RandomSource.create(13);
        int differ = 0;
        for (int i = 0; i < 100; i++) {
            Vec3 origin = middle.add(new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(500 + random.nextDouble() * 700));
            Vec3 read = bent.read(origin);
            DustCloud target = bent.nearest(read, 2048, true).orElse(null);
            if (target == null) {
                continue;
            }
            int expected = SensorPulse.delayFor(bent.surfaceAhead(target, origin));
            assertEquals(expected, SensorPulse.computeEcho(bent, origin, 2048, random).delayTicks(), "from " + origin);
            if (expected != SensorPulse.delayFor(Math.max(0.0, target.surfaceDistance(read)))) {
                differ++;
            }
        }
        assertTrue(differ > 5, "the bend changed almost no echo: " + differ);
    }
}
