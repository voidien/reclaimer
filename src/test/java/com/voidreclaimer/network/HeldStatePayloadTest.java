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
    void aWordTheServerPlacedComesBackMarkedAndNoOtherDoes() {
        HeldStatePayload sent = HeldStatePayload.held(9, UUID.fromString("c74ed503-57ff-432c-921b-8b5d283e9a22"), Direction.UP, 0.08,
                new Vec3(1.5, 1.0, -2.5), new Vec3(0.0, 0.0, 0.76), true, new Vec3(0, 1, 0), true, false, -12.5f);
        org.junit.jupiter.api.Assertions.assertFalse(sent.placed(), "a hold word is the server's placing only when marked");
        org.junit.jupiter.api.Assertions.assertFalse(roundTrip(sent).placed(), "an unmarked word read as placed by the server");
        HeldStatePayload placed = sent.placedByServer();
        assertEquals(placed, roundTrip(placed));
        org.junit.jupiter.api.Assertions.assertTrue(roundTrip(placed).placed(), "the server's mark was lost on the way");
        assertEquals(sent.feet(), roundTrip(placed).feet(), "a placed word's feet, to the bit");
        assertEquals(sent.velocity(), roundTrip(placed).velocity(), "a placed word's speed, to the bit");
        assertEquals(placed.onlyMark(), roundTrip(placed.onlyMark()), "marked both ways");
        HeldStatePayload small = HeldStatePayload.held(9, UUID.fromString("c74ed503-57ff-432c-921b-8b5d283e9a22"), Direction.DOWN, 0.08, Vec3.ZERO,
                Vec3.ZERO, false, new Vec3(0, -1, 0), false, true, Float.NaN).placedByServer();
        assertEquals(small, roundTrip(small), "a body of one box, placed");
    }

    @Test
    void aLetGoComesBackAsALetGo() {
        assertEquals(HeldStatePayload.letGo(7, true), roundTrip(HeldStatePayload.letGo(7, true)));
        assertEquals(HeldStatePayload.letGo(7, false), roundTrip(HeldStatePayload.letGo(7, false)));
    }

    @Test
    void aCrossingsTurnStartComesBackWholeAndOnlyWhereItWasPut() {
        UUID ship = UUID.fromString("c74ed503-57ff-432c-921b-8b5d283e9a22");
        HeldStatePayload word = HeldStatePayload.held(11, ship, Direction.NORTH, 0.08, new Vec3(1.5, 2.0, -3.25), new Vec3(0.0, -0.1, 0.02), true,
                new Vec3(0.0, 0.0, -1.0), true, false, Float.NaN);
        org.junit.jupiter.api.Assertions.assertNull(roundTrip(word).lookFrom(), "a word nobody gave a turn's start read with one");
        org.joml.Quaterniond from = new org.joml.Quaterniond().rotateY(Math.toRadians(35)).rotateX(Math.toRadians(-20)).rotateZ(0.3);
        HeldStatePayload told = word.onlyMark().withLookFrom(from);
        assertEquals(told, roundTrip(told));
        assertEquals(from, roundTrip(told).lookFrom(), "the turn's start, to the bit");
        org.junit.jupiter.api.Assertions.assertTrue(roundTrip(told).markOnly(), "the look's word changes nothing else");
        // With every other mark and a big body's yaw beside it.
        HeldStatePayload big = HeldStatePayload.held(3, ship, Direction.UP, 0.04, Vec3.ZERO, Vec3.ZERO, false, new Vec3(0, 1, 0), false, true, 42.5f)
                .placedByServer().withLookFrom(new org.joml.Quaterniond());
        assertEquals(big, roundTrip(big));
        assertEquals(42.5f, roundTrip(big).yaw());
        assertEquals(from, word.withLookFrom(from).onlyMark().lookFrom(), "a mark-only copy keeps the turn's start");
        assertEquals(from, word.withLookFrom(from).placedByServer().lookFrom(), "a placed copy keeps the turn's start");
        org.joml.Quaterniond changed = new org.joml.Quaterniond(from);
        HeldStatePayload copied = word.withLookFrom(changed);
        changed.rotateX(1.0);
        assertEquals(from, copied.lookFrom(), "the word keeps its own copy");
        org.junit.jupiter.api.Assertions.assertNull(roundTrip(HeldStatePayload.letGo(7, true)).lookFrom());
    }
}
