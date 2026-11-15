package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * The owner's answer of 2026-11-14 for the Survey Scanner, "a dearer price or later milestone so the module comes first": the block is built
 * round an Ore Prospector, so the module comes first; it still opens with the module, at Expansion.
 */
class SurveyScannerRecipeTest {
    private static JsonObject recipe(String name) throws Exception {
        try (Reader in = new InputStreamReader(SurveyScannerRecipeTest.class.getResourceAsStream("/data/void_reclaimer/recipe/replicator/" + name + ".json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    @Test
    void theScannerIsBuiltRoundAnOreProspector() throws Exception {
        JsonObject scanner = recipe("survey_scanner");
        JsonArray inputs = scanner.getAsJsonArray("inputs");
        assertEquals(2, inputs.size(), "the Survey Scanner's item inputs: a circuit and an Ore Prospector, " + inputs);
        boolean prospector = false;
        boolean circuit = false;
        for (JsonElement element : inputs) {
            JsonObject input = element.getAsJsonObject();
            JsonObject ingredient = input.getAsJsonObject("ingredient");
            assertEquals(1, input.get("count").getAsInt(), "one of each: " + input);
            prospector |= ingredient.has("item") && "void_reclaimer:ore_prospector".equals(ingredient.get("item").getAsString());
            circuit |= ingredient.has("tag") && "void_reclaimer:components/circuit".equals(ingredient.get("tag").getAsString());
        }
        assertTrue(prospector, "the scanner takes no Ore Prospector: " + inputs);
        assertTrue(circuit, "the scanner takes no circuit: " + inputs);
        // It opens with the module, so the module is made before it.
        assertEquals(recipe("ore_prospector").get("milestone").getAsString(), scanner.get("milestone").getAsString());
        assertEquals("void_reclaimer:expansion", scanner.get("milestone").getAsString());
    }
}
