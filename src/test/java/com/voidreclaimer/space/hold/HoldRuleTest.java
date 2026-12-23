package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.space.GravityField;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HoldRuleTest {
    private static final UUID SHIP = new UUID(1, 1);
    private static final UUID OTHER = new UUID(2, 2);
    private static final double EPS = 1.0E-9;

    @Test
    void noShipFieldHoldsNothing() {
        assertNull(HoldRule.frameFor(List.of(), null));
        assertNull(HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.0)), null));
    }

    @Test
    void theStrongestFieldHolds() {
        HoldRule.Frame frame = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.04), new HoldRule.Pull(SHIP, Direction.EAST, 0.06)), null);
        assertEquals(Direction.EAST, frame.up());
        assertEquals(0.06, frame.pull(), EPS);
    }

    @Test
    void fieldsPullingTheSameWayAddUpToNormalGravity() {
        HoldRule.Frame frame = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.05), new HoldRule.Pull(SHIP, Direction.UP, 0.05),
                new HoldRule.Pull(SHIP, Direction.EAST, 0.07)), null);
        assertEquals(Direction.UP, frame.up(), "two floors' fields together beat one wall's");
        assertEquals(GravityField.NORMAL, frame.pull(), EPS, "but no more than normal gravity");
    }

    @Test
    void aHeldBodyKeepsItsFrameUntilAnotherPullsClearlyHarder() {
        HoldRule.Frame floor = new HoldRule.Frame(SHIP, Direction.UP, 0.05);
        HoldRule.Frame kept = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.05), new HoldRule.Pull(SHIP, Direction.EAST, 0.054)), floor);
        assertEquals(Direction.UP, kept.up(), "a wall only a little stronger doesn't take it");
        HoldRule.Frame taken = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.05), new HoldRule.Pull(SHIP, Direction.EAST, 0.06)), floor);
        assertEquals(Direction.EAST, taken.up(), "a wall clearly stronger does");
        HoldRule.Frame gone = HoldRule.frameFor(List.of(new HoldRule.Pull(OTHER, Direction.DOWN, 0.01)), floor);
        assertEquals(OTHER, gone.ship(), "when its own field no longer reaches it, another ship's takes it");
    }

    @Test
    void aPointFieldStandsABodyOnTheNearestFace() {
        assertEquals(Direction.UP, HoldRule.nearestUp(0.1, 0.9, 0.2));
        assertEquals(Direction.WEST, HoldRule.nearestUp(-0.8, 0.3, 0.1));
    }

    @Test
    void aSpinTakesABodyOnlyWhereItPullsEnough() {
        assertEquals(false, HoldRule.spinHolds(0.0003, 0.008, false));
        assertEquals(true, HoldRule.spinHolds(0.008, 0.008, false));
        // Held already, it is kept a little under that, and no further.
        assertEquals(true, HoldRule.spinHolds(0.007, 0.008, true));
        assertEquals(false, HoldRule.spinHolds(0.007, 0.008, false));
        assertEquals(false, HoldRule.spinHolds(0.006, 0.008, true));
        assertEquals(false, HoldRule.spinHolds(0.0, 0.0, true));
    }

    @Test
    void aBodyInACornerOfTheRimKeepsItsFace() {
        // Toward the axis is 50 degrees off west, nearer north: a body on the west face keeps it, a new one takes north.
        double x = -Math.cos(Math.toRadians(50)), z = -Math.sin(Math.toRadians(50));
        assertEquals(Direction.NORTH, HoldRule.spinUp(x, 0.0, z, null));
        assertEquals(Direction.WEST, HoldRule.spinUp(x, 0.0, z, Direction.WEST));
        assertEquals(Direction.NORTH, HoldRule.spinUp(x, 0.0, z, Direction.NORTH));
        // Past 55 degrees it goes over, and a face that points away is never kept.
        double far = Math.toRadians(60);
        assertEquals(Direction.NORTH, HoldRule.spinUp(-Math.cos(far), 0.0, -Math.sin(far), Direction.WEST));
        assertEquals(Direction.NORTH, HoldRule.spinUp(x, 0.0, z, Direction.EAST));
    }

    @Test
    void aPointFieldsFrameCarriesItsWayExactly() {
        net.minecraft.world.phys.Vec3 away = new net.minecraft.world.phys.Vec3(0.3, 2.0, -0.4);
        HoldRule.Frame frame = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.05, away)), null);
        assertEquals(Direction.UP, frame.up());
        assertEquals(0.0, frame.exact().subtract(away.normalize()).length(), EPS, "the way, unit long: " + frame.exact());
        // Two point fields on one face: their ways add, each by how hard it pulls.
        HoldRule.Frame two = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.03, new net.minecraft.world.phys.Vec3(1, 1, 0)),
                new HoldRule.Pull(SHIP, Direction.UP, 0.01, new net.minecraft.world.phys.Vec3(-1, 1, 0))), null);
        net.minecraft.world.phys.Vec3 expected = new net.minecraft.world.phys.Vec3(1, 1, 0).normalize().scale(0.03)
                .add(new net.minecraft.world.phys.Vec3(-1, 1, 0).normalize().scale(0.01)).normalize();
        assertEquals(0.0, two.exact().subtract(expected).length(), EPS, "the ways by strength: " + two.exact());
        // A plane field's way is its face.
        assertEquals(new net.minecraft.world.phys.Vec3(-1, 0, 0), HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.WEST, 0.05)), null).exact());
    }

    @Test
    void aKeptFrameTakesItsFieldsWayNow() {
        HoldRule.Frame held = new HoldRule.Frame(SHIP, Direction.UP, 0.05, new net.minecraft.world.phys.Vec3(0, 1, 0));
        net.minecraft.world.phys.Vec3 now = new net.minecraft.world.phys.Vec3(0.5, 1, 0);
        HoldRule.Frame frame = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.05, now),
                new HoldRule.Pull(SHIP, Direction.EAST, 0.052, new net.minecraft.world.phys.Vec3(1, 0.9, 0))), held);
        assertEquals(Direction.UP, frame.up(), "kept: the other face is not clearly harder");
        assertEquals(0.0, frame.exact().subtract(now.normalize()).length(), EPS, "the kept frame's way is its field's now: " + frame.exact());
    }

    @Test
    void aWayWithNoLengthIsTheFace() {
        assertEquals(new net.minecraft.world.phys.Vec3(0, 0, 1), HoldRule.unitOr(net.minecraft.world.phys.Vec3.ZERO, Direction.SOUTH));
        assertEquals(new net.minecraft.world.phys.Vec3(0, -1, 0), HoldRule.unitOr(new net.minecraft.world.phys.Vec3(Double.NaN, 1, 0), Direction.DOWN));
        assertEquals(new net.minecraft.world.phys.Vec3(1, 0, 0), HoldRule.unitOr(new net.minecraft.world.phys.Vec3(Double.POSITIVE_INFINITY, 0, 0), Direction.EAST));
        assertEquals(new net.minecraft.world.phys.Vec3(0, 1, 0),
                HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.UP, 0.05, net.minecraft.world.phys.Vec3.ZERO)), null).exact(),
                "a body at a point field's very centre stands along the face");
    }

    @Test
    void equalPullsGoTheSameWayInAnyOrder() {
        HoldRule.Frame one = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.WEST, 0.08), new HoldRule.Pull(SHIP, Direction.DOWN, 0.08)), null);
        HoldRule.Frame two = HoldRule.frameFor(List.of(new HoldRule.Pull(SHIP, Direction.DOWN, 0.08), new HoldRule.Pull(SHIP, Direction.WEST, 0.08)), null);
        assertEquals(one.up(), two.up());
        assertEquals(Direction.DOWN, one.up(), "by direction order: a ceiling's field before a wall's");
    }
    @Test
    void aShipsYawDoesNotTurnABodyItHolds() {
        // The renderer turns the body to the player's own yaw, which is the world's: the ship's yaw on top turned it twice.
        org.joml.Quaterniond yawed = new org.joml.Quaterniond().rotateY(Math.toRadians(51));
        org.joml.Vector3d forward = HoldRule.drawnTilt(yawed, Direction.UP).transform(new org.joml.Vector3d(0, 0, 1));
        assertEquals(0.0, forward.x, EPS);
        assertEquals(1.0, forward.z, EPS);
    }

    @Test
    void aTiltedDeckTiltsABodyToItsUp() {
        org.joml.Quaterniond tilted = new org.joml.Quaterniond().rotateX(Math.toRadians(45)).rotateY(Math.toRadians(30));
        org.joml.Vector3d up = HoldRule.drawnTilt(tilted, Direction.UP).transform(new org.joml.Vector3d(0, 1, 0));
        org.joml.Vector3d deckUp = tilted.transform(new org.joml.Vector3d(0, 1, 0));
        assertEquals(deckUp.x, up.x, EPS);
        assertEquals(deckUp.y, up.y, EPS);
        assertEquals(deckUp.z, up.z, EPS);
    }

    @Test
    void aWallFieldTiltsABodyToTheWall() {
        org.joml.Vector3d up = HoldRule.drawnTilt(new org.joml.Quaterniond(), Direction.EAST).transform(new org.joml.Vector3d(0, 1, 0));
        assertEquals(1.0, up.x, EPS);
        assertEquals(0.0, up.y, EPS);
    }

    /** A walking body leaning off its face's axis is drawn by its leaning basis: vanilla's up and forward go to the basis' own, on the ship. */
    @Test
    void aLeaningWalkerIsDrawnByItsLeaningBasis() {
        org.joml.Quaterniond ship = new org.joml.Quaterniond().rotateX(Math.toRadians(25)).rotateY(Math.toRadians(-40));
        FrameLook.Basis basis = FrameLook.basis(Direction.EAST, new net.minecraft.world.phys.Vec3(0.9, 0.3, -0.2).normalize());
        org.joml.Quaterniond turn = HoldRule.frameTurn(ship, basis);
        org.joml.Vector3d up = turn.transform(new org.joml.Vector3d(0, 1, 0));
        org.joml.Vector3d forward = turn.transform(new org.joml.Vector3d(0, 0, 1));
        org.joml.Vector3d wantUp = ship.transform(new org.joml.Vector3d(basis.up().x, basis.up().y, basis.up().z));
        org.joml.Vector3d wantForward = ship.transform(new org.joml.Vector3d(basis.forward().x, basis.forward().y, basis.forward().z));
        assertEquals(0.0, up.distance(wantUp), 1.0e-6);
        assertEquals(0.0, forward.distance(wantForward), 1.0e-6);
    }

    /** A body leaning off its face's axis (a point field, plan step 3.2d) is drawn along its own up, turned with the ship. */
    @Test
    void aLeaningBodyIsDrawnAlongItsOwnUp() {
        org.joml.Quaterniond tilted = new org.joml.Quaterniond().rotateZ(Math.toRadians(20)).rotateY(Math.toRadians(70));
        net.minecraft.world.phys.Vec3 leaning = new net.minecraft.world.phys.Vec3(0.9, 0.3, -0.2).normalize();
        org.joml.Vector3d up = HoldRule.drawnTilt(tilted, leaning).transform(new org.joml.Vector3d(0, 1, 0));
        org.joml.Vector3d want = tilted.transform(new org.joml.Vector3d(leaning.x, leaning.y, leaning.z));
        assertEquals(want.x, up.x, EPS);
        assertEquals(want.y, up.y, EPS);
        assertEquals(want.z, up.z, EPS);
        // On the axis it is the face's own turn, as before.
        org.joml.Quaterniond byFace = HoldRule.drawnTilt(tilted, Direction.EAST);
        org.joml.Quaterniond byVector = HoldRule.drawnTilt(tilted, HoldRule.axis(Direction.EAST));
        assertEquals(byFace, byVector);
    }

    /** A body walking in its frame is drawn by the frame's whole turn and its local look: that turn of vanilla's look is the frame's look. */
    @Test
    void theFrameTurnOfVanillasLookIsTheFramesLook() {
        org.joml.Quaterniond ship = new org.joml.Quaterniond().rotateXYZ(0.4, -1.1, 0.7);
        for (Direction up : Direction.values()) {
            for (float yaw : new float[] {0f, 37f, 90f, -135f, 200f}) {
                for (float pitch : new float[] {0f, 30f, -60f, 89f}) {
                    net.minecraft.world.phys.Vec3 vanilla = FrameLook.look(Direction.UP, yaw, pitch);
                    org.joml.Vector3d turned = HoldRule.frameTurn(new org.joml.Quaterniond(), up).transform(new org.joml.Vector3d(vanilla.x, vanilla.y, vanilla.z));
                    net.minecraft.world.phys.Vec3 want = FrameLook.look(up, yaw, pitch);
                    String where = up + " yaw " + yaw + " pitch " + pitch;
                    assertEquals(want.x, turned.x, 1.0E-9, where);
                    assertEquals(want.y, turned.y, 1.0E-9, where);
                    assertEquals(want.z, turned.z, 1.0E-9, where);
                    org.joml.Vector3d onShip = HoldRule.frameTurn(ship, up).transform(new org.joml.Vector3d(vanilla.x, vanilla.y, vanilla.z));
                    org.joml.Vector3d wantOnShip = ship.transform(new org.joml.Vector3d(want.x, want.y, want.z));
                    assertEquals(0.0, onShip.distance(wantOnShip), 1.0E-9, "on a turned ship, " + where);
                }
            }
            org.joml.Vector3d bodyUp = HoldRule.frameTurn(new org.joml.Quaterniond(), up).transform(new org.joml.Vector3d(0, 1, 0));
            assertEquals(0.0, bodyUp.distance(up.getStepX(), up.getStepY(), up.getStepZ()), 1.0E-9, "the body's up is the frame's, " + up);
        }
    }

    @Test
    void theClientsSweptUpIsTakenOnlyNearTheServersOwn() {
        Vec3 exact = new Vec3(0, 1, 0);
        Vec3 near = new Vec3(0, Math.cos(0.3), Math.sin(0.3));
        assertEquals(near, HoldRule.claimedUp(near, exact), "an up 17 degrees off is the client's turn of a bunched move");
        Vec3 far = new Vec3(0, Math.cos(0.4), Math.sin(0.4));
        assertEquals(exact, HoldRule.claimedUp(far, exact), "an up 23 degrees off is not taken");
        assertEquals(exact, HoldRule.claimedUp(null, exact), "a move with no swept up");
        org.junit.jupiter.api.Assertions.assertTrue(HoldRule.takesUp(near, exact), "taken: 17 degrees off");
        org.junit.jupiter.api.Assertions.assertFalse(HoldRule.takesUp(far, exact), "refused: 23 degrees off");
        org.junit.jupiter.api.Assertions.assertFalse(HoldRule.takesUp(null, exact), "no claim is none taken");
        org.junit.jupiter.api.Assertions.assertFalse(HoldRule.takesUp(new Vec3(Double.NaN, 1, 0), exact), "NaN is never taken");
        assertEquals(exact, HoldRule.claimedUp(near.scale(1.01), exact), "an up that is not a unit vector");
        assertEquals(exact, HoldRule.claimedUp(new Vec3(Double.NaN, 1, 0), exact), "NaN");
        assertEquals(exact, HoldRule.claimedUp(new Vec3(0, Double.POSITIVE_INFINITY, 0), exact), "infinity");
    }

    @Test
    void bootsReachFurtherForABiggerBody() {
        assertEquals(1.25, HoldRule.bootsDraw(1.25, 1.0, 0.35, 16.0), 1e-12, "a Drone");
        assertEquals(3.75, HoldRule.bootsDraw(1.25, 3.0, 0.35, 16.0), 1e-12, "a Mech, three times a Drone");
        assertEquals(1.25, HoldRule.bootsDraw(1.25, 0.5, 0.35, 16.0), 1e-12, "a body smaller than a Drone reaches as one");
        assertEquals(0.35, HoldRule.bootsDraw(0.0, 3.0, 0.35, 16.0), 1e-12, "with no pull-in the old reach stays");
        assertEquals(16.0, HoldRule.bootsDraw(1.25, 40.0, 0.35, 16.0), 1e-12, "a leviathan's is capped");
    }

    @Test
    void theWayDownIsLookedAtEveryBlock() {
        org.junit.jupiter.api.Assertions.assertArrayEquals(new double[] {0.01, 0.35}, HoldRule.depths(0.01, 0.35), 1e-12);
        org.junit.jupiter.api.Assertions.assertArrayEquals(new double[] {0.01, 1.01, 2.01, 3.01, 3.75}, HoldRule.depths(0.01, 3.75), 1e-12);
        double[] far = HoldRule.depths(0.01, 16.0);
        for (int i = 1; i < far.length; i++) {
            org.junit.jupiter.api.Assertions.assertTrue(far[i] - far[i - 1] <= 1.0 + 1e-12, "a gap a block could hide in");
        }
        assertEquals(16.0, far[far.length - 1], 1e-12);
    }
}
