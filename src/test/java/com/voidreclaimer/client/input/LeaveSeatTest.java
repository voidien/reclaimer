package com.voidreclaimer.client.input;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Leave Seat holds vanilla's sneak at the Helm long enough for the server to hear it, then lets it go (docs/design/ui.md, "Keys"). */
class LeaveSeatTest {
    @Test
    void aPressHoldsTheSneak() {
        assertEquals(ClientPilotController.LEAVE_TICKS, ClientPilotController.leaving(0, true));
        assertEquals(ClientPilotController.LEAVE_TICKS, ClientPilotController.leaving(3, true), "a second press starts it again");
    }

    @Test
    void theHoldRunsOutOneTickAtATime() {
        int left = ClientPilotController.leaving(0, true);
        int ticks = 0;
        while (left > 0) {
            left = ClientPilotController.leaving(left, false);
            ticks++;
        }
        assertEquals(ClientPilotController.LEAVE_TICKS, ticks, "the sneak is held for LEAVE_TICKS ticks, the press's own included");
        assertEquals(0, ClientPilotController.leaving(0, false), "no press, no sneak");
    }
}
