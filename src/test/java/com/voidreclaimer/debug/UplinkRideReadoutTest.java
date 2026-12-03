package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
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
    void theFacingLineNamesTheKeptFacingInTheVesselsFrameAndInTheWorld() {
        // Looking along the vessel's own +z is yaw 0 in its frame; a vessel turned a quarter about its y axis carries that look to the
        // world's +x, yaw -90.
        assertEquals("Facing kept on the vessel: 0.00 0.00 1.00 in its own frame (yaw 0.0, pitch 0.0 in it), on the vessel as it lies now"
                + " yaw -90.0, pitch 0.0 in the world.", UplinkRideReadout.facing(new Vec3(0.0, 0.0, 1.0), new Quaterniond().rotateY(Math.PI / 2)));
        // Looking half down along +z: pitch 45 (the game's pitch grows looking down), and an unturned vessel keeps it.
        double half = Math.sqrt(0.5);
        assertEquals("Facing kept on the vessel: 0.00 -0.71 0.71 in its own frame (yaw 0.0, pitch 45.0 in it), on the vessel as it lies now"
                + " yaw 0.0, pitch 45.0 in the world.", UplinkRideReadout.facing(new Vec3(0.0, -half, half), new Quaterniond()));
    }

    @Test
    void aFacingOnAVesselNotLoadedOrNoneKeptSaysSo() {
        assertEquals("Facing kept on the vessel: 1.00 0.00 0.00 in its own frame (yaw -90.0, pitch 0.0 in it); the vessel isn't loaded, so the body"
                + " keeps the facing it was last carried with.", UplinkRideReadout.facing(new Vec3(1.0, 0.0, 0.0), null));
        assertEquals("No facing kept on the vessel: the body keeps the facing it had in the world when it was left.",
                UplinkRideReadout.facing(null, new Quaterniond()));
    }

    @Test
    void aBodyLeftOnNoVesselStaysWhereItWasLeft() {
        assertEquals("Left through its own Uplink on no vessel, at 100.0 80.3 -40.0: it stays there.", UplinkRideReadout.line(null, null, LEFT, null, false));
    }
}
