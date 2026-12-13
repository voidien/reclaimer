package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The speed an orbit catch-up sends a carried player's client reaches it whole, and one that is not a finite speed adds nothing. */
class AddSpeedPayloadTest {
    @Test
    void theSpeedComesBackWhole() {
        AddSpeedPayload sent = AddSpeedPayload.of(new Vec3(0.125, -0.0625, 1.0e-3));
        ByteBuf buf = Unpooled.buffer();
        AddSpeedPayload.STREAM_CODEC.encode(buf, sent);
        AddSpeedPayload read = AddSpeedPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        assertEquals(new Vec3(0.125, -0.0625, 1.0e-3), read.speed());
        assertEquals(java.util.Optional.empty(), read.frame());
    }

    @Test
    void theCarriedVesselAndItsMiddleComeBackWhole() {
        java.util.UUID vessel = java.util.UUID.fromString("0f0e0d0c-0b0a-0908-0706-050403020100");
        // A middle far out, to the last bit: a float would put it a block or more off there.
        Vec3 middle = new Vec3(-10746.482282574976, -651.5074313960221, 29_999_984.123456789);
        ByteBuf buf = Unpooled.buffer();
        AddSpeedPayload.STREAM_CODEC.encode(buf, AddSpeedPayload.of(new Vec3(0.5, 0, 0), java.util.Optional.of(new AddSpeedPayload.Frame(vessel, middle))));
        AddSpeedPayload read = AddSpeedPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        assertEquals(vessel, read.frame().orElseThrow().vessel());
        assertEquals(middle, read.frame().orElseThrow().middle());
        assertEquals(middle, read.frame().orElseThrow().finiteMiddle());
    }

    @Test
    void aMiddleThatIsNotFiniteIsNoMiddle() {
        java.util.UUID vessel = new java.util.UUID(1L, 2L);
        assertEquals(null, new AddSpeedPayload.Frame(vessel, new Vec3(Double.NaN, 0, 0)).finiteMiddle());
        assertEquals(null, new AddSpeedPayload.Frame(vessel, new Vec3(0, Double.POSITIVE_INFINITY, 0)).finiteMiddle());
        assertEquals(null, new AddSpeedPayload.Frame(vessel, new Vec3(0, 0, Double.NEGATIVE_INFINITY)).finiteMiddle());
    }

    @Test
    void aSpeedThatIsNotFiniteAddsNothing() {
        assertEquals(Vec3.ZERO, new AddSpeedPayload(Double.NaN, 0.1, 0.1, java.util.Optional.empty()).speed());
        assertEquals(Vec3.ZERO, new AddSpeedPayload(0.1, Double.POSITIVE_INFINITY, 0.1, java.util.Optional.empty()).speed());
        assertEquals(Vec3.ZERO, new AddSpeedPayload(0.1, 0.1, Double.NEGATIVE_INFINITY, java.util.Optional.empty()).speed());
    }
}
