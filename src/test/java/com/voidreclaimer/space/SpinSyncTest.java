package com.voidreclaimer.space;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.network.ShipSpinsPayload;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Gravity sync PR 3 ({@link SpinSync}): which vessels' spins a player is sent, when again, and that they survive the wire. */
class SpinSyncTest {
    private static final UUID A = UUID.fromString("6f1c2a5e-0000-4000-8000-00000000000a");
    private static final UUID B = UUID.fromString("6f1c2a5e-0000-4000-8000-00000000000b");

    private static SpinSync.Spin spin(UUID ship, double rate) {
        return new SpinSync.Spin(ship, new Vec3(0.0, rate, 0.0), new Vec3(4.5, 64.25, -2.0));
    }

    @Test
    void aVesselIsSentFromHalfTheThreshold() {
        assertFalse(SpinSync.turnsEnough(0.12, 0.25, false), "under half the threshold");
        assertTrue(SpinSync.turnsEnough(0.13, 0.25, false), "over half, before it pulls");
        assertFalse(SpinSync.turnsEnough(0.0, 0.0, false), "a still vessel with the threshold at 0");
        assertFalse(SpinSync.turnsEnough(Double.NaN, 0.25, false), "no spin read");
        assertTrue(SpinSync.turnsEnough(0.11, 0.25, true), "one already sent is kept down to four tenths");
        assertFalse(SpinSync.turnsEnough(0.09, 0.25, true), "and no further");
    }

    @Test
    void aVesselAlreadySentIsKeptAcrossTheEdge() {
        assertTrue(SpinSync.sends(true, false, 0.6, 0.25), "near and turning");
        assertFalse(SpinSync.sends(false, false, 0.6, 0.25), "past the edge and never sent");
        assertTrue(SpinSync.sends(false, true, 0.6, 0.25), "past the edge, sent last time: kept within the band");
        assertFalse(SpinSync.sends(true, false, 0.11, 0.25), "near, slower than half, not sent before");
        assertTrue(SpinSync.sends(true, true, 0.11, 0.25), "near, slower than half, sent before: kept");
    }

    @Test
    void aSpinIsSentAgainOnlyWhenItHasMovedEnough() {
        assertFalse(SpinSync.differs(spin(A, 1.0), spin(A, 1.004)), "under half a percent");
        assertTrue(SpinSync.differs(spin(A, 1.0), spin(A, 1.006)), "over half a percent");
        assertFalse(SpinSync.differs(spin(A, 0.13), spin(A, 0.1315)), "a slow one, under the least change");
        assertTrue(SpinSync.differs(spin(A, 0.13), spin(A, 0.133)), "a slow one, over the least change");
        assertTrue(SpinSync.differs(spin(A, 1.0), new SpinSync.Spin(A, new Vec3(0.0, 1.0, 0.0), new Vec3(4.5, 64.25, -1.95))), "its centre moved");
        assertTrue(SpinSync.differs(spin(A, 1.0), new SpinSync.Spin(A, new Vec3(0.0, 0.0, 1.0), new Vec3(4.5, 64.25, -2.0))), "the same rate about another axis");
    }

    @Test
    void aPlayerIsSentTheSpinsWhenTheyChange() {
        Map<UUID, SpinSync.Spin> one = Map.of(A, spin(A, 1.0));
        assertTrue(SpinSync.needsSending(null, null, "space", Map.of()), "a player never sent any is sent an empty list, to go by the server's");
        assertFalse(SpinSync.needsSending("space", Map.of(), "space", Map.of()), "still none");
        assertTrue(SpinSync.needsSending("space", Map.of(), "space", one), "one starts turning");
        assertFalse(SpinSync.needsSending("space", one, "space", Map.of(A, spin(A, 1.001))), "the same, nearly");
        assertTrue(SpinSync.needsSending("space", one, "space", Map.of(A, spin(A, 1.1))), "it turns faster");
        assertTrue(SpinSync.needsSending("space", one, "space", Map.of(B, spin(B, 1.0))), "another vessel");
        assertTrue(SpinSync.needsSending("space", one, "earth", one), "another dimension");
    }

    @Test
    void theSpinsSurviveTheWire() {
        var payload = new ShipSpinsPayload(List.of(spin(A, 0.6), new SpinSync.Spin(B, new Vec3(-0.3, 0.1, 2.5), new Vec3(1.5e7 + 0.5, 64.5, 2.5))));
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        ShipSpinsPayload.STREAM_CODEC.encode(buf, payload);
        assertEquals(payload, ShipSpinsPayload.STREAM_CODEC.decode(buf));
        assertEquals(0, buf.readableBytes(), "bytes left over");
    }
}
