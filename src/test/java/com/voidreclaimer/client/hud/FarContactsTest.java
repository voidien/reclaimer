package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.SensorContactsPayload.Far;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What a Vessel Sensor aboard adds to the contacts, on the client ({@link FarContacts}). */
class FarContactsTest {
    private static final Far MOVING = new Far(new UUID(0, 1), new Vec3(400, 0, 0), new Vec3(-10, 0, 4), 12, false, false);
    private static final Far OTHER = new Far(new UUID(0, 2), new Vec3(0, 0, 350), Vec3.ZERO, 6, true, false);

    @Test
    void aScanCountsForTwoSecondsAndNoLonger() {
        assertTrue(FarContacts.fresh(0));
        assertTrue(FarContacts.fresh(25), "one scan late");
        assertTrue(FarContacts.fresh(-3), "the server set the clock back a little");
        assertFalse(FarContacts.fresh(41), "stale");
        assertFalse(FarContacts.fresh(-5000), "the time was set back");
    }

    @Test
    void aFarVesselKeepsItsSpeedBetweenTwoScans() {
        assertEquals(new Vec3(400, 0, 0), FarContacts.at(MOVING, 0));
        assertEquals(0, FarContacts.at(MOVING, 20).distanceTo(new Vec3(390, 0, 4)), 1e-9, "a second on");
    }

    @Test
    void aVesselKnownBothWaysShowsOnce() {
        assertEquals(List.of(OTHER), FarContacts.rest(List.of(MOVING, OTHER), Set.of(MOVING.id())::contains));
        assertEquals(List.of(MOVING, OTHER), FarContacts.rest(List.of(MOVING, OTHER), id -> false));
    }
}
