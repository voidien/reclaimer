package com.voidreclaimer.dust;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The dust bend near a black hole ({@link DustBend}): drawn in, never folded, smooth at the reach, and the field and marks agree. */
class DustBendTest {
    private static final Vec3 CENTRE = new Vec3(5000, 40, -3000);
    private static final double REACH = 480;
    private static final DustBend.Hole HOLE = new DustBend.Hole(CENTRE, REACH);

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
}
