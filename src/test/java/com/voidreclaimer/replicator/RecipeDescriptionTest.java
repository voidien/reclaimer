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
    void aSpareCoreSectionSaysItsBodyComesAsAShell() throws Exception {
        // A body stays the frame it was built on (BodyRules.otherFrame): a torso or a Core Kit makes no Mech of a Drone, so its line names the
        // Remote Shell that does, and the shell's line says to climb in.
        JsonObject lang;
        try (Reader in = new InputStreamReader(RecipeDescriptionTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        for (String body : new String[] {"mech", "colossus"}) {
            String name = body.equals("mech") ? "Mech" : "Colossus";
            for (String recipe : new String[] {body + "_torso", body + "_core_kit"}) {
                String line = lang.get(ReplicatorRecipe.descriptionKey(VoidReclaimer.id("replicator/" + recipe))).getAsString();
                assertTrue(line.contains("To get a " + name + ", make its Remote Shell.") && !line.contains("Drone Hull"),
                        recipe + " says how a " + name + " is got: " + line);
            }
            for (String price : new String[] {"cheap", "reduced", "parts", "premium"}) {
                String line = lang.get(ReplicatorRecipe.descriptionKey(VoidReclaimer.id("replicator/" + body + "_shell_" + price))).getAsString();
                assertTrue(line.contains("right-click it to climb in"), body + "_shell_" + price + " says how to climb in: " + line);
            }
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
