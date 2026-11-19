package com.voidreclaimer.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.voidreclaimer.space.GravityMode;
import com.voidreclaimer.space.GravitySync;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** {@link GravityFieldsPayload}: the server's fields near a player survive the wire, a vessel's and a box's parts with them (i084). */
class GravityFieldsPayloadTest {
    private static GravityFieldsPayload roundTrip(GravityFieldsPayload payload) {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        GravityFieldsPayload.STREAM_CODEC.encode(buf, payload);
        GravityFieldsPayload back = GravityFieldsPayload.STREAM_CODEC.decode(buf);
        assertEquals(0, buf.readableBytes(), "bytes left over");
        return back;
    }

    @Test
    void theFieldsSurviveTheWire() {
        var world = new GravitySync.Sent(GravityMode.POINT, Optional.empty(), new Vec3(12.5, 80.5, -3.5), Direction.UP, 8.0, 0.08, Optional.empty());
        var aboard = new GravitySync.Sent(GravityMode.PLANE, Optional.of(UUID.randomUUID()), new Vec3(1.5e7 + 0.5, 64.5, 2.5), Direction.WEST, 41.2, -0.04,
                Optional.of(new Vec3(16, 6, 24)));
        var far = new GravitySync.Far(aboard.ship().orElseThrow(), new Vec3(1.5e7 + 0.25, 90.0, -40.75), 0.1, -0.2, 0.3, 0.927, new Vec3(8.5, 64.5, 2.5),
                new Vec3(1, 1, 1));
        assertEquals(new GravityFieldsPayload(List.of(world, aboard), List.of(far)), roundTrip(new GravityFieldsPayload(List.of(world, aboard), List.of(far))),
                "a far vessel's place with its field");
        assertEquals(new GravityFieldsPayload(List.of(world, aboard), List.of()), roundTrip(new GravityFieldsPayload(List.of(world, aboard), List.of())));
        assertEquals(new GravityFieldsPayload(List.of(), List.of()), roundTrip(new GravityFieldsPayload(List.of(), List.of())), "none near");
    }
}
