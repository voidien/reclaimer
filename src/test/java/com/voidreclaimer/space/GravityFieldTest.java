package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class GravityFieldTest {
    private static final Vec3 CENTRE = new Vec3(0.5, 0.5, 0.5);
    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final double EPS = 1.0E-9;

    @Test
    void aPointFieldPullsTowardTheGenerator() {
        Vec3 pull = GravityField.pull(GravityMode.POINT, CENTRE, UP, 16, 1.0, new Vec3(10.5, 0.5, 0.5));
        assertEquals(-GravityField.NORMAL, pull.x, EPS, "from the east it pulls west: " + pull);
        assertEquals(0.0, pull.y, EPS);
        Vec3 above = GravityField.pull(GravityMode.POINT, CENTRE, UP, 16, 0.5, new Vec3(0.5, 8.5, 0.5));
        assertEquals(-GravityField.NORMAL * 0.5, above.y, EPS, "half strength from above pulls down at half: " + above);
    }

    @Test
    void nothingPullsOutsideTheSphere() {
        assertEquals(Vec3.ZERO, GravityField.pull(GravityMode.POINT, CENTRE, UP, 16, 1.0, new Vec3(17.0, 0.5, 0.5)));
        assertEquals(Vec3.ZERO, GravityField.pull(GravityMode.PLANE, CENTRE, UP, 16, 1.0, new Vec3(0.5, 17.0, 0.5)));
        assertEquals(Vec3.ZERO, GravityField.pull(GravityMode.POINT, CENTRE, UP, 16, 0.0, new Vec3(5.0, 0.5, 0.5)), "strength 0 pulls nothing");
    }

    @Test
    void aPointFieldIsStillAtItsMiddle() {
        assertEquals(Vec3.ZERO, GravityField.pull(GravityMode.POINT, CENTRE, UP, 16, 1.0, CENTRE.add(0.2, 0.1, 0)));
    }

    @Test
    void aPlaneFieldPullsOntoItsSurfaceOnItsOwnSide() {
        Vec3 onFloor = GravityField.pull(GravityMode.PLANE, CENTRE, UP, 16, 1.0, new Vec3(6.0, 0.9, -3.0));
        assertEquals(-GravityField.NORMAL, onFloor.y, EPS, "above the floor it pulls down: " + onFloor);
        assertEquals(0.0, onFloor.x, EPS, "and only down, wherever along the floor");
        Vec3 deckBelow = GravityField.pull(GravityMode.PLANE, CENTRE, UP, 16, 1.0, new Vec3(0.5, -2.0, 0.5));
        assertEquals(Vec3.ZERO, deckBelow, "the deck under the floor is behind the surface");
        Vec3 wall = new Vec3(1, 0, 0);
        Vec3 offWall = GravityField.pull(GravityMode.PLANE, CENTRE, wall, 16, 1.0, new Vec3(4.0, 3.0, 0.5));
        assertEquals(-GravityField.NORMAL, offWall.x, EPS, "fixed to a wall it pulls onto the wall: " + offWall);
    }

    @Test
    void anyPullPullsWhicheverWayItGoesAndNoneDoesNot() {
        for (Vec3 way : new Vec3[] {new Vec3(0, -1, 0), new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, -1)}) {
            assertTrue(GravityField.pulls(way.scale(GravityField.NORMAL * 0.1)), "a tenth of normal gravity toward " + way + " is a pull");
        }
        assertFalse(GravityField.pulls(Vec3.ZERO));
    }

    @Test
    void overlappingFieldsAddUpToNoMoreThanNormal() {
        Vec3 one = new Vec3(0, -GravityField.NORMAL, 0);
        assertEquals(GravityField.NORMAL, GravityField.add(one, one).length(), EPS);
        Vec3 opposite = GravityField.add(one, one.scale(-1));
        assertEquals(0.0, opposite.length(), EPS, "two fields facing each other cancel");
        Vec3 half = GravityField.add(Vec3.ZERO, one.scale(0.5));
        assertEquals(GravityField.NORMAL * 0.5, half.length(), EPS);
    }

    @Test
    void onlyANearlyDownwardPullLetsYouStand() {
        assertTrue(GravityField.upright(new Vec3(0, -0.08, 0), 30));
        Vec3 at29 = new Vec3(Math.sin(Math.toRadians(29)), -Math.cos(Math.toRadians(29)), 0).scale(0.08);
        Vec3 at31 = new Vec3(Math.sin(Math.toRadians(31)), -Math.cos(Math.toRadians(31)), 0).scale(0.08);
        assertTrue(GravityField.upright(at29, 30));
        assertFalse(GravityField.upright(at31, 30));
        assertFalse(GravityField.upright(new Vec3(0.08, 0, 0), 30), "sideways");
        assertFalse(GravityField.upright(new Vec3(0, 0.08, 0), 30), "up");
        assertFalse(GravityField.upright(Vec3.ZERO, 30), "no pull");
    }

    @Test
    void radiusAndStrengthStayInRange() {
        assertEquals(1, GravityField.radius(0, 64));
        assertEquals(64, GravityField.radius(500, 64));
        assertEquals(20, GravityField.radius(20, 64));
        assertEquals(-1.0, GravityField.strength(-2), "a field may push as hard as it pulls");
        assertEquals(-0.25, GravityField.strength(-0.25));
        assertEquals(0.0, GravityField.pullOnly(-0.5), "a rock's field never pushes");
        assertEquals(0.5, GravityField.pullOnly(0.5));
        assertEquals(1.0, GravityField.strength(3));
        assertEquals(0.0, GravityField.strength(Double.NaN));
    }

    @Test
    void aBiggerFieldCostsMore() {
        assertEquals(5 + 26, GravityField.fePerTick(16, 1.0, 5, 0.1));
        assertEquals(5 + 13, GravityField.fePerTick(16, 0.5, 5, 0.1), "half strength, half the field's share");
        assertEquals(5 + 410, GravityField.fePerTick(64, 1.0, 5, 0.1));
        assertEquals(5, GravityField.fePerTick(64, 0.0, 5, 0.1));
        assertEquals(5 + 13, GravityField.fePerTick(16, -0.5, 5, 0.1), "a push costs what a pull of its size does");
    }

    @Test
    void aNegativeFieldPushesWhereItWouldPull() {
        Vec3 above = new Vec3(0.5, 4.5, 0.5);
        Vec3 pull = GravityField.pull(GravityMode.PLANE, CENTRE, UP, 16, 0.5, above);
        Vec3 push = GravityField.pull(GravityMode.PLANE, CENTRE, UP, 16, -0.5, above);
        assertEquals(pull.scale(-1.0), push, "a plane field at -0.5 pushes off its face as hard as +0.5 pulls onto it");
        assertTrue(push.y > 0.0, "the push is out of the face: " + push);
        Vec3 behind = new Vec3(0.5, -3.5, 0.5);
        assertEquals(Vec3.ZERO, GravityField.pull(GravityMode.PLANE, CENTRE, UP, 16, -1.0, behind), "behind its surface a plane field does nothing either way");
        Vec3 east = new Vec3(5.5, 0.5, 0.5);
        Vec3 out = GravityField.pull(GravityMode.POINT, CENTRE, UP, 16, -1.0, east);
        assertEquals(GravityField.NORMAL, out.x, EPS, "a point field at -1 pushes straight out: " + out);
        assertEquals(Vec3.ZERO, GravityField.pull(GravityMode.POINT, CENTRE, UP, 16, -1.0, new Vec3(40.5, 0.5, 0.5)), "outside it nothing is pushed");
    }

    @Test
    void aBoxFieldPullsOnlyInsideItsBox() {
        GravityField.Box box = new GravityField.Box(new Vec3(1, 0, 0), new Vec3(0, 0, 1), 4, 6, 12);
        Vec3 down = UP.scale(-GravityField.NORMAL);
        assertEquals(down, GravityField.pullBox(CENTRE, UP, box, 1.0, new Vec3(2.0, 3.0, 0.5)), "inside its width");
        assertEquals(Vec3.ZERO, GravityField.pullBox(CENTRE, UP, box, 1.0, new Vec3(3.0, 3.0, 0.5)), "past its width, though inside its depth's reach");
        assertEquals(down, GravityField.pullBox(CENTRE, UP, box, 1.0, new Vec3(0.5, 3.0, 6.0)), "inside its depth");
        assertEquals(Vec3.ZERO, GravityField.pullBox(CENTRE, UP, box, 1.0, new Vec3(0.5, 3.0, 7.0)), "past its depth");
        assertEquals(down, GravityField.pullBox(CENTRE, UP, box, 1.0, new Vec3(0.5, 5.9, 0.5)), "under its height, measured from the surface");
        assertEquals(Vec3.ZERO, GravityField.pullBox(CENTRE, UP, box, 1.0, new Vec3(0.5, 6.1, 0.5)), "over its height");
        assertEquals(down, GravityField.pullBox(CENTRE, UP, box, 1.0, new Vec3(0.5, -0.2, 0.5)), "just behind its surface");
        assertEquals(Vec3.ZERO, GravityField.pullBox(CENTRE, UP, box, 1.0, new Vec3(0.5, -0.5, 0.5)), "well behind its surface");
        assertEquals(down.scale(-0.5), GravityField.pullBox(CENTRE, UP, box, -0.5, new Vec3(2.0, 3.0, 0.5)), "a negative box pushes");
        assertEquals(Vec3.ZERO, GravityField.pullBox(CENTRE, UP, box, 0.0, new Vec3(0.5, 3.0, 0.5)));
    }

    @Test
    void aBoxesReachHoldsItsCorners() {
        double reach = GravityField.boxReach(4, 6, 12);
        GravityField.Box box = new GravityField.Box(new Vec3(1, 0, 0), new Vec3(0, 0, 1), 4, 6, 12);
        for (Vec3 corner : java.util.List.of(new Vec3(2.5, 6.0, 6.5), new Vec3(-1.5, 6.0, -5.5), new Vec3(2.5, -0.25, 6.5), new Vec3(-1.5, -0.25, -5.5))) {
            assertTrue(GravityField.inBox(CENTRE, UP, box, corner), "a corner is in the box: " + corner);
            assertTrue(corner.distanceTo(CENTRE) <= reach + EPS, "a corner at " + corner + " is past the reach " + reach);
        }
        assertTrue(reach < 9.0, "the reach is no looser than it need be: " + reach);
    }

    @Test
    void aBoxCostsByItsVolume() {
        // Straight by volume (the owner's answer of 2026-11-10): the 4-wide cube costs what the sphere of its width does, and from there
        // a cube twice as wide costs eight times as much where the sphere costs four.
        assertEquals(GravityField.fePerTick(2, 1.0, 5, 10.0), GravityField.fePerTickBox(4, 4, 4, 1.0, 5, 10.0));
        assertEquals(5 + 8 * 40, GravityField.fePerTickBox(8, 8, 8, 1.0, 5, 10.0));
        assertEquals(5 + 4 * 40, GravityField.fePerTick(4, 1.0, 5, 10.0));
        // A room 4 high costs what its floor's area did; the deck of the owner's page, 16 x 4 x 16 at 0.1, costs 6.4 over the base.
        assertEquals(5 + 7, GravityField.fePerTickBox(16, 4, 16, 1.0, 5, 0.1));
        assertEquals(GravityField.fePerTickBox(8, 8, 8, 1.0, 5, 10.0), GravityField.fePerTickBox(4, 8, 16, 1.0, 5, 10.0), "the same volume, the same cost");
        assertEquals(5 + 52, GravityField.fePerTickBox(8, 8, 8, 1.0, 5, 1.6));
        assertEquals(5 + 103, GravityField.fePerTickBox(8, 16, 8, 1.0, 5, 1.6), "twice as tall costs twice as much");
        assertEquals(5 + 26, GravityField.fePerTickBox(8, 4, 8, 1.0, 5, 1.6), "and a room half as high half");
        assertEquals(5 + 26, GravityField.fePerTickBox(8, 8, 8, -0.5, 5, 1.6), "by the strength's size");
        assertEquals(5, GravityField.fePerTickBox(8, 8, 8, 0.0, 5, 1.6));
    }

    @Test
    void aBoxesSidesLieAcrossItsFace() {
        for (net.minecraft.core.Direction facing : net.minecraft.core.Direction.values()) {
            Vec3[] axes = GravityField.boxAxes(facing);
            Vec3 up = new Vec3(facing.getStepX(), facing.getStepY(), facing.getStepZ());
            assertEquals(0.0, axes[0].dot(up), EPS, facing + " across");
            assertEquals(0.0, axes[1].dot(up), EPS, facing + " along");
            assertEquals(0.0, axes[0].dot(axes[1]), EPS, facing + " sides at right angles");
        }
    }

    @Test
    void anUnknownModeReadsAsAPlane() {
        assertEquals(GravityMode.POINT, GravityMode.of("point"));
        assertEquals(GravityMode.PLANE, GravityMode.of("PLANE"));
        assertEquals(GravityMode.PLANE, GravityMode.of("sideways"));
    }

    @Test
    void aPullIsShownAsAShareOfNormalGravityAndNotAtAllWhenTooWeak() {
        assertEquals("0.2", GravityField.shown(new Vec3(0, -0.2 * GravityField.NORMAL, 0)));
        assertEquals("1", GravityField.shown(new Vec3(GravityField.NORMAL, 0, 0)));
        assertEquals("0.05", GravityField.shown(new Vec3(0, 0, 0.05 * GravityField.NORMAL)));
        assertEquals("0.25", GravityField.shown(new Vec3(0, 0.249 * GravityField.NORMAL, 0)));
        assertEquals("0.01", GravityField.shown(new Vec3(0, 0.006 * GravityField.NORMAL, 0)));
        assertEquals(null, GravityField.shown(new Vec3(0, 0.004 * GravityField.NORMAL, 0)));
        assertEquals(null, GravityField.shown(Vec3.ZERO));
    }
}
