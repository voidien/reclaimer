package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.VoidReclaimer;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

class RecipeDescriptionTest {
    @Test
    void theKeyIsDerivedFromTheRecipeId() {
        assertEquals("replicator.void_reclaimer.description.dust_sensor",
                ReplicatorRecipe.descriptionKey(VoidReclaimer.id("replicator/dust_sensor")));
        assertEquals("replicator.addon.description.plasma_glass",
                ReplicatorRecipe.descriptionKey(ResourceLocation.fromNamespaceAndPath("addon", "replicator/plasma_glass")));
    }

    @Test
    void everyBuiltInRecipeHasADescriptionLine() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(RecipeDescriptionTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> missing = new ArrayList<>();
        java.nio.file.Path dir = java.nio.file.Path.of(RecipeDescriptionTest.class.getResource("/data/void_reclaimer/recipe/replicator").toURI());
        try (var files = java.nio.file.Files.list(dir)) {
            for (java.nio.file.Path file : files.toList()) {
                String name = file.getFileName().toString().replace(".json", "");
                JsonElement line = lang.get(ReplicatorRecipe.descriptionKey(VoidReclaimer.id("replicator/" + name)));
                if (line == null || line.getAsString().isBlank()) {
                    missing.add(name);
                }
            }
        }
        assertTrue(missing.isEmpty(), "recipes without a description: " + missing);
    }

    @Test
    void theMechTorsoSaysHowItMakesAMech() throws Exception {
        // First-hour pass, 2026-11-21: after Expansion the torso and its kit said what they held, not that the torso takes the Drone Hull's
        // place, nor that its tier waits for a Core Mk II.
        JsonObject lang;
        try (Reader in = new InputStreamReader(RecipeDescriptionTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        for (String recipe : new String[] {"mech_torso", "mech_core_kit"}) {
            String line = lang.get(ReplicatorRecipe.descriptionKey(VoidReclaimer.id("replicator/" + recipe))).getAsString();
            assertTrue(line.contains("Drone Hull") && line.contains("Core Mk II"), recipe + " says how it makes a Mech: " + line);
        }
    }

    @Test
    void theDiverSuitSaysHowItMakesADiver() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(RecipeDescriptionTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        String line = lang.get(ReplicatorRecipe.descriptionKey(VoidReclaimer.id("replicator/diver_suit"))).getAsString();
        assertTrue(line.startsWith("Swap it for the Drone Hull, on any core, to become a Diver."), "the suit says how it makes a Diver, first: " + line);
    }

    @Test
    void aCoreAboveTheFirstSaysItsTierFirst() throws Exception {
        // First-hour pass, 2026-11-21: the Replicator's detail box shows a line's first two rows and cuts the rest, and the Core Mk II's
        // tier, the one reason to make it before a Mech, came last and was cut. The Mech Torso and the tier refusal point to it.
        JsonObject lang;
        try (Reader in = new InputStreamReader(RecipeDescriptionTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        for (int tier = 2; tier <= 4; tier++) {
            for (String core : new String[] {"core_mk" + tier, "solar_core_mk" + tier}) {
                String line = lang.get(ReplicatorRecipe.descriptionKey(VoidReclaimer.id("replicator/" + core))).getAsString();
                assertTrue(line.startsWith("Runs tier " + tier + " parts"), core + " says its tier first: " + line);
            }
        }
    }
}
