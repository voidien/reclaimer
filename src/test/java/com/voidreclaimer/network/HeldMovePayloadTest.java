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
}
