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

    @Test
    void aVesselPutAwaySaysItWasLastSeenThereAndIsMarkedWithNoSizeKnown() {
        var away = new ContactLayer.Seen(new UUID(0, 3), new Vec3(400, 0, 0), 0, ContactLayer.Kind.VESSEL, Vec3.ZERO, 0, Double.POSITIVE_INFINITY, true);
        assertEquals("hud.void_reclaimer.contact.last_seen", what(ContactLayer.label(away, Vec3.ZERO, null)));
        assertEquals("hud.void_reclaimer.contact.last_seen", what(ContactLayer.label(away, Vec3.ZERO, "Old tug")), "a label of your own hides that it is not there now");
        var here = new ContactLayer.Seen(new UUID(0, 4), new Vec3(400, 0, 0), 5, ContactLayer.Kind.VESSEL, Vec3.ZERO, 0, Double.POSITIVE_INFINITY);
        assertEquals("hud.void_reclaimer.contact.vessel", what(ContactLayer.label(here, Vec3.ZERO, null)));
        assertEquals(List.of(away), ContactLayer.nearest(List.of(away), Vec3.ZERO, 4), "a ship saved before sizes were kept shows nothing");
    }

    @Test
    void aVesselWithItsTransponderOnGoesByItsName() {
        var named = new ContactLayer.Seen(new UUID(0, 5), new Vec3(400, 0, 0), 5, ContactLayer.Kind.VESSEL, Vec3.ZERO, 0, Double.POSITIVE_INFINITY);
        var quiet = new ContactLayer.Seen(new UUID(0, 6), new Vec3(400, 0, 0), 5, ContactLayer.Kind.VESSEL, Vec3.ZERO, 0, Double.POSITIVE_INFINITY);
        VesselCalls.onCalls(new com.voidreclaimer.network.VesselCallsPayload(java.util.Map.of(named.id(), "Slow Burn")));
        try {
            var words = (net.minecraft.network.chat.contents.TranslatableContents) ContactLayer.label(named, Vec3.ZERO).getContents();
            assertEquals("Slow Burn", ((net.minecraft.network.chat.Component) words.getArgs()[0]).getString());
            assertEquals("hud.void_reclaimer.contact.vessel", what(ContactLayer.label(quiet, Vec3.ZERO)));
        } finally {
            VesselCalls.onCalls(new com.voidreclaimer.network.VesselCallsPayload(java.util.Map.of()));
        }
    }

    /** The key of the words a contact's label names it by. */
    private static String what(net.minecraft.network.chat.Component label) {
        var args = ((net.minecraft.network.chat.contents.TranslatableContents) label.getContents()).getArgs();
        return ((net.minecraft.network.chat.contents.TranslatableContents) ((net.minecraft.network.chat.Component) args[0]).getContents()).getKey();
    }
}
