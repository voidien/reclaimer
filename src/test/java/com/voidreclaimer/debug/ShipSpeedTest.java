package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** How {@code debug shipspeed} and {@code debug shipspin} name the vessel they set going ({@link ShipSpeed#vessel}). */
class ShipSpeedTest {
    private static final UUID ID = UUID.fromString("e320fe47-1111-2222-3333-444455556666");

    @Test
    void anUnnamedVesselIsNamedByItsId() {
        assertEquals("Vessel e320fe47", ShipSpeed.vessel(null, ID), "an assembled vessel has no name: not \"Ship null\"");
        assertEquals("Vessel e320fe47", ShipSpeed.vessel("  ", ID), "a blank name reads as none");
    }

    @Test
    void aNamedVesselKeepsItsName() {
        assertEquals("Vessel Kestrel", ShipSpeed.vessel("Kestrel", ID));
    }
}
