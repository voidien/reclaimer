package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.space.hold.SavedHold;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * The wake's first choice, which {@code link status} reads too: whether a body woken there woke on its spot on the ship; and what a body
 * woken before its ship was loaded does each tick.
 */
class WakeOnSpotTest {
    private static final Vec3 FROM = new Vec3(100.0, 80.0, -40.0);

    @Test
    void aBodyWokenWhereItsLinkWasOnASpotThatStayedIsOnIt() {
        assertTrue(BodyUplink.wokeOnSpot(FROM, FROM, FROM, 0.0, false));
        assertTrue(BodyUplink.wokeOnSpot(FROM.add(0.04, 0.0, 0.0), FROM, FROM.add(0.0, 0.04, 0.0), 0.0, false));
    }

    @Test
    void aSpotAheadByATicksTravelStillCounts() {
        assertTrue(BodyUplink.wokeOnSpot(FROM, FROM, FROM.add(0.5, 0.0, 0.0), 0.5, false));
        assertFalse(BodyUplink.wokeOnSpot(FROM, FROM, FROM.add(0.6, 0.0, 0.0), 0.5, false));
    }

    @Test
    void aBodyWokenElsewhereOrASpotInAPullIsNot() {
        assertFalse(BodyUplink.wokeOnSpot(FROM.add(0.0, 0.06, 0.0), FROM, FROM, 0.0, false));
        assertFalse(BodyUplink.wokeOnSpot(FROM, FROM, FROM, 0.0, true));
    }

    @Test
    void aBodyWokenBeforeItsShipWaitsAndStandsOnceItIsThere() {
        assertEquals(SavedHold.Step.WAIT, BodyUplink.afterWake(false, false, false, FROM, FROM, 0));
        assertEquals(SavedHold.Step.WAIT, BodyUplink.afterWake(false, false, false, FROM.add(0.04, 0.0, 0.0), FROM, SavedHold.WAIT_UNLOADED - 1));
        assertEquals(SavedHold.Step.RESUME, BodyUplink.afterWake(false, true, false, FROM, FROM, 3));
    }

    @Test
    void aBodyThatMovedOrWentElsewhereOrWaitedTooLongIsLeftAsItIs() {
        assertEquals(SavedHold.Step.DROP, BodyUplink.afterWake(false, false, false, FROM.add(0.0, 0.06, 0.0), FROM, 1), "moved, its ship not there");
        assertEquals(SavedHold.Step.DROP, BodyUplink.afterWake(false, true, false, FROM.add(0.0, 0.06, 0.0), FROM, 1), "moved, its ship there");
        assertEquals(SavedHold.Step.DROP, BodyUplink.afterWake(false, true, true, FROM, FROM, 1), "elsewhere, or held already");
        assertEquals(SavedHold.Step.DROP, BodyUplink.afterWake(true, false, false, FROM, FROM, 1), "its ship gone for good");
        assertEquals(SavedHold.Step.DROP, BodyUplink.afterWake(false, false, false, FROM, FROM, SavedHold.WAIT_UNLOADED), "waited too long");
    }
}
