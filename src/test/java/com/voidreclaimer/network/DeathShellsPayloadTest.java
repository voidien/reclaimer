package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.link.ShellRow;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** {@link DeathShellsPayload}: the shells, whether the death left nothing behind (n1118g-bh-death-line) and the stacks of the wreck and of the new body (n1123e-death-trips) survive the wire. */
class DeathShellsPayloadTest {
    private static DeathShellsPayload roundTrip(DeathShellsPayload payload) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        DeathShellsPayload.STREAM_CODEC.encode(buf, payload);
        DeathShellsPayload back = DeathShellsPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        return back;
    }

    @Test
    void theShellsAndWhetherNothingCameBackSurviveTheWire() {
        ShellRow row = new ShellRow(UUID.randomUUID(), 2, "void_reclaimer:deep_space", 140.5, ShellRow.READY, 0.8f, false, 1f);
        assertEquals(new DeathShellsPayload(List.of(row), false, 42, 18), roundTrip(new DeathShellsPayload(List.of(row), false, 42, 18)));
        assertEquals(new DeathShellsPayload(List.of(), true, 0, 18), roundTrip(new DeathShellsPayload(List.of(), true, 0, 18)), "a black hole death");
        assertEquals(new DeathShellsPayload(List.of(row), true, 0, 300), roundTrip(new DeathShellsPayload(List.of(row), true, 0, 300)));
    }
}
