package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@code link status}'s seat lines: standing or lost as the link holds it, the charge up to the loss, and where the seat is. */
class SeatLinkReadoutTest {
    private static final UUID SEAT = UUID.fromString("1a2b3c4d-0000-0000-0000-000000000000");
    private static final Vec3 BODY = new Vec3(10.5, 64, -2.5);

    @Test
    void aStandingSeatChargesToNowAndIsFoundByTheBody() {
        assertEquals(List.of("Linked from Uplink Seat 1a2b3c4d, which stands: it has charged the main body for 12.0 s so far, 0.50 energy"
                        + " a second (6.00 at most, as far as its store holds); its Ion Shield Upgrade is on",
                        "  The seat is at 10 63 -3, by the main body at 10.5 64.0 -2.5"),
                SeatLinkReadout.lines(SEAT, 100, 0, 340, 0.5, true, BODY, true, new BlockPos(10, 63, -3)));
    }

    @Test
    void aLostSeatChargedOnlyToItsLoss() {
        assertEquals(List.of("Linked from Uplink Seat 1a2b3c4d, lost 3.0 s ago: it charged the main body for 9.0 s, 1.00 energy a second"
                        + " (9.00 at most, as far as its store holds), and charges it no more",
                        "  No seat with its id is within 3 blocks of the main body at 10.5 64.0 -2.5 (a ship may have taken it along: a seat"
                                + " found again says so within a second)"),
                SeatLinkReadout.lines(SEAT, 100, 280, 340, 1.0, true, BODY, true, null));
    }

    @Test
    void aLossStillToComeCountsAsStandingAndAnUnloadedChunkIsSaid() {
        assertEquals(List.of("Linked from Uplink Seat 1a2b3c4d, which stands: it has charged the main body for 2.0 s so far, 0.50 energy"
                        + " a second (1.00 at most, as far as its store holds)",
                        "  The main body's chunk, at 10.5 64.0 -2.5, is not loaded: the seat isn't looked for"),
                SeatLinkReadout.lines(SEAT, 100, 500, 140, 0.5, false, BODY, false, null));
    }
}
