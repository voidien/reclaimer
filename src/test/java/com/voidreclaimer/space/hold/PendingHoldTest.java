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

    private static final org.joml.Quaterniond FROM = new org.joml.Quaterniond().rotateY(0.6).rotateX(0.35);

    @Test
    void aLookForTheWaitingShipRidesWithItsWord() {
        PendingHold pending = new PendingHold();
        pending.offer(word(SHIP));
        assertTrue(pending.addLookFrom(SHIP, FROM));
        HeldStatePayload given = pending.tick(ship -> ship.equals(SHIP));
        assertEquals(FROM, given.lookFrom());
        assertEquals(word(SHIP).withLookFrom(FROM), given);
    }

    @Test
    void aLookForAnotherShipOrNoWordIsRefused() {
        PendingHold pending = new PendingHold();
        assertFalse(pending.addLookFrom(SHIP, FROM), "no word waits");
        pending.offer(word(SHIP));
        assertFalse(pending.addLookFrom(new UUID(9L, 9L), FROM));
        assertNull(pending.tick(ship -> true).lookFrom());
    }

    /** A newer whole word for the same ship replaces the kept one with its look (the reviewer of reheld-crew-look): it is not dropped. */
    @Test
    void aNewerWordForTheSameShipKeepsTheLook() {
        PendingHold pending = new PendingHold();
        pending.offer(word(SHIP));
        pending.addLookFrom(SHIP, FROM);
        HeldStatePayload newer = pending.replaceWith(word(SHIP));
        assertEquals(FROM, newer.lookFrom(), "the newer word carries the look");
        assertNull(pending.ship(), "the kept word is forgotten");
        pending.offer(newer);
        assertEquals(FROM, pending.tick(ship -> true).lookFrom(), "kept again, it gives the look with the hold");
    }

    @Test
    void aNewerWordForAnotherShipOrALetGoDropsTheLook() {
        PendingHold pending = new PendingHold();
        pending.offer(word(SHIP));
        pending.addLookFrom(SHIP, FROM);
        assertNull(pending.replaceWith(word(new UUID(9L, 9L))).lookFrom(), "another ship's hold");
        pending.offer(word(SHIP));
        pending.addLookFrom(SHIP, FROM);
        assertNull(pending.replaceWith(HeldStatePayload.letGo(7, true)).lookFrom(), "a let-go");
        org.joml.Quaterniond own = new org.joml.Quaterniond().rotateZ(1.0);
        pending.offer(word(SHIP));
        pending.addLookFrom(SHIP, FROM);
        assertEquals(own, pending.replaceWith(word(SHIP).withLookFrom(own)).lookFrom(), "a newer word's own look wins");
    }

    @Test
    void theReadoutLineGivesTheWaitingWordsShipWaitAndLookFrom() {
        PendingHold pending = new PendingHold();
        assertEquals("no hold word waiting", pending.line());
        pending.offer(word(SHIP));
        pending.tick(ship -> false);
        pending.tick(ship -> false);
        assertEquals("hold word waiting 2 of " + PendingHold.MOST_WAIT + " ticks for ship 00000000, lookFrom none", pending.line());
        pending.addLookFrom(SHIP, FROM);
        String expected = String.format(java.util.Locale.ROOT, "(%.3f, %.3f, %.3f, %.3f)", FROM.x(), FROM.y(), FROM.z(), FROM.w());
        assertTrue(pending.line().endsWith("lookFrom " + expected), pending.line());
        pending.tick(ship -> true);
        assertEquals("no hold word waiting", pending.line(), "a word taken up still shows as waiting");
    }
}
