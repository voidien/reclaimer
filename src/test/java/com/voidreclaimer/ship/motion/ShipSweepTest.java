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
    private static final ShipSweep.Obstacle PLATE = ShipSweep.Obstacle.of(BodyBoxes.Box.of(new AABB(-4.5, 4, -4.5, 4.5, 5, 4.5)), STILL);

    @Test
    void aThinDeckMeetsAThinPlateAThirdOfTheWayThroughAStep() {
        // Five blocks up in a step, as at 200 blocks a second and two steps a tick: it would pass straight through, and meets it 3 in.
        Optional<ShipSweep.Hit> hit = ShipSweep.firstHit(List.of(DECK), new Vector3d(0, 5, 0), List.of(PLATE));
        assertTrue(hit.isPresent());
        assertEquals(0.6, hit.get().time(), 1e-9);
        // It meets the plate's underside: the way in is straight up.
        assertEquals(1.0, hit.get().into().y(), 1e-9);
    }

    @Test
    void nothingIsMetBesideThePathAlreadyInsideOrShortOfIt() {
        assertTrue(ShipSweep.firstHit(List.of(DECK), new Vector3d(5, 0, 0), List.of(PLATE)).isEmpty(), "beside the path");
        assertTrue(ShipSweep.firstHit(List.of(DECK), new Vector3d(0, 2.9, 0), List.of(PLATE)).isEmpty(), "short of it");
    }

    @Test
    void aShipInAWallMeetsItAtOnceGoingDeeperAndNotSlidingAlong() {
        // 0.5 into the plate's underside: going on up meets it now; going along it, or back out, meets nothing.
        BodyBoxes.Box inside = BodyBoxes.Box.of(new AABB(-2.5, 3.5, -2.5, 2.5, 4.5, 2.5));
        Optional<ShipSweep.Hit> deeper = ShipSweep.firstHit(List.of(inside), new Vector3d(0, 5, 0), List.of(PLATE));
        assertTrue(deeper.isPresent());
        assertEquals(0.0, deeper.get().time(), 1e-9);
        assertEquals(1.0, deeper.get().into().y(), 1e-9);
        assertTrue(ShipSweep.firstHit(List.of(inside), new Vector3d(3, 0, 0), List.of(PLATE)).isEmpty(), "sliding along");
        assertTrue(ShipSweep.firstHit(List.of(inside), new Vector3d(0, -3, 0), List.of(PLATE)).isEmpty(), "backing out");
    }

    @Test
    void slidingAlongAWallOfSeparateBlocksCatchesOnNoSeamButMeetsAFinAhead() {
        // A deck 0.01 into a floor of single blocks, sliding along it five a step: the next block along is no meeting.
        java.util.List<ShipSweep.Obstacle> floor = new java.util.ArrayList<>();
        for (int x = -10; x < 10; x++) {
            floor.add(ShipSweep.Obstacle.of(BodyBoxes.Box.of(new AABB(x, -1, -3, x + 1, 0.01, 3)), STILL));
        }
        BodyBoxes.Box deck = BodyBoxes.Box.of(new AABB(-2.5, 0, -2.5, 2.5, 1, 2.5));
        assertTrue(ShipSweep.firstHit(List.of(deck), new Vector3d(5, 0, 0), floor).isEmpty(), "caught on a seam");
        // A one-block fin standing on the floor three blocks ahead is met.
        floor.add(ShipSweep.Obstacle.of(BodyBoxes.Box.of(new AABB(5.5, 0, -3, 6.5, 2, 3)), STILL));
        ShipSweep.Hit fin = ShipSweep.firstHit(List.of(deck), new Vector3d(5, 0, 0), floor).get();
        assertEquals(floor.size() - 1, fin.obstacle());
        // Three blocks ahead, less nothing: the 0.01 it may stay in the floor counts on every side, so it meets the fin 0.01 later.
        assertEquals((3.0 + 0.01) / 5.0, fin.time(), 1e-9);
        // And left out when skipped.
        assertTrue(ShipSweep.firstHit(List.of(deck), new Vector3d(5, 0, 0), floor, java.util.Set.of(floor.size() - 1)).isEmpty());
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
        ShipSweep.Obstacle falling = ShipSweep.Obstacle.of(PLATE.box(), new Vector3d(0, -5, 0));
        assertEquals(0.3, ShipSweep.firstHit(List.of(DECK), new Vector3d(0, 5, 0), List.of(falling)).get().time(), 1e-9);
        ShipSweep.Obstacle nearer = ShipSweep.Obstacle.of(BodyBoxes.Box.of(new AABB(-4.5, 2, -4.5, 4.5, 3, 4.5)), STILL);
        ShipSweep.Hit hit = ShipSweep.firstHit(List.of(DECK), new Vector3d(0, 5, 0), List.of(PLATE, nearer)).get();
        assertEquals(1, hit.obstacle());
        assertEquals(0.2, hit.time(), 1e-9);
    }

    @Test
    void aShipTouchesAWideWallUnderItselfNotAtTheWallsMiddle() {
        // A deck touching the underside of a plate 48 wide reaching off to one side: they meet over the deck, its x from -2.5 to 2.5,
        // and the plate's middle is 20 blocks away.
        BodyBoxes.Box deck = BodyBoxes.Box.of(new AABB(-2.5, 3, -2.5, 2.5, 4, 2.5));
        BodyBoxes.Box plate = BodyBoxes.Box.of(new AABB(-4, 4, -4, 44, 5, 4));
        org.joml.Vector3d at = ShipSweep.touching(deck, plate);
        assertEquals(0.0, at.x, 1e-9);
        assertEquals(4.0, at.y, 1e-9);
        assertEquals(0.0, at.z, 1e-9);
    }

    /** A deck held against a wall above it, along +y. */
    private static final Vector3d UP = new Vector3d(0, 1, 0);

    @Test
    void onlyAShipGoingTowardTheWallPressesAHeldOne() {
        assertTrue(ShipSweep.pressing(UP, UP, new Vector3d(0, 200, 0)), "a ram from below, going up, presses the held deck into its wall");
        assertTrue(!ShipSweep.pressing(UP, UP, new Vector3d(0, -50, 0)), "one going away from the wall, met from below, doesn't");
        assertTrue(!ShipSweep.pressing(new Vector3d(1, 0, 0), UP, new Vector3d(200, 5, 0)), "a ship side-on along the wall doesn't, though drifting toward it");
        assertTrue(ShipSweep.pressing(new Vector3d(1, 1, 0).normalize(), UP, new Vector3d(100, 100, 0)), "at 45 degrees it does");
        assertTrue(!ShipSweep.pressing(new Vector3d(3, 1, 0).normalize(), UP, new Vector3d(300, 100, 0)), "past 60 degrees from the wall's way it doesn't");
    }

    @Test
    void aHeldShipLeavesItsWallOnlyWhenGoingAwayFromIt() {
        assertEquals(200.0, ShipSweep.leaving(new Vector3d(30, -200, 0), UP), 1e-9, "what took it away from its wall: its bounce");
        assertEquals(0.0, ShipSweep.leaving(new Vector3d(30, 5, 0), UP), 1e-9, "going into its wall, or along it, it isn't leaving");
    }

    @Test
    void theClosingIsTheSlowerOfThePointAndTheMiddles() {
        assertEquals(20.0, ShipSweep.closing(new Vector3d(0, 100, 0), new Vector3d(0, 20, 0), UP), 1e-9, "a turn alone doesn't add to the closing");
        assertEquals(-5.0, ShipSweep.closing(new Vector3d(0, 100, 0), new Vector3d(0, -5, 0), UP), 1e-9, "middles parting: not closing");
    }
}
