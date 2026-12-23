package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.voidreclaimer.client.input.ArLinkKeyContext;
import com.voidreclaimer.client.input.SeatKeyContext;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.junit.jupiter.api.Test;

/** Choosing the Mk II's target contact by looking at it, and keeping it (docs/design/ui.md, "HUD Link Mk II: navigation"). */
class ContactTargetTest {
    private static final Vec3 LOOK = new Vec3(0, 0, 1);

    private static ContactLayer.Seen seen(double x, double z, double across) {
        return new ContactLayer.Seen(UUID.randomUUID(), new Vec3(x, 0, z), across, ContactLayer.Kind.VESSEL, Vec3.ZERO, 0, Double.POSITIVE_INFINITY);
    }

    @Test
    void theContactUnderTheCrosshairIsChosenAndNothingFarOffIt() {
        ContactLayer.Seen ahead = seen(3, 100, 4);
        ContactLayer.Seen beside = seen(30, 100, 4);
        ContactLayer.Seen behind = seen(0, -50, 4);
        assertEquals(ahead, ContactTarget.lookedAt(List.of(beside, behind, ahead), Vec3.ZERO, LOOK));
        assertNull(ContactTarget.lookedAt(List.of(beside, behind), Vec3.ZERO, LOOK), "looking at nothing");
        assertNull(ContactTarget.lookedAt(List.of(), Vec3.ZERO, LOOK));
    }

    @Test
    void aBigHullCountsToItsEdgeAndASmallThingInFrontOfItIsStillChosen() {
        ContactLayer.Seen station = seen(30, 100, 80);
        assertEquals(station, ContactTarget.lookedAt(List.of(station), Vec3.ZERO, LOOK), "its middle is 17 degrees off, its hull under the crosshair");
        ContactLayer.Seen tug = seen(0, 50, 4);
        assertEquals(tug, ContactTarget.lookedAt(List.of(station, tug), Vec3.ZERO, LOOK));
        assertEquals(tug, ContactTarget.lookedAt(List.of(tug, station), Vec3.ZERO, LOOK), "in either order");
    }

    @Test
    void theTargetIsAlwaysShownAndOnce() {
        ContactLayer.Seen near = seen(0, 20, 4);
        ContactLayer.Seen far = seen(0, 250, 4);
        assertEquals(List.of(far, near), ContactTarget.withTarget(List.of(near), far), "not among the nearest");
        assertEquals(List.of(far, near), ContactTarget.withTarget(List.of(near, far), far));
        assertEquals(List.of(near), ContactTarget.withTarget(List.of(near), null), "none chosen, or out of sight");
        assertEquals(far, ContactTarget.find(List.of(near, far), far.id()));
        assertNull(ContactTarget.find(List.of(near), far.id()), "gone");
    }

    @Test
    void aTargetIsLetGoOnlyWhenGoneForAWhile() {
        int gone = 0;
        for (int tick = 0; tick < 60; tick++) {
            gone = ContactTarget.goneFor(gone, false);
        }
        assertEquals(60, gone);
        assertEquals(0, ContactTarget.goneFor(gone, true), "back in range starts it again");
        assertEquals(true, gone < ContactTarget.LOST_TICKS, "three seconds out of range lets nothing go");
    }

    @Test
    void itsKeyCanActWithEveryKeyButAScreens() {
        for (var other : List.of(KeyConflictContext.IN_GAME, KeyConflictContext.UNIVERSAL, SeatKeyContext.HELM, SeatKeyContext.BODY, ArLinkKeyContext.INSTANCE)) {
            assertEquals(true, ArLinkKeyContext.INSTANCE.conflicts(other), other.toString());
        }
        assertEquals(false, ArLinkKeyContext.INSTANCE.conflicts(KeyConflictContext.GUI));
    }
}
