package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.body.BodyBoxes;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

class ShipSweepTest {
    private static final Vector3d STILL = new Vector3d();
    /** A one-block-thick deck five wide, its top at y 1. */
    private static final BodyBoxes.Box DECK = BodyBoxes.Box.of(new AABB(-2.5, 0, -2.5, 2.5, 1, 2.5));
    /** A one-block plate nine wide, its bottom at y 4. */
    private static final ShipSweep.Obstacle PLATE = new ShipSweep.Obstacle(BodyBoxes.Box.of(new AABB(-4.5, 4, -4.5, 4.5, 5, 4.5)), STILL);

    @Test
    void aThinDeckMeetsAThinPlateAThirdOfTheWayThroughAStep() {
        // Five blocks up in a step, as at 200 blocks a second and two steps a tick: it would pass straight through, and meets it 3 in.
        Optional<ShipSweep.Hit> hit = ShipSweep.firstHit(List.of(DECK), new Vector3d(0, 5, 0), List.of(PLATE));
        assertTrue(hit.isPresent());
        assertEquals(0.6, hit.get().time(), 1e-9);
    }

    @Test
    void nothingIsMetBesideThePathAlreadyInsideOrShortOfIt() {
        assertTrue(ShipSweep.firstHit(List.of(DECK), new Vector3d(5, 0, 0), List.of(PLATE)).isEmpty(), "beside the path");
        assertTrue(ShipSweep.firstHit(List.of(DECK), new Vector3d(0, 2.9, 0), List.of(PLATE)).isEmpty(), "short of it");
        BodyBoxes.Box inside = BodyBoxes.Box.of(new AABB(-2.5, 3.5, -2.5, 2.5, 4.5, 2.5));
        assertTrue(ShipSweep.firstHit(List.of(inside), new Vector3d(0, 5, 0), List.of(PLATE)).isEmpty(), "already inside: Sable's own contact has it");
    }

    @Test
    void aTurnedDeckMeetsItSooner() {
        // Tilted 30 degrees about x, its corners reach higher than its flat top.
        BodyBoxes.Box turned = new BodyBoxes.Box("", new Vector3d(0, 0.5, 0), new Vector3d(2.5, 0.5, 2.5), new Quaterniond().rotateX(Math.toRadians(30)));
        double reach = 2.5 * Math.sin(Math.toRadians(30)) + 0.5 * Math.cos(Math.toRadians(30));
        Optional<ShipSweep.Hit> hit = ShipSweep.firstHit(List.of(turned), new Vector3d(0, 5, 0), List.of(PLATE));
        assertTrue(hit.isPresent());
        assertEquals((4.0 - 0.5 - reach) / 5.0, hit.get().time(), 1e-9);
    }

    @Test
    void twoShipsHeadOnMeetSoonerAndTheFirstOfTwoIsTaken() {
        // The plate comes down five as the deck goes up five: they close ten in the step and meet 3 in.
        ShipSweep.Obstacle falling = new ShipSweep.Obstacle(PLATE.box(), new Vector3d(0, -5, 0));
        assertEquals(0.3, ShipSweep.firstHit(List.of(DECK), new Vector3d(0, 5, 0), List.of(falling)).get().time(), 1e-9);
        ShipSweep.Obstacle nearer = new ShipSweep.Obstacle(BodyBoxes.Box.of(new AABB(-4.5, 2, -4.5, 4.5, 3, 4.5)), STILL);
        ShipSweep.Hit hit = ShipSweep.firstHit(List.of(DECK), new Vector3d(0, 5, 0), List.of(PLATE, nearer)).get();
        assertEquals(1, hit.obstacle());
        assertEquals(0.2, hit.time(), 1e-9);
    }
}
