package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShipLeaveTest {
    private static final Vec3 CARRY = new Vec3(0, 2.8, 0);

    @Test
    void eachTrackedTickMovesTheMarkOnWithTheShipsCarry() {
        ReleaseGrace.Mark mark = ShipLeave.next(new ReleaseGrace.Mark(5, Vec3.ZERO, 5), true, 40, CARRY);
        assertEquals(40, mark.at());
        assertEquals(CARRY, mark.carry());
        // Fresh: a grace spent at an earlier leave is open again only by a new tick on a ship.
        assertEquals(Long.MAX_VALUE, mark.last());
    }

    @Test
    void anUntrackedTickKeepsTheLastMarkWhichRunsOutOnItsOwn() {
        ReleaseGrace.Mark before = new ReleaseGrace.Mark(40, CARRY);
        assertSame(before, ShipLeave.next(before, false, 41, Vec3.ZERO));
        assertNull(ShipLeave.next(null, false, 41, CARRY));
        // 18 blocks back along the carry is spared just after the last tracked tick, not past the grace's window.
        Vec3 back = CARRY.normalize().scale(-18.0);
        assertTrue(ReleaseGrace.allows(before, 41, back, 4.0));
        assertFalse(ReleaseGrace.allows(before, 40 + ReleaseGrace.TICKS + 1, back, 4.0));
    }
}
