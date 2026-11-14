package com.voidreclaimer.blackhole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.voidreclaimer.api.blackhole.BlackHoleKind;
import org.junit.jupiter.api.Test;

/** A black hole kind's file: what a bare one means, and bands that don't go out in order are refused. */
class BlackHoleKindCodecTest {
    private static com.mojang.serialization.DataResult<BlackHoleKind> read(String json) {
        return BlackHoleKind.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void aBareKindHasTheUsualPullAndBands() {
        assertEquals(BlackHoleKind.of(12.0, 1), read("{\"radius\": 12}").getOrThrow());
        assertEquals(new BlackHoleKind(12.0, 1, 1.0, 2.0, 10.0, 20.0), read("{\"radius\": 12}").getOrThrow());
    }

    @Test
    void bandsOutOfOrderAreRefused() {
        assertTrue(read("{\"radius\": 8, \"inner_band\": 10, \"working_band\": 10}").error().isPresent());
        assertTrue(read("{\"radius\": 8, \"working_band\": 30}").error().isPresent());
        assertTrue(read("{\"radius\": 8, \"working_band\": 30, \"reach\": 30}").result().isPresent());
    }

    @Test
    void theShippedKindsGrowInSizeAndRarity() {
        BlackHoleKind small = BuiltinBlackHoles.ALL.get(BuiltinBlackHoles.SMALL);
        BlackHoleKind medium = BuiltinBlackHoles.ALL.get(BuiltinBlackHoles.MEDIUM);
        BlackHoleKind large = BuiltinBlackHoles.ALL.get(BuiltinBlackHoles.LARGE);
        assertTrue(small.radius() < medium.radius() && medium.radius() < large.radius());
        assertTrue(small.weight() > medium.weight() && medium.weight() > large.weight() && large.weight() > 0);
        // The owner's weights of 2026-11-13 (Running page row n1113z-bh-weights): more medium ones.
        assertEquals(java.util.List.of(55, 35, 10), java.util.List.of(small.weight(), medium.weight(), large.weight()));
    }
}
