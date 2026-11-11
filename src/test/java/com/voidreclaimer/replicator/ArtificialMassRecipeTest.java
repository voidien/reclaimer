package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The owner's answer of 2026-11-11: an Artificial Mass block takes two Dense Cores on top of its dust (it took one), and nothing else changed. */
class ArtificialMassRecipeTest {
    @Test
    void theMassBlockIsBuiltRoundTwoDenseCores() throws Exception {
        JsonObject recipe;
        try (Reader in = new InputStreamReader(ArtificialMassRecipeTest.class.getResourceAsStream("/data/void_reclaimer/recipe/replicator/artificial_mass.json"), StandardCharsets.UTF_8)) {
            recipe = JsonParser.parseReader(in).getAsJsonObject();
        }
        JsonArray inputs = recipe.getAsJsonArray("inputs");
        assertEquals(1, inputs.size(), "the Artificial Mass block's item inputs");
        JsonObject input = inputs.get(0).getAsJsonObject();
        assertEquals("void_reclaimer:dense_core", input.getAsJsonObject("ingredient").get("item").getAsString());
        assertEquals(2, input.get("count").getAsInt());
        JsonObject cost = recipe.getAsJsonObject("cost");
        assertEquals(120.0, cost.get("void_reclaimer:metallic").getAsDouble());
        assertEquals(40.0, cost.get("void_reclaimer:silicate").getAsDouble());
        assertEquals(20.0, cost.get("void_reclaimer:ice").getAsDouble());
        assertEquals(40.0, cost.get("void_reclaimer:carbon").getAsDouble());
        assertEquals(2400, recipe.get("ticks").getAsInt());
        assertEquals("void_reclaimer:starship", recipe.get("milestone").getAsString());
    }
}
