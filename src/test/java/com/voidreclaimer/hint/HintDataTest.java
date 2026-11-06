package com.voidreclaimer.hint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The hints a player has seen, as saved and synced (docs/design/ui.md, "Hints"). Ids only, so this runs in {@code fastTest}. */
class HintDataTest {
    private static final ResourceLocation FLIGHT = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "flight");
    private static final ResourceLocation GONE = ResourceLocation.fromNamespaceAndPath("some_pack", "gone");

    private static HintData read(String json) {
        return HintData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void aBareIdIsOursAndAnIdNoHintHasIsKept() {
        HintData data = read("{\"seen\": [\"flight\", \"some_pack:gone\"]}");
        assertEquals(List.of(FLIGHT, GONE), List.copyOf(data.seen()), "a bare id is ours; an id no hint has any more is kept, in order");
        assertEquals(data, read(HintData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow().toString()), "the save reads back");
    }

    @Test
    void anOldSaveWithoutHintsReadsAsNoneSeen() {
        assertEquals(HintData.EMPTY, read("{}"));
    }

    @Test
    void theSyncedCopyMatches() {
        HintData data = HintData.EMPTY.with(FLIGHT).with(GONE);
        HintData synced = HintData.STREAM_CODEC.decode(encoded(data));
        assertEquals(data, synced);
        assertEquals(List.of(FLIGHT, GONE), List.copyOf(synced.seen()), "order is kept");
    }

    @Test
    void seeingAndForgetting() {
        HintData seen = HintData.EMPTY.with(FLIGHT);
        assertTrue(seen.has(FLIGHT));
        assertFalse(HintData.EMPTY.has(FLIGHT), "with makes a new copy");
        assertSame(seen, seen.with(FLIGHT), "seeing twice changes nothing");
        assertEquals(HintData.EMPTY, seen.without(FLIGHT));
        assertEquals(seen, seen.without(GONE), "forgetting one never seen changes nothing");
        assertEquals(Set.of(FLIGHT), seen.seen());
    }

    private static ByteBuf encoded(HintData data) {
        ByteBuf buf = Unpooled.buffer();
        HintData.STREAM_CODEC.encode(buf, data);
        return buf;
    }
}
