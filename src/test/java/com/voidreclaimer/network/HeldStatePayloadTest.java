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
                    new Vec3(up.getStepX() + 0.25, up.getStepY() - 0.5, up.getStepZ() + 0.125).normalize(), up.ordinal() % 3 == 0, up.ordinal() % 3 == 1,
                    up.ordinal() % 2 == 0 ? Float.NaN : -137.5f + up.ordinal());
            assertEquals(sent, roundTrip(sent));
            assertEquals(Float.floatToIntBits(sent.yaw()), Float.floatToIntBits(roundTrip(sent).yaw()), "a big body's yaw, or none");
            assertEquals(Float.floatToIntBits(sent.yaw()), Float.floatToIntBits(roundTrip(sent.onlyMark()).yaw()), "a mark-only word keeps it");
            assertEquals(sent.onlyMark(), roundTrip(sent.onlyMark()), "a word that only changes what holds it");
            org.junit.jupiter.api.Assertions.assertNotEquals(sent, roundTrip(sent.onlyMark()), "a mark-only word read as a whole one");
            assertEquals(sent.exactUp(), roundTrip(sent).exactUp(), "a point field's up, to the bit");
        }
    }

    @Test
    void aYawOfZeroIsStillABigBodys() {
        HeldStatePayload sent = HeldStatePayload.held(3, UUID.fromString("c74ed503-57ff-432c-921b-8b5d283e9a22"), Direction.UP, 0.08, Vec3.ZERO,
                Vec3.ZERO, true, new Vec3(0, 1, 0), false, false, 0.0f);
        assertEquals(0.0f, roundTrip(sent).yaw());
        HeldStatePayload small = HeldStatePayload.held(3, UUID.fromString("c74ed503-57ff-432c-921b-8b5d283e9a22"), Direction.UP, 0.08, Vec3.ZERO,
                Vec3.ZERO, true, new Vec3(0, 1, 0), false, false, Float.NaN);
        org.junit.jupiter.api.Assertions.assertTrue(Float.isNaN(roundTrip(small).yaw()), "a body of one box has none");
    }

    @Test
    void aLetGoComesBackAsALetGo() {
        assertEquals(HeldStatePayload.letGo(7, true), roundTrip(HeldStatePayload.letGo(7, true)));
        assertEquals(HeldStatePayload.letGo(7, false), roundTrip(HeldStatePayload.letGo(7, false)));
    }

    @Test
    void aHoldOnADeckCarriesTheDeckItsFeetAreIn() {
        UUID deck = UUID.fromString("5d1c3e0a-7f26-4b8e-9a51-2c4e8b7f9d30");
        for (float yaw : new float[] {Float.NaN, 42.5f}) {
            HeldStatePayload sent = HeldStatePayload.held(9, new UUID(0L, 0L), Direction.UP, 0.08, new Vec3(1.5, 0.0, -2.25), new Vec3(0.0, -0.08, 0.0),
                    true, new Vec3(0, 1, 0), false, false, yaw, deck);
            assertEquals(sent, roundTrip(sent), "a whole word, yaw " + yaw);
            assertEquals(deck, roundTrip(sent).deck());
            assertEquals(sent.onlyMark(), roundTrip(sent.onlyMark()), "a mark-only word keeps it");
        }
        org.junit.jupiter.api.Assertions.assertNull(roundTrip(HeldStatePayload.held(9, deck, Direction.UP, 0.08, Vec3.ZERO, Vec3.ZERO, true,
                new Vec3(0, 1, 0), false, false, Float.NaN)).deck(), "a word with no deck says none");
    }
}
