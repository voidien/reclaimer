package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A held body's frame reaches the client as the server had it, and a let-go carries only the entity. */
class HeldStatePayloadTest {
    private static HeldStatePayload roundTrip(HeldStatePayload payload) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        HeldStatePayload.STREAM_CODEC.encode(buf, payload);
        HeldStatePayload read = HeldStatePayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over after reading " + payload);
        return read;
    }

    @Test
    void aHoldComesBackWhole() {
        for (Direction up : Direction.values()) {
            HeldStatePayload sent = HeldStatePayload.held(42, UUID.fromString("c74ed503-57ff-432c-921b-8b5d283e9a22"), up, 0.0625,
                    new Vec3(20_481_032.5, 2.0, 20_481_036.25), new Vec3(0.01, -0.08, 0.3), up.ordinal() % 2 == 0,
                    new Vec3(up.getStepX() + 0.25, up.getStepY() - 0.5, up.getStepZ() + 0.125).normalize(), up.ordinal() % 3 == 0, up.ordinal() % 3 == 1);
            assertEquals(sent, roundTrip(sent));
            assertEquals(sent.onlyMark(), roundTrip(sent.onlyMark()), "a word that only changes what holds it");
            org.junit.jupiter.api.Assertions.assertNotEquals(sent, roundTrip(sent.onlyMark()), "a mark-only word read as a whole one");
            assertEquals(sent.exactUp(), roundTrip(sent).exactUp(), "a point field's up, to the bit");
        }
    }

    @Test
    void aLetGoComesBackAsALetGo() {
        assertEquals(HeldStatePayload.letGo(7, true), roundTrip(HeldStatePayload.letGo(7, true)));
        assertEquals(HeldStatePayload.letGo(7, false), roundTrip(HeldStatePayload.letGo(7, false)));
    }
}
