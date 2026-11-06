package com.voidreclaimer.ship.motion;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ShipDustDragTest {
    @Test
    void aShipKeepsWhatABodyKeepsATick() {
        assertEquals(0.96, ShipDustDrag.keep(0.04, 1.0, 0.05), 1.0E-12, "a whole tick at full density, as a body");
        double half = ShipDustDrag.keep(0.04, 1.0, 0.025);
        assertEquals(0.96, half * half, 1.0E-12, "two physics steps of half a tick each come to the same");
        assertEquals(0.98, ShipDustDrag.keep(0.04, 0.5, 0.05), 1.0E-12, "half the density, half the drag");
    }

    @Test
    void noCloudOrNoDragKeepsEverything() {
        assertEquals(1.0, ShipDustDrag.keep(0.04, 0.0, 0.025), 1.0E-12);
        assertEquals(1.0, ShipDustDrag.keep(0.0, 1.0, 0.025), 1.0E-12);
        assertEquals(0.0, ShipDustDrag.keep(5.0, 1.0, 0.05), 1.0E-12, "never past a stop");
    }
}
