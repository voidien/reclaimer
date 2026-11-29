package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** The black hole near a player reaches its client as the server told it, the held frame's bit with it (black holes Phase 5). */
class BlackHoleNearPayloadTest {
    private static BlackHoleNearPayload roundTrip(BlackHoleNearPayload sent) {
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        BlackHoleNearPayload.STREAM_CODEC.encode(buf, sent);
        BlackHoleNearPayload got = BlackHoleNearPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes());
        return got;
    }

    @Test
    void aBlackHoleComesBackWholeHeldOrNot() {
        BlackHoleNearPayload free = new BlackHoleNearPayload(-24_123.5, 180.25, 51_002.75, 24.0, 62_233.5, 720.0);
        assertFalse(free.frameHeld(), "the six-number form holds a frame");
        assertEquals(free, roundTrip(free));
        BlackHoleNearPayload held = free.withFrameHeld(true);
        assertTrue(held.frameHeld());
        assertEquals(held, roundTrip(held));
        assertTrue(roundTrip(held).frameHeld(), "the held bit was lost on the way");
        assertFalse(held.equals(free), "a frame held is told as the same word, so never sent");
        assertSame(free, free.withFrameHeld(false));
        assertEquals(BlackHoleNearPayload.NONE, roundTrip(BlackHoleNearPayload.NONE));
    }
}
