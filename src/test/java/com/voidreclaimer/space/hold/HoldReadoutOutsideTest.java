package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * {@code debug held}'s lines of what came from outside a hold: the knocks folded into its frame ({@link HoldReadout#knocks},
 * n1127d-debug-held-outside-push) and the ships' blocks a hold in the world's frame meets ({@link HoldReadout#shipsNear},
 * n1128f-debug-held-ships-near).
 */
class HoldReadoutOutsideTest {
    @Test
    void aHoldNeverPushedSaysSo() {
        assertEquals("  pushed from outside its walk: never since it was taken", HoldReadout.knocks(0, Vec3.ZERO, 5L, Vec3.ZERO, 5L));
    }

    @Test
    void oneKnockGivesItsSpeedInTheFrameAndWhen() {
        assertEquals("  pushed from outside its walk: 1 time since it was taken; the last (0.000, 0.000, 0.400) (0.4000 b/t) in its frame 1 tick ago",
                HoldReadout.knocks(1, new Vec3(0.0, 0.0, 0.4), 1L, new Vec3(0.0, 0.0, 0.4), 1L));
    }

    @Test
    void severalKnocksGiveTheLastAndTheLargest() {
        assertEquals("  pushed from outside its walk: 3 times since it was taken; the last (0.100, 0.000, 0.000) (0.1000 b/t) in its frame 2 ticks ago, "
                + "the largest (0.000, -0.500, 0.000) (0.5000 b/t) 40 ticks ago",
                HoldReadout.knocks(3, new Vec3(0.1, 0.0, 0.0), 2L, new Vec3(0.0, -0.5, 0.0), 40L));
    }

    @Test
    void theShipsNearCountTheirParts() {
        assertEquals("  ships near: none (no ship's block within 0.25 of its box)", HoldReadout.shipsNear(0, 0));
        assertEquals("  ships near: 1 part of 1 ship", HoldReadout.shipsNear(1, 1));
        assertEquals("  ships near: 14 parts of 2 ships", HoldReadout.shipsNear(14, 2));
    }

    @Test
    void aHoldNotesEachKnockAndKeepsTheLargest() {
        Hold hold = new Hold(java.util.UUID.randomUUID(), net.minecraft.core.Direction.UP, 0.08, Vec3.ZERO);
        hold.noteKnock(new Vec3(0.0, 0.5, 0.0), 10L);
        hold.noteKnock(new Vec3(0.1, 0.0, 0.0), 12L);
        assertEquals(2, hold.knocks);
        assertEquals(new Vec3(0.1, 0.0, 0.0), hold.lastKnock);
        assertEquals(12L, hold.lastKnockAt);
        assertEquals(new Vec3(0.0, 0.5, 0.0), hold.largestKnock);
        assertEquals(10L, hold.largestKnockAt);
    }
}
