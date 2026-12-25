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
    void theCarriedVesselItsMiddleAndTheHullsSpeedComeBackWhole() {
        java.util.UUID vessel = java.util.UUID.fromString("0f0e0d0c-0b0a-0908-0706-050403020100");
        // A middle far out, to the last bit: a float would put it a block or more off there.
        Vec3 middle = new Vec3(-10746.482282574976, -651.5074313960221, 29_999_984.123456789);
        // The hull's speed to the last bit too: the client's coast goes on it for three seconds (rejoin-drift-cause).
        Vec3 hull = new Vec3(0.5772803184461594, -2.0E-4, -0.523040557861328);
        ByteBuf buf = Unpooled.buffer();
        AddSpeedPayload.STREAM_CODEC.encode(buf, AddSpeedPayload.of(new Vec3(0.5, 0, 0), java.util.Optional.of(new AddSpeedPayload.Frame(vessel, middle, hull))));
        AddSpeedPayload read = AddSpeedPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        assertEquals(vessel, read.frame().orElseThrow().vessel());
        assertEquals(middle, read.frame().orElseThrow().middle());
        assertEquals(middle, read.frame().orElseThrow().finiteMiddle());
        assertEquals(hull, read.frame().orElseThrow().hull());
        assertEquals(hull, read.frame().orElseThrow().finiteHull());
    }

    @Test
    void aMiddleOrHullSpeedThatIsNotFiniteIsNone() {
        java.util.UUID vessel = new java.util.UUID(1L, 2L);
        assertEquals(null, new AddSpeedPayload.Frame(vessel, new Vec3(Double.NaN, 0, 0), Vec3.ZERO).finiteMiddle());
        assertEquals(null, new AddSpeedPayload.Frame(vessel, new Vec3(0, Double.POSITIVE_INFINITY, 0), Vec3.ZERO).finiteMiddle());
        assertEquals(null, new AddSpeedPayload.Frame(vessel, new Vec3(0, 0, Double.NEGATIVE_INFINITY), Vec3.ZERO).finiteMiddle());
        assertEquals(null, new AddSpeedPayload.Frame(vessel, Vec3.ZERO, new Vec3(Double.NaN, 0, 0)).finiteHull());
        assertEquals(null, new AddSpeedPayload.Frame(vessel, Vec3.ZERO, new Vec3(0, 0, Double.POSITIVE_INFINITY)).finiteHull());
        assertEquals(Vec3.ZERO, new AddSpeedPayload.Frame(vessel, new Vec3(Double.NaN, 0, 0), Vec3.ZERO).finiteHull());
    }

    @Test
    void aSpeedThatIsNotFiniteAddsNothing() {
        assertEquals(Vec3.ZERO, new AddSpeedPayload(Double.NaN, 0.1, 0.1, java.util.Optional.empty()).speed());
        assertEquals(Vec3.ZERO, new AddSpeedPayload(0.1, Double.POSITIVE_INFINITY, 0.1, java.util.Optional.empty()).speed());
        assertEquals(Vec3.ZERO, new AddSpeedPayload(0.1, 0.1, Double.NEGATIVE_INFINITY, java.util.Optional.empty()).speed());
    }

    /** A frame alone gives no speed and does not coast, and arrives so; a catch-up's coasts. */
    @Test
    void aFrameAloneArrivesWithNoCoast() {
        java.util.UUID vessel = new java.util.UUID(3L, 4L);
        for (boolean alone : new boolean[] {true, false}) {
            AddSpeedPayload.Frame frame = alone ? AddSpeedPayload.Frame.alone(vessel) : new AddSpeedPayload.Frame(vessel, Vec3.ZERO, Vec3.ZERO);
            var buf = Unpooled.buffer();
            AddSpeedPayload.STREAM_CODEC.encode(buf, AddSpeedPayload.of(Vec3.ZERO, java.util.Optional.of(frame)));
            AddSpeedPayload read = AddSpeedPayload.STREAM_CODEC.decode(buf);
            assertEquals(vessel, read.frame().orElseThrow().vessel());
            assertEquals(!alone, read.frame().orElseThrow().coasts());
            assertEquals(Vec3.ZERO, read.speed());
        }
    }
}
