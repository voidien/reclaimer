package com.voidreclaimer.station;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.UnaryOperator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A bay aboard a ship (bay-on-ship): its room turned into the world, and a vessel inside it read in the carrier's plot. */
class BayRoomTest {
    private static final AABB ROOM = new AABB(0, 0, 0, 10, 4, 4);

    /** A quarter turn about y round the origin, then a shift: x goes to -z, z to x. */
    private static UnaryOperator<Vec3> quarterTurnThen(Vec3 shift) {
        return at -> new Vec3(at.z, at.y, -at.x).add(shift);
    }

    /** The inverse of {@link #quarterTurnThen}. */
    private static UnaryOperator<Vec3> undo(Vec3 shift) {
        return at -> {
            Vec3 back = at.subtract(shift);
            return new Vec3(-back.z, back.y, back.x);
        };
    }

    @Test
    void aBayOnNoShipReadsItsBoxAsBefore() {
        assertEquals(ROOM, BayRoom.worldBounds(ROOM, UnaryOperator.identity()));
        AABB hull = new AABB(1, 1, 1, 9, 3, 3);
        assertEquals(BayHoldRules.inside(ROOM, hull), BayRoom.inside(ROOM, hull, UnaryOperator.identity()));
        assertTrue(BayRoom.inside(ROOM, hull, UnaryOperator.identity()));
        assertFalse(BayRoom.inside(ROOM, hull.move(2, 0, 0), UnaryOperator.identity()), "two blocks out of the box's far end");
    }

    @Test
    void aTurnedCarriersRoomIsAskedForWhereItIsInTheWorld() {
        Vec3 shift = new Vec3(100, 50, 200);
        AABB world = BayRoom.worldBounds(ROOM, quarterTurnThen(shift));
        assertEquals(new AABB(100, 50, 190, 104, 54, 200), world, "ten long in x becomes ten long in -z");
    }

    @Test
    void aVesselTurnedWithItsCarrierIsInsideAndOneLyingAcrossIsNot() {
        Vec3 shift = new Vec3(100, 50, 200);
        UnaryOperator<Vec3> toWorld = quarterTurnThen(shift);
        UnaryOperator<Vec3> toCarrier = undo(shift);
        // A vessel 8 long that lies along the carrier's x, both turned the same: its own box, turned into the world and back, fits.
        AABB alongPlot = new AABB(1, 1, 1, 9, 3, 3);
        UnaryOperator<Vec3> vesselToCarrier = at -> toCarrier.apply(toWorld.apply(at));
        assertTrue(BayRoom.inside(ROOM, alongPlot, vesselToCarrier));
        // The same vessel lying along the world's x (across the carrier's room, 4 wide): it sticks out of the room's sides.
        UnaryOperator<Vec3> acrossToCarrier = at -> toCarrier.apply(at.add(shift).add(-5, 0, -5));
        assertFalse(BayRoom.inside(ROOM, alongPlot, acrossToCarrier));
    }
}
