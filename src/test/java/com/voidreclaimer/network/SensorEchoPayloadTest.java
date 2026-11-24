package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.dust.DustKinds;
import com.voidreclaimer.dust.SensorPulse;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The echo's network form: its heading, its strength and the kind of the cloud it came from (row n1123p-pulse-same-kind, the echo's colour). */
class SensorEchoPayloadTest {
    private static SensorEchoPayload sent(SensorEchoPayload payload) {
        ByteBuf buf = Unpooled.buffer();
        SensorEchoPayload.STREAM_CODEC.encode(buf, payload);
        SensorEchoPayload read = SensorEchoPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        return read;
    }

    @Test
    void anEchoCarriesItsCloudsKind() {
        SensorEchoPayload read = sent(new SensorEchoPayload(new Vec3(0.5, -0.5, 0.25), SensorPulse.Strength.MODERATE, Optional.of(DustKinds.ICE)));
        assertEquals(new Vec3(0.5, -0.5, 0.25), read.direction());
        assertEquals(SensorPulse.Strength.MODERATE, read.strength());
        assertEquals(Optional.of(DustKinds.ICE), read.kind());
    }

    @Test
    void aDatapacksKindIsCarriedAsItIs() {
        ResourceLocation kind = ResourceLocation.fromNamespaceAndPath("void_reclaimer_test", "rare");
        assertEquals(Optional.of(kind), sent(new SensorEchoPayload(new Vec3(1, 0, 0), SensorPulse.Strength.FAINT, Optional.of(kind))).kind());
    }

    @Test
    void anEchoOfNothingCarriesNoKind() {
        SensorEchoPayload read = sent(new SensorEchoPayload(Vec3.ZERO, SensorPulse.Strength.NONE, Optional.empty()));
        assertEquals(SensorPulse.Strength.NONE, read.strength());
        assertEquals(Optional.empty(), read.kind());
    }
}
