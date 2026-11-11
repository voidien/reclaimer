package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The owner's answer of 2026-11-10: the plain Gravity Generator takes one Dense Core on top of its dust, and nothing else changed. */
class GravityGeneratorRecipeTest {
    @Test
    void theGeneratorIsBuiltRoundOneDenseCore() throws Exception {
        JsonObject recipe;
        try (Reader in = new InputStreamReader(GravityGeneratorRecipeTest.class.getResourceAsStream("/data/void_reclaimer/recipe/replicator/gravity_generator.json"), StandardCharsets.UTF_8)) {
            recipe = JsonParser.parseReader(in).getAsJsonObject();
        }
        JsonArray inputs = recipe.getAsJsonArray("inputs");
        assertEquals(1, inputs.size(), "the Gravity Generator's item inputs");
        JsonObject input = inputs.get(0).getAsJsonObject();
        assertEquals("void_reclaimer:dense_core", input.getAsJsonObject("ingredient").get("item").getAsString());
        assertEquals(1, input.get("count").getAsInt());
        JsonObject cost = recipe.getAsJsonObject("cost");
        assertEquals(90.0, cost.get("void_reclaimer:metallic").getAsDouble());
        assertEquals(60.0, cost.get("void_reclaimer:silicate").getAsDouble());
        assertEquals(30.0, cost.get("void_reclaimer:ice").getAsDouble());
        assertEquals(60.0, cost.get("void_reclaimer:carbon").getAsDouble());
        assertEquals(2400, recipe.get("ticks").getAsInt());
        assertEquals("void_reclaimer:starship", recipe.get("milestone").getAsString());
    }
}
