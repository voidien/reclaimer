package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.flight.GForceTrack;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** What the HUD is told of a body's G-force reaches the client with each number in its place, rounded as the HUD shows it. */
class GForceStatePayloadTest {
    @Test
    void theFourNumbersComeBackInTheirPlaces() {
        GForceStatePayload sent = new GForceStatePayload(6.2f, 3.4f, 10f, 30f);
        ByteBuf buf = Unpooled.buffer();
        GForceStatePayload.STREAM_CODEC.encode(buf, sent);
        GForceStatePayload read = GForceStatePayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        assertEquals(sent, read);
    }

    @Test
    void aTrackIsToldRoundedWithTheLimitsItIsGiven() {
        GForceTrack track = new GForceTrack();
        track.hear(2.04);
        track.step(null, Vec3.ZERO, 0.5, 0.5);
        GForceStatePayload state = GForceStatePayload.of(track, 12.5, 40.0);
        assertEquals(2.0f, state.reading());
        assertEquals(1.0f, state.load(), "half of the way to 2.04, to a tenth");
        assertEquals(12.5f, state.heldLimit());
        assertEquals(40f, state.instantLimit());
    }
}
