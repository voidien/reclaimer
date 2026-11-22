package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * First iron (the owner's answer of 2026-11-21, n1121b-first-iron): the Fabricator makes an iron ingot from Metallic dust alone, from
 * the start, and an ingot never costs less Metallic than the plate it can be pressed into (an iron sheet counts as a plate).
 */
class FirstIronRecipeTest {
    private static JsonObject recipe(String name) throws Exception {
        InputStream in = FirstIronRecipeTest.class.getResourceAsStream("/data/void_reclaimer/recipe/fabricator/" + name + ".json");
        assertTrue(in != null, "no generated recipe fabricator/" + name);
        try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static double metallicEach(JsonObject recipe) {
        JsonObject result = recipe.getAsJsonObject("result");
        int count = result.has("count") ? result.get("count").getAsInt() : 1;
        return recipe.getAsJsonObject("cost").get("void_reclaimer:metallic").getAsDouble() / count;
    }

    @Test
    void anIngotComesFromMetallicDustAloneFromTheStart() throws Exception {
        JsonObject ingot = recipe("iron_ingot");
        JsonObject result = ingot.getAsJsonObject("result");
        assertEquals("minecraft:iron_ingot", result.get("id").getAsString());
        assertEquals(1, result.has("count") ? result.get("count").getAsInt() : 1);
        assertEquals(4.0, ingot.getAsJsonObject("cost").get("void_reclaimer:metallic").getAsDouble());
        assertEquals(1, ingot.getAsJsonObject("cost").size(), "Metallic only: " + ingot.get("cost"));
        assertFalse(ingot.has("inputs") && ingot.getAsJsonArray("inputs").size() > 0, "no items in: " + ingot.get("inputs"));
        assertFalse(ingot.has("milestone"), "open with the Fabricator: " + ingot.get("milestone"));
    }

    @Test
    void anIngotIsNoCheaperThanThePlateItPressesInto() throws Exception {
        assertTrue(metallicEach(recipe("iron_ingot")) >= metallicEach(recipe("plate")),
                "an ingot at " + metallicEach(recipe("iron_ingot")) + " Metallic would undercut a plate at " + metallicEach(recipe("plate")));
    }
}
