package com.voidreclaimer.debug;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

/** {@code debug hold}'s reply warns for each body it held with no deck of the vessel under it (debug-hold-floorless). */
class HoldReplyTest {
    @Test
    void aBodyHeldOverItsDeckGetsThePlainReply() {
        assertEquals("Held 1 in the nearest ship's frame, up up", HoldReply.text(Direction.UP, false, 1, 0));
        assertEquals("Let go of 2", HoldReply.text(null, false, 2, 0));
    }

    @Test
    void aBodyHeldOverNothingIsWarnedOfItsFall() {
        String reply = HoldReply.text(Direction.UP, false, 2, 1);
        assertTrue(reply.startsWith("Held 2 in the nearest ship's frame, up up; 1 with no deck"), reply);
        assertTrue(reply.contains("within " + HoldReply.DECK_LOOK + " blocks") && reply.contains("fall through"), reply);
        assertTrue(HoldReply.text(Direction.NORTH, true, 1, 1).startsWith("Parked 1 in the nearest ship's frame, up north; 1 with no deck"));
    }
}
