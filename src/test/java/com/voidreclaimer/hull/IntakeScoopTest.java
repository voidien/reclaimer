package com.voidreclaimer.hull;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class IntakeScoopTest {
    @Test
    void theWayFlownMouthFirstCountsByDensity() {
        assertEquals(0.2f, IntakeScoop.dust(10, 10, 1, 0.02), 1e-6f);
        assertEquals(0.05f, IntakeScoop.dust(10, 5, 0.5, 0.02), 1e-6f);
    }

    @Test
    void backwardsStillAndAJumpGiveNothing() {
        assertEquals(0f, IntakeScoop.dust(10, -10, 1, 0.02));
        assertEquals(0f, IntakeScoop.dust(0, 0, 1, 0.02));
        assertEquals(0f, IntakeScoop.dust(2000, 300, 1, 0.02));
    }
}
