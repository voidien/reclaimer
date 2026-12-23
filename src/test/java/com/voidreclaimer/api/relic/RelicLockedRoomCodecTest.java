package com.voidreclaimer.api.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A design's locked room (wreck-locked-room): the loot table of its cache, none without the field, and a bare id is ours. */
class RelicLockedRoomCodecTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static RelicDesign read(String more) {
        return RelicDesign.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("""
                {"kind": "void_reclaimer:ship", "loot": "minecraft:chests/simple_dungeon",
                 "shape": {"built": "void_reclaimer:ship_hull", "max_length": 12}%s}""".formatted(more))).getOrThrow();
    }

    private static Optional<ResourceLocation> room(String id) {
        return read(", \"locked_room\": \"" + id + "\"").lockedRoom().map(ResourceKey::location);
    }

    @Test
    void aDesignHasNoLockedRoomUnlessItSaysSo() {
        RelicDesign design = read("");
        assertEquals(Optional.empty(), design.lockedRoom());
        JsonObject written = RelicDesign.CODEC.encodeStart(JsonOps.INSTANCE, design).getOrThrow().getAsJsonObject();
        assertFalse(written.has("locked_room"), "and is written as it was before there were any");
    }

    @Test
    void aBareIdIsOursAndAnotherIsKept() {
        assertEquals(Optional.of(ResourceLocation.fromNamespaceAndPath("void_reclaimer", "relic/locked_room")), room("relic/locked_room"));
        assertEquals(Optional.of(ResourceLocation.fromNamespaceAndPath("somepack", "vault")), room("somepack:vault"));
    }
}
