package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class ShipGapTest {
    @Test
    void aMovingShipSaysHowManyTicksTheClientIsBehind() {
        String line = ShipGap.line("Test Ship", new Vec3(0, 0, 10), new Vec3(0, 0, 0), new Vec3(0, 0, -30), new Vec3(0, 3, 14));
        assertEquals("Client sees Test Ship at 0.0 0.0 10.0, 10.0 from the server's, 6.7 ticks behind it, 0.0 -3.0 -4.0 from the body", line);
    }

    @Test
    void aShipAtRestHasNoLag() {
        String line = ShipGap.line("Dock", new Vec3(1, 2, 3), new Vec3(1, 2, 3), Vec3.ZERO, new Vec3(1, 2, 3));
        assertEquals("Client sees Dock at 1.0 2.0 3.0, 0.0 from the server's, 0.0 0.0 0.0 from the body", line);
    }

    @Test
    void aShipWithNoNameIsStillAShip() {
        String line = ShipGap.line(null, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO, Vec3.ZERO);
        assertEquals("Client sees a ship at 0.0 0.0 0.0, 0.0 from the server's, 0.0 0.0 0.0 from the body", line);
    }
}
