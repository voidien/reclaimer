package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ToastClearanceTest {
    @Test
    void withNoToastTheCornerStaysWhereItIs() {
        assertEquals(0, new ToastClearance().drop(1000));
    }

    @Test
    void theCornerStartsUnderTheLowestToast() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 32);
        toasts.note(1000, 78);
        toasts.note(1016, 32);
        assertEquals(78 + ToastClearance.GAP, toasts.drop(1017), "the upper toast, drawn first next frame, must not pull the corner up");
    }

    @Test
    void theCornerComesBackUpOnceTheToastHasGone() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 32);
        assertEquals(32 + ToastClearance.GAP, toasts.drop(1000 + ToastClearance.FRESH_MS));
        assertEquals(0, toasts.drop(1001 + ToastClearance.FRESH_MS));
    }

    @Test
    void whenTheLowerToastGoesTheCornerRisesToTheOneLeft() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 78);
        toasts.note(1001 + ToastClearance.FRESH_MS, 32);
        assertEquals(32 + ToastClearance.GAP, toasts.drop(1001 + ToastClearance.FRESH_MS));
    }

    @Test
    void aResetForgetsTheToasts() {
        ToastClearance toasts = new ToastClearance();
        toasts.note(1000, 32);
        toasts.reset();
        assertEquals(0, toasts.drop(1000));
    }
}
