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
    void aHintKeepsTheTimeItWasSeenAt() {
        HintData data = HintData.EMPTY.with(FLIGHT, 400L);
        assertEquals(400L, data.time(FLIGHT));
        assertSame(data, data.with(FLIGHT, 900L), "seen again later: its first time stands");
        assertEquals(HintData.UNKNOWN, data.time(GONE), "never seen");
        HintData both = data.with(GONE, 900L);
        assertEquals(900L, both.time(GONE));
        assertEquals(HintData.UNKNOWN, both.without(FLIGHT).time(FLIGHT), "forgotten, its time goes too");
        assertEquals(HintData.UNKNOWN, both.without(FLIGHT).with(FLIGHT).time(FLIGHT), "and does not come back with the id");
        assertEquals(900L, both.without(FLIGHT).time(GONE));
    }

    @Test
    void theTimesAreSavedBesideTheOldListAndAnOldSaveHasNone() {
        HintData old = read("{\"seen\": [\"flight\", \"some_pack:gone\"]}");
        assertEquals(HintData.UNKNOWN, old.time(FLIGHT), "a save from before times were kept");
        String untimed = HintData.CODEC.encodeStart(JsonOps.INSTANCE, old).getOrThrow().toString();
        assertFalse(untimed.contains("times"), "a log with no times saves as it always did: " + untimed);
        HintData timed = old.with(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "helm"), 123_456_789_012L);
        String saved = HintData.CODEC.encodeStart(JsonOps.INSTANCE, timed).getOrThrow().toString();
        assertTrue(saved.contains("\"seen\":[\"void_reclaimer:flight\",\"some_pack:gone\",\"void_reclaimer:helm\"]"), "the old list is unchanged: " + saved);
        assertEquals(timed, read(saved), "the times read back");
        assertEquals(123_456_789_012L, read(saved).time(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "helm")));
        assertEquals(HintData.UNKNOWN, read(saved).time(FLIGHT), "the old ones stay unknown");
        HintData shortList = read("{\"seen\": [\"flight\", \"some_pack:gone\"], \"times\": [70]}");
        assertEquals(70L, shortList.time(FLIGHT));
        assertEquals(HintData.UNKNOWN, shortList.time(GONE), "a time list shorter than the ids leaves the rest unknown");
        assertEquals(HintData.UNKNOWN, read("{\"seen\": [\"flight\"], \"times\": [-5, 9]}").time(FLIGHT), "a time before the world began is unknown");
        assertEquals(timed, HintData.STREAM_CODEC.decode(encoded(timed)), "the synced copy carries the times");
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

    @Test
    void anEntryThatCannotBeReadCostsOnlyItselfAndTheOthersKeepTheirTimes() {
        HintData badId = read("{\"seen\": [\"flight\", \"Not An Id!\", \"some_pack:gone\"], \"times\": [10, 20, 30]}");
        assertEquals(List.of(FLIGHT, GONE), List.copyOf(badId.seen()), "the good ids stay, in order");
        assertEquals(10L, badId.time(FLIGHT));
        assertEquals(30L, badId.time(GONE), "an id after the bad one keeps its own time, not the bad one's");
        HintData badTime = read("{\"seen\": [\"flight\", \"some_pack:gone\"], \"times\": [\"soon\", 30]}");
        assertEquals(List.of(FLIGHT, GONE), List.copyOf(badTime.seen()), "a time that cannot be read costs no hint");
        assertEquals(HintData.UNKNOWN, badTime.time(FLIGHT), "its hint's time is unknown");
        assertEquals(30L, badTime.time(GONE));
        assertEquals("{\"seen\":[\"void_reclaimer:flight\",\"some_pack:gone\"],\"times\":[10,30]}",
                HintData.CODEC.encodeStart(JsonOps.INSTANCE, badId).getOrThrow().toString(), "saved as the two plain lists always were");
    }
}
