package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ToastClearanceTest {
    @Test
    void withNoToastTheCornerStaysWhereItIs() {
        assertEquals(0, new ToastClearance().drop(1000));
    }

    @Test
    void theCornerStartsUnderTheLowestToast() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 247, 32);
        toasts.note(1000, 247, 78);
        toasts.note(1016, 247, 32);
        assertEquals(78 + ToastClearance.GAP, toasts.drop(1017), "the upper toast, drawn first next frame, must not pull the corner up");
    }

    @Test
    void theCornerComesBackUpOnceTheToastHasGone() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 247, 32);
        assertEquals(32 + ToastClearance.GAP, toasts.drop(1000 + ToastClearance.FRESH_MS));
        assertEquals(0, toasts.drop(1001 + ToastClearance.FRESH_MS));
    }

    @Test
    void whenTheLowerToastGoesTheCornerRisesToTheOneLeft() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 247, 78);
        toasts.note(1001 + ToastClearance.FRESH_MS, 247, 32);
        assertEquals(32 + ToastClearance.GAP, toasts.drop(1001 + ToastClearance.FRESH_MS));
    }

    @Test
    void aResetForgetsTheToasts() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 247, 32);
        toasts.reset();
        assertEquals(0, toasts.drop(1000));
        assertEquals(ToastClearance.NONE, toasts.left(1000));
    }

    @Test
    void withNoToastTheTopCentreKeepsItsRoom() {
        assertEquals(ToastClearance.NONE, new ToastClearance().left(1000));
    }

    @Test
    void theTopCentreKeepsLeftOfTheLeftmostToastWhileItShows() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 300, 32);
        toasts.note(1016, 247, 32);
        toasts.note(1032, 260, 32);
        assertEquals(247, toasts.left(1033), "a toast sliding back out must not give the room back before it has gone");
        assertEquals(ToastClearance.NONE, toasts.left(1017 + ToastClearance.FRESH_MS), "the room comes back once no toast is drawn");
    }

    @Test
    void aFirstDustToastLeavesTheCloudsNameItsRoomAtTheTopCentre() {
        // GUI 427 wide, as 1280 x 720 at scale 3: the dust meter ends at 82, the toast (180 wide) starts at 247.
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 427 - 180, 40);
        // "Carbon cloud: 1% density" with its icons at both ends is about 147 wide.
        HudSlots.Band band = HudSlots.topCentreBand(427, 147, 82, Math.min(toasts.left(1000), 427));
        assertTrue(band.left() + band.room() < 427 - 180, "the band ends left of the toast: " + band);
        assertTrue(band.room() >= 147, "the cloud's name still fits: " + band);
    }
}
