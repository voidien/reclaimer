package com.voidreclaimer.api.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A design's signal (relic-signal-kinds): read from its file, the usual distress without one, and an id no pack registers kept. */
class RelicSignalCodecTest {
    private static final String DESIGN = """
            {"kind": "void_reclaimer:ship", "loot": "minecraft:chests/simple_dungeon",
             "shape": {"built": "void_reclaimer:ship_hull", "max_length": 12}%s}""";

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static RelicDesign read(String signal) {
        String json = DESIGN.formatted(signal == null ? "" : ", \"signal\": \"" + signal + "\"");
        return RelicDesign.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    @Test
    void aDesignWithNoSignalSendsDistress() {
        assertEquals(RelicSignal.DISTRESS, read(null).signal());
    }

    @Test
    void aDesignsSignalIsRead() {
        assertEquals(RelicSignal.INDUSTRIAL, read("void_reclaimer:industrial").signal());
        // A bare id is ours, as every id of a design is.
        assertEquals(RelicSignal.ANOMALY, read("anomaly").signal());
    }

    @Test
    void aSignalNoPackRegistersIsKeptAndWrittenBack() {
        RelicDesign design = read("somepack:hum");
        assertEquals(ResourceLocation.fromNamespaceAndPath("somepack", "hum"), design.signal());
        JsonObject written = RelicDesign.CODEC.encodeStart(JsonOps.INSTANCE, design).getOrThrow().getAsJsonObject();
        assertEquals("somepack:hum", written.get("signal").getAsString());
    }

    @Test
    void aSignalReadsItsColourAndName() {
        RelicSignal plain = RelicSignal.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"color\": 3394713}")).getOrThrow();
        assertEquals(0x33CC99, plain.color());
        assertEquals("relic_signal.somepack.hum", ((net.minecraft.network.chat.contents.TranslatableContents) plain.nameOf(
                ResourceLocation.fromNamespaceAndPath("somepack", "hum")).getContents()).getKey());
        RelicSignal white = RelicSignal.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow();
        assertEquals(0xFFFFFF, white.color());
    }
}
