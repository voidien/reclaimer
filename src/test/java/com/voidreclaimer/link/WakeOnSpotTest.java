package com.voidreclaimer.link;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The wake's first choice, which {@code link status} reads too: whether a body woken there woke on its spot on the ship. */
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
}
