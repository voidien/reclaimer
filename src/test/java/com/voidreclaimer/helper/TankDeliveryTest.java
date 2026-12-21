package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class TankDeliveryTest {
    @Test
    void allOfItWhenAllFits() {
        assertEquals(20f, TankDelivery.mostThatFits(20f, amount -> amount <= 50f));
    }

    @Test
    void theRoomLeftWhenNotAllFits() {
        float given = TankDelivery.mostThatFits(20f, amount -> amount <= 7.5f);
        assertTrue(given <= 7.5f, "never more than the room: " + given);
        assertTrue(given > 7.5f - 1.0e-4f, "near all of the room: " + given);
    }

    @Test
    void nothingWhenNoneFitsOrNoneIsHeld() {
        assertEquals(0f, TankDelivery.mostThatFits(20f, amount -> false));
        assertEquals(0f, TankDelivery.mostThatFits(0f, amount -> true));
        assertEquals(0f, TankDelivery.mostThatFits(Float.NaN, amount -> true));
    }
}
