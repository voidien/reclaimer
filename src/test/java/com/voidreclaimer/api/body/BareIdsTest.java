package com.voidreclaimer.api.body;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A bare socket type in a datapack's chassis or section means ours, as every other id in our data does (extensibility rule 9). */
class BareIdsTest {
    private static final ResourceLocation ROTOR_ARM = ResourceLocation.fromNamespaceAndPath("void_reclaimer", "rotor_arm");

    @Test
    void aSocketReadsABareSocketTypeAsOurs() {
        Socket socket = Socket.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"id\": \"leg\", \"accepts\": [\"rotor_arm\", \"other:arm\"]}")).getOrThrow();
        assertEquals(List.of(ROTOR_ARM, ResourceLocation.fromNamespaceAndPath("other", "arm")), socket.accepts());
    }

    @Test
    void aSectionReadsABareSocketTypeAsOursAndWritesItInFull() {
        SectionStats section = SectionStats.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"socket_type\": \"rotor_arm\"}")).getOrThrow();
        assertEquals(ROTOR_ARM, section.socketType());
        assertEquals("void_reclaimer:rotor_arm",
                SectionStats.CODEC.encodeStart(JsonOps.INSTANCE, section).getOrThrow().getAsJsonObject().get("socket_type").getAsString());
    }
}
