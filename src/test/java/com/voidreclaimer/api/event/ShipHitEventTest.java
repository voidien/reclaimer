package com.voidreclaimer.api.event;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShipHitEventTest {
    private static ShipHitEvent between(double otherMass) {
        return new ShipHitEvent(null, UUID.randomUUID(), UUID.randomUUID(), Vec3.ZERO, new Vec3(0, 1, 0), 200.0, 10.0, otherMass, 0.5);
    }

    @Test
    void theBounceIsHeldFromZeroToOne() {
        ShipHitEvent hit = between(10.0);
        assertEquals(0.0, hit.getBounce(), "a dead stop by default");
        hit.setBounce(5.0);
        assertEquals(1.0, hit.getBounce());
        hit.setBounce(-1.0);
        assertEquals(0.0, hit.getBounce());
        hit.setBounce(0.4);
        hit.setBounce(Double.NaN);
        assertEquals(0.4, hit.getBounce(), "NaN changes nothing");
    }

    @Test
    void theShareIsHeldFromZeroToOneBetweenTwoShips() {
        ShipHitEvent hit = between(10.0);
        assertEquals(0.5, hit.getShare());
        hit.setShare(2.0);
        assertEquals(1.0, hit.getShare());
        hit.setShare(-1.0);
        assertEquals(0.0, hit.getShare());
        hit.setShare(Double.NaN);
        assertEquals(0.0, hit.getShare(), "NaN changes nothing");
    }

    @Test
    void theWorldAndAHeldShipTakeNoneOfTheStop() {
        ShipHitEvent world = new ShipHitEvent(null, UUID.randomUUID(), null, Vec3.ZERO, new Vec3(0, 1, 0), 200.0, 10.0, Double.POSITIVE_INFINITY, 0.5);
        assertEquals(1.0, world.getShare(), "against the world the ship takes it all, whatever it was given");
        world.setShare(0.0);
        assertEquals(1.0, world.getShare());
        ShipHitEvent held = between(Double.POSITIVE_INFINITY);
        assertEquals(1.0, held.getShare(), "a ship held against the world counts as the world");
        held.setShare(0.0);
        assertEquals(1.0, held.getShare());
    }
}
