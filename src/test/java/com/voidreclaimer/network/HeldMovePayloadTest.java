package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A held player's move reaches the server as its client sent it, for every up. */
class HeldMovePayloadTest {
    @Test
    void aMoveComesBackWhole() {
        for (Direction up : Direction.values()) {
            HeldMovePayload sent = new HeldMovePayload(UUID.fromString("0a89fb70-437e-45d2-a200-39a999f09ad9"), up,
                    new Vec3(20_481_032.125, 2.0, 20_481_036.75), new Vec3(0.2158, -0.0784, -0.01));
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
            HeldMovePayload.STREAM_CODEC.encode(buf, sent);
            assertEquals(sent, HeldMovePayload.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        }
    }

    @Test
    void aMoveCarriesTheUpItsBoxTurnedTo() {
        HeldMovePayload sent = new HeldMovePayload(UUID.fromString("0a89fb70-437e-45d2-a200-39a999f09ad9"), Direction.UP,
                new Vec3(20_481_032.125, 2.0, 20_481_036.75), Vec3.ZERO, new Vec3(0.0, Math.cos(0.3), Math.sin(0.3)));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        HeldMovePayload.STREAM_CODEC.encode(buf, sent);
        HeldMovePayload got = HeldMovePayload.STREAM_CODEC.decode(buf);
        assertEquals(sent.sweptUp(), got.sweptUp());
        assertEquals(sent, got);
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void aMoveOnADeckCarriesTheDeckItsFeetAreIn() {
        // A player held to the world's blocks on a ship's deck: its feet in the deck's coordinates (n1129b-held-deck-coords).
        UUID deck = UUID.fromString("5d1c3e0a-7f26-4b8e-9a51-2c4e8b7f9d30");
        HeldMovePayload sent = new HeldMovePayload(new UUID(0L, 0L), Direction.UP, new Vec3(1.5, 0.5, -2.25), new Vec3(0.1, 0.0, 0.0), null, deck);
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        HeldMovePayload.STREAM_CODEC.encode(buf, sent);
        HeldMovePayload got = HeldMovePayload.STREAM_CODEC.decode(buf);
        assertEquals(deck, got.deck());
        assertEquals(sent, got);
        assertEquals(0, buf.readableBytes());
        org.junit.jupiter.api.Assertions.assertNull(new HeldMovePayload(deck, Direction.UP, Vec3.ZERO, Vec3.ZERO).deck(), "a move with no deck says none");
    }
}
