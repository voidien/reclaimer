package com.voidreclaimer.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** {@link ModCodecs#keepingUnread}: entries that can't be read are kept as saved and written back after the rest. */
class KeepingUnreadTest {
    private static final Codec<ModCodecs.Kept<Integer>> CODEC = ModCodecs.keepingUnread(Codec.INT, "a number");

    @Test
    void anEntryThatCantBeReadIsKeptAndWrittenBackAfterTheRest() {
        JsonElement saved = JsonParser.parseString("[1, \"gone\", 2, {\"id\": \"gone_mod:part\"}]");
        ModCodecs.Kept<Integer> kept = CODEC.parse(JsonOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(1, 2), kept.read());
        assertEquals(2, kept.unread().size());
        assertEquals(StringTag.valueOf("gone"), kept.unread().get(0));

        JsonElement again = CODEC.encodeStart(JsonOps.INSTANCE, kept).getOrThrow();
        assertEquals(JsonParser.parseString("[1, 2, \"gone\", {\"id\": \"gone_mod:part\"}]"), again);
        assertEquals(kept, CODEC.parse(JsonOps.INSTANCE, again).getOrThrow());
    }

    @Test
    void theSameInNbtAndAnEmptyList() {
        Tag saved = JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, JsonParser.parseString("[\"gone\"]"));
        ModCodecs.Kept<Integer> kept = CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(List.of(), kept.read());
        assertEquals(saved, CODEC.encodeStart(NbtOps.INSTANCE, kept).getOrThrow());
        assertEquals(new JsonArray(), CODEC.encodeStart(JsonOps.INSTANCE, ModCodecs.Kept.none()).getOrThrow());
    }
}
