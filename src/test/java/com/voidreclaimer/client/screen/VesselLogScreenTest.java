package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.EditVesselPayload;
import com.voidreclaimer.network.VesselCallsPayload;
import com.voidreclaimer.network.VesselLogPayload;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/** A vessel's log screen: what it sends for a name typed, that it fits the smallest window, and that its payloads are read as they were written. */
class VesselLogScreenTest {
    @Test
    void onlyAnotherNameIsSent() {
        assertEquals(Optional.empty(), VesselLogScreen.renamed("Heron", "Heron"));
        assertEquals(Optional.empty(), VesselLogScreen.renamed("Heron", " Heron "));
        assertEquals(Optional.of("Wren"), VesselLogScreen.renamed("Heron", "Wren"));
        assertEquals(Optional.of(""), VesselLogScreen.renamed("Heron", "  "), "an empty box takes the name away");
    }

    @Test
    void itFitsTheSmallestWindow() {
        assertTrue(VesselLogScreen.WIDTH <= 320 - 8 && VesselLogScreen.HEIGHT <= 240 - 8);
        assertTrue(VesselLogScreen.ROWS_Y + 4 * 11 + 6 < VesselLogScreen.BUTTONS_Y, "the rows end above the buttons");
    }

    @Test
    void itsPayloadsAreReadAsWritten() {
        var log = new VesselLogPayload(new BlockPos(1, 2, 3), "Heron", false, new VesselLogPayload.Log(412, 9, 12.5, 3, 4));
        var buffer = Unpooled.buffer();
        VesselLogPayload.STREAM_CODEC.encode(buffer, log);
        assertEquals(log, VesselLogPayload.STREAM_CODEC.decode(buffer));
        var edit = new EditVesselPayload(new BlockPos(1, 2, 3), Optional.empty(), Optional.of(true));
        EditVesselPayload.STREAM_CODEC.encode(buffer, edit);
        assertEquals(edit, EditVesselPayload.STREAM_CODEC.decode(buffer));
        var calls = new VesselCallsPayload(Map.of(new UUID(1, 2), "Heron", new UUID(3, 4), "Wren"));
        VesselCallsPayload.STREAM_CODEC.encode(buffer, calls);
        assertEquals(calls, VesselCallsPayload.STREAM_CODEC.decode(buffer));
    }
}
