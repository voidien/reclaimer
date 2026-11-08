package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.space.GravityField;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.Direction;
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
}
