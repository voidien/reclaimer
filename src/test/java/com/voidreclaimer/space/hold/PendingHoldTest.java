package com.voidreclaimer.space.hold;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.HeldStatePayload;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class PendingHoldTest {
    private static final UUID SHIP = new UUID(1L, 2L);

    private static HeldStatePayload word(UUID ship) {
        return HeldStatePayload.held(7, ship, Direction.UP, 0.1, Vec3.ZERO, Vec3.ZERO, true, new Vec3(0, 1, 0), false, false, Float.NaN);
    }

    @Test
    void aWordWaitsForItsShipAndIsGivenBackOnce() {
        PendingHold pending = new PendingHold();
        HeldStatePayload kept = word(SHIP);
        pending.offer(kept);
        assertNull(pending.tick(ship -> false));
        assertNull(pending.tick(ship -> false));
        assertSame(kept, pending.tick(ship -> ship.equals(SHIP)));
        assertNull(pending.tick(ship -> true), "given back once");
        assertNull(pending.ship());
    }

    @Test
    void aWordForAnotherShipKeepsWaiting() {
        PendingHold pending = new PendingHold();
        pending.offer(word(SHIP));
        assertNull(pending.tick(ship -> ship.equals(new UUID(9L, 9L))));
        assertEquals(SHIP, pending.ship());
    }

    @Test
    void aClearedWordIsNotGivenBack() {
        PendingHold pending = new PendingHold();
        pending.offer(word(SHIP));
        pending.clear();
        assertNull(pending.tick(ship -> true));
    }

    @Test
    void aNewerWordReplacesTheOlderAndRestartsTheWait() {
        PendingHold pending = new PendingHold();
        pending.offer(word(SHIP));
        for (int i = 0; i < PendingHold.MOST_WAIT - 1; i++) {
            pending.tick(ship -> false);
        }
        HeldStatePayload newer = word(new UUID(3L, 4L));
        pending.offer(newer);
        for (int i = 0; i < PendingHold.MOST_WAIT; i++) {
            assertNull(pending.tick(ship -> false));
        }
        assertSame(newer, pending.tick(ship -> true), "still kept: its own wait began again");
    }

    @Test
    void aWordGivesUpWhenItsShipNeverComes() {
        PendingHold pending = new PendingHold();
        pending.offer(word(SHIP));
        for (int i = 0; i <= PendingHold.MOST_WAIT; i++) {
            assertNull(pending.tick(ship -> false));
        }
        assertNull(pending.ship());
        assertNull(pending.tick(ship -> true));
    }

    @Test
    void aLookForTheWaitingShipRidesWithItsWord() {
        PendingHold pending = new PendingHold();
        pending.offer(word(SHIP));
        Vec3 look = new Vec3(0.0, -0.6, 0.8);
        assertTrue(pending.addLook(SHIP, look));
        HeldStatePayload given = pending.tick(ship -> ship.equals(SHIP));
        assertEquals(look, given.look());
        assertEquals(word(SHIP).withLook(look), given);
    }

    @Test
    void aLookForAnotherShipOrNoWordIsRefused() {
        PendingHold pending = new PendingHold();
        assertFalse(pending.addLook(SHIP, new Vec3(1.0, 0.0, 0.0)), "no word waits");
        pending.offer(word(SHIP));
        assertFalse(pending.addLook(new UUID(9L, 9L), new Vec3(1.0, 0.0, 0.0)));
        assertNull(pending.tick(ship -> true).look());
    }
}
