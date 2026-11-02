package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class HomeTripTest {
    private static final float BELOW = 0.2f, FULL = 0.9f;
    private static final HomeTrip.Home NEAR = new HomeTrip.Home(new Vec3(5, 0, 0), 2.0);
    private static final HomeTrip.Home FAR = new HomeTrip.Home(new Vec3(50, 0, 0), 2.0);

    @Test
    void aDroneSetsOffOnlyWhenLow() {
        assertTrue(HomeTrip.wanted(0.1f, false, BELOW, FULL));
        assertFalse(HomeTrip.wanted(0.5f, false, BELOW, FULL));
    }

    @Test
    void aTripLastsUntilTheBatteryIsWellUp() {
        assertTrue(HomeTrip.wanted(0.5f, true, BELOW, FULL), "halfway, it stays");
        assertFalse(HomeTrip.wanted(0.9f, true, BELOW, FULL), "full enough, it goes back");
    }

    @Test
    void theNearerPlaceWins() {
        assertEquals(Optional.of(NEAR), HomeTrip.nearer(Vec3.ZERO, Optional.of(FAR), Optional.of(NEAR)));
        assertEquals(Optional.of(FAR), HomeTrip.nearer(Vec3.ZERO, Optional.of(FAR), Optional.empty()));
        assertEquals(Optional.of(NEAR), HomeTrip.nearer(Vec3.ZERO, Optional.empty(), Optional.of(NEAR)));
        assertTrue(HomeTrip.nearer(Vec3.ZERO, Optional.empty(), Optional.empty()).isEmpty());
    }

    @Test
    void aPlaceIsReachedFromWithinItsReach() {
        assertTrue(NEAR.reachedFrom(new Vec3(4, 0, 0)));
        assertFalse(NEAR.reachedFrom(new Vec3(1, 0, 0)));
    }
}
