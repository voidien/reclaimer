package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class UplinkRideReadoutTest {
    private static final UUID SHIP = UUID.fromString("0a1b2c3d-1111-2222-3333-444455556666");
    private static final Vec3 LOCAL = new Vec3(20_481_033.5, 0.2, 20_481_032.5);
    private static final Vec3 LEFT = new Vec3(100.0, 80.25, -40.0);

    @Test
    void theLineNamesTheVesselTheSpotAndWhereItIsNow() {
        assertEquals("Rides vessel 0a1b2c3d, left through its own Uplink at 20481033.5 0.2 20481032.5 in the vessel's own blocks, now at 120.0 80.3 -40.0.",
                UplinkRideReadout.line(SHIP, LOCAL, LEFT, new Vec3(120.0, 80.25, -40.0), false));
    }

    @Test
    void aVesselNotLoadedOrInAPullLeavesTheBodyWhereItWasLastCarried() {
        assertEquals("Rides vessel 0a1b2c3d, left through its own Uplink at 20481033.5 0.2 20481032.5 in the vessel's own blocks; the vessel isn't loaded,"
                + " so the body waits where it was last carried, at 100.0 80.3 -40.0.", UplinkRideReadout.line(SHIP, LOCAL, LEFT, null, false));
        assertEquals("Rides vessel 0a1b2c3d, left through its own Uplink at 20481033.5 0.2 20481032.5 in the vessel's own blocks, now at 0.0 80.0 0.0,"
                + " in a black hole's pull: the body waits at its last spot outside, at 100.0 80.3 -40.0.",
                UplinkRideReadout.line(SHIP, LOCAL, LEFT, new Vec3(0.0, 80.0, 0.0), true));
    }

    @Test
    void aBodyLeftOnNoVesselStaysWhereItWasLeft() {
        assertEquals("Left through its own Uplink on no vessel, at 100.0 80.3 -40.0: it stays there.", UplinkRideReadout.line(null, null, LEFT, null, false));
    }
}
