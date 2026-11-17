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
    void theClosingIsTheSlowerOfThePointAndTheMiddles() {
        assertEquals(20.0, ShipSweep.closing(new Vector3d(0, 100, 0), new Vector3d(0, 20, 0), UP), 1e-9, "a turn alone doesn't add to the closing");
        assertEquals(-5.0, ShipSweep.closing(new Vector3d(0, 100, 0), new Vector3d(0, -5, 0), UP), 1e-9, "middles parting: not closing");
    }

    /** A beam 41 long along x, one block thick, its middle at the origin. */
    private static final BodyBoxes.Box BEAM = BodyBoxes.Box.of(new AABB(-20.5, -0.5, -0.5, 20.5, 0.5, 0.5));

    @Test
    void aLongBeamSpinningInPlaceIsSweptPieceByPieceAndItsTipMeetsAWallBesideIt() {
        // Four radians a second about y, a fortieth of a second a step: its +x tip goes 2.05 toward -z, through a wall half a block off.
        double spin = 4.0;
        double seconds = 1.0 / 40.0;
        ShipSweep.Obstacle wall = ShipSweep.Obstacle.of(BodyBoxes.Box.of(new AABB(15, -2, -2, 25, 2, -1)), STILL);
        assertTrue(ShipSweep.firstHit(List.of(BEAM), new Vector3d(), List.of(wall)).isEmpty(), "swept as one box its middle's step is nothing");
        List<BodyBoxes.Box> pieces = ShipSweep.pieces(List.of(BEAM), spin, seconds, 0.25);
        // At most 0.25 / 0.1 / sqrt 3 = 1.44 each way: 15 pieces along its length, none across.
        assertEquals(15, pieces.size());
        List<Vector3d> steps = new java.util.ArrayList<>();
        for (BodyBoxes.Box piece : pieces) {
            steps.add(new Vector3d(0, spin, 0).cross(new Vector3d(piece.middle())).mul(seconds));
        }
        ShipSweep.Hit hit = ShipSweep.firstHit(pieces, steps, List.of(wall), java.util.Set.of()).get();
        double middle = 20.5 - 41.0 / 15.0 / 2.0;
        assertEquals(middle, pieces.get(hit.box()).middle().x(), 1e-9, "the outermost piece, the fastest, meets it first");
        assertEquals(0.5 / (spin * seconds * middle), hit.time(), 1e-9);
        assertEquals(-1.0, hit.into().z(), 1e-9);
    }

    @Test
    void piecesCoverTheBoxAndAreFewWhenItHardlyTurns() {
        assertEquals(List.of(BEAM), ShipSweep.pieces(List.of(BEAM), 0.0, 0.025, 0.25), "no turn leaves it whole");
        assertEquals(List.of(BEAM), ShipSweep.pieces(List.of(BEAM), 0.01, 0.025, 0.25), "a slow turn leaves it whole");
        // A turned box cut fast: the pieces' volumes add up to the box's, each within it, and no more than the most.
        BodyBoxes.Box turned = new BodyBoxes.Box("", new Vector3d(3, 4, 5), new Vector3d(30, 8, 0.5), new Quaterniond().rotateY(0.7).rotateX(0.2));
        List<BodyBoxes.Box> pieces = ShipSweep.pieces(List.of(turned), 20.0, 0.025, 0.25);
        assertTrue(pieces.size() <= ShipSweep.MOST_PIECES, "too many pieces: " + pieces.size());
        assertTrue(pieces.size() > 1);
        double volume = 0.0;
        for (BodyBoxes.Box piece : pieces) {
            volume += 8.0 * piece.half().x() * piece.half().y() * piece.half().z();
            Vector3d local = new Quaterniond(turned.turn()).conjugate().transform(new Vector3d(piece.middle()).sub(turned.middle()));
            assertTrue(Math.abs(local.x) + piece.half().x() <= 30 + 1e-9 && Math.abs(local.y) + piece.half().y() <= 8 + 1e-9
                    && Math.abs(local.z) + piece.half().z() <= 0.5 + 1e-9, "a piece outside the box: " + local);
        }
        assertEquals(8.0 * 30 * 8 * 0.5, volume, 1e-6);
    }

    @Test
    void theFarthestCornerBoundsHowFarAPartIsFromTheMiddle() {
        assertEquals(Math.sqrt(20.5 * 20.5 + 0.25 + 0.25), ShipSweep.farthest(new Vector3d(), BEAM.bounds()), 1e-9);
        assertEquals(Math.sqrt(30.5 * 30.5 + 0.25 + 0.25), ShipSweep.farthest(new Vector3d(-10, 0, 0), BEAM.bounds()), 1e-9);
    }

    @Test
    void aPieceDoneWithAWallLeavesTheOtherPiecesToMeetIt() {
        BodyBoxes.Box near = new BodyBoxes.Box("", new Vector3d(0, 0, 0), new Vector3d(0.5, 0.5, 0.5), new Quaterniond());
        BodyBoxes.Box far = new BodyBoxes.Box("", new Vector3d(3, 0, 0), new Vector3d(0.5, 0.5, 0.5), new Quaterniond());
        ShipSweep.Obstacle wall = ShipSweep.Obstacle.of(new BodyBoxes.Box("", new Vector3d(1.5, 0, -1.5), new Vector3d(5, 0.5, 0.5), new Quaterniond()), new Vector3d());
        List<Vector3d> steps = List.of(new Vector3d(0, 0, -2), new Vector3d(0, 0, -2));
        ShipSweep.Hit first = ShipSweep.firstHit(List.of(near, far), steps, List.of(wall), java.util.Set.of()).get();
        ShipSweep.Hit other = ShipSweep.firstHit(List.of(near, far), steps, List.of(wall), java.util.Set.of(),
                java.util.Set.of(ShipSweep.pair(first.box(), 0))).get();
        assertTrue(other.box() != first.box(), "the other piece still meets the wall");
        assertTrue(ShipSweep.firstHit(List.of(near, far), steps, List.of(wall), java.util.Set.of(),
                java.util.Set.of(ShipSweep.pair(0, 0), ShipSweep.pair(1, 0))).isEmpty(), "both done with it, nothing meets it");
        assertTrue(ShipSweep.firstHit(List.of(near, far), steps, List.of(wall), java.util.Set.of(0)).isEmpty(), "the whole wall left out");
    }

    @Test
    void theFarthestCornerOfABoxIsMeasuredTurned() {
        assertEquals(ShipSweep.farthest(new Vector3d(-10, 0, 0), BEAM.bounds()), ShipSweep.farthest(new Vector3d(-10, 0, 0), BEAM), 1e-9);
        // A long box turned 45 degrees in its plane reaches its ends, and its box in the world never less.
        BodyBoxes.Box turned = new BodyBoxes.Box("", new Vector3d(), new Vector3d(17, 0.5, 0.5), new Quaterniond().rotateY(Math.PI / 4));
        double ends = Math.sqrt(17 * 17 + 0.5 * 0.5 + 0.5 * 0.5);
        assertEquals(ends, ShipSweep.farthest(new Vector3d(), turned), 1e-9);
        assertTrue(ShipSweep.farthest(new Vector3d(), turned.bounds()) >= ends - 1e-9, "its world box reaches as far");
        // A square ring of four such sides: its farthest corner, only a little short of its world box's (24.75).
        // The measured reach gains on rounder rings, whose world box has corners far outside the ring.
        double ring = 0.0;
        for (int side = 0; side < 4; side++) {
            BodyBoxes.Box wall = new BodyBoxes.Box("", new Quaterniond().rotateY(side * Math.PI / 2).transform(new Vector3d(0, 0, 17)),
                    new Quaterniond().rotateY(side * Math.PI / 2).transform(new Vector3d(17, 0.5, 0.5)).absolute(), new Quaterniond());
            ring = Math.max(ring, ShipSweep.farthest(new Vector3d(), wall));
        }
        assertEquals(Math.sqrt(17.5 * 17.5 + 17 * 17 + 0.25), ring, 1e-9, "a corner of the square");
    }

    @Test
    void aBigSpinningShipIsCutIntoNoMoreThanItsCap() {
        List<BodyBoxes.Box> boxes = new java.util.ArrayList<>();
        for (int i = 0; i < 40; i++) {
            boxes.add(new BodyBoxes.Box("", new Vector3d(i * 3, 0, 0), new Vector3d(20, 4, 4), new Quaterniond().rotateZ(i * 0.3)));
        }
        List<BodyBoxes.Box> pieces = ShipSweep.pieces(boxes, 30.0, 0.025, 0.25);
        assertTrue(pieces.size() <= ShipSweep.MOST_SHIP_PIECES, "too many pieces for one ship: " + pieces.size());
        assertTrue(pieces.size() >= boxes.size());
    }
}
