package com.voidreclaimer.api.relic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

class RelicShapeCodecTest {
    private static DataResult<RelicDesign.Shape> parse(String json) {
        return RelicDesign.Shape.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json));
    }

    @Test
    void aDesignFromBeforeTemplatesStillReads() {
        RelicDesign.Shape shape = parse("{\"built\": \"void_reclaimer:ship_hull\", \"min_length\": 10, \"max_length\": 20}").getOrThrow();
        assertTrue(shape.built().isPresent() && shape.template().isEmpty());
        assertEquals(10, shape.minLength());
        assertEquals(20, shape.maxLength());
    }

    @Test
    void aTemplateNeedsOnlyItsLength() {
        RelicDesign.Shape shape = parse("{\"template\": \"void_reclaimer:relic/escape_pod\", \"max_length\": 9}").getOrThrow();
        assertTrue(shape.template().isPresent() && shape.built().isEmpty());
        assertEquals(9, shape.minLength(), "the shortest it comes is how long it is");
    }

    @Test
    void aShapeIsOneOrTheOther() {
        assertTrue(parse("{\"built\": \"a:b\", \"template\": \"a:c\", \"max_length\": 9}").isError(), "both");
        assertTrue(parse("{\"max_length\": 9}").isError(), "neither");
    }
}
