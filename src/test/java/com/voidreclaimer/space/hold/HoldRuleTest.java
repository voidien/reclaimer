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
}
