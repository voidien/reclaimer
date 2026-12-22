package com.voidreclaimer.replicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every built-in milestone has the words a player reads: its name, its hint, and the log it writes (title and text), each in the English lang
 * file unless the milestone's own data gives it inline. A milestone with no lang entry shows its raw key in its toast and in the Codex Journal,
 * which First Green did until its log was written. Reads the generated data, so it needs no game; run runData after changing the lang provider.
 */
class MilestoneTextTest {
    private static final Path ROOT = root();
    private static final Path MILESTONES = ROOT.resolve("src/generated/resources/data/void_reclaimer/void_reclaimer/milestone");
    private static final Path RECIPES = ROOT.resolve("src/generated/resources/data/void_reclaimer/recipe");
    private static final Path LANG = ROOT.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void everyMilestoneHasItsWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        List<String> missing = new ArrayList<>();
        int count = 0;
        try (Stream<Path> files = Files.list(MILESTONES)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String name = file.getFileName().toString();
                String id = name.substring(0, name.length() - ".json".length());
                JsonObject data = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                count++;
                need(lang, missing, data, "title", "milestone.void_reclaimer." + id);
                need(lang, missing, data, "hint", "milestone.void_reclaimer." + id + ".hint");
                need(lang, missing, data, "log_title", "log.void_reclaimer." + id + ".title");
                need(lang, missing, data, "log_text", "log.void_reclaimer." + id + ".text");
            }
        }
        assertTrue(count > 30, "found only " + count + " milestones: is the generated data in place?");
        assertEquals(List.of(), missing, "milestone words that are in neither the milestone's data nor en_us.json, so a player would read the raw key");
    }

    /**
     * The Starship's and the third Dyson tier's logs name what they draft (log-words), so the recipes of those things open at that milestone:
     * a recipe moved to another one makes the log untrue.
     */
    @Test
    void whatALogSaysIsDraftedOpensThere() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        drafts(lang, "starship", "a helm", "replicator/helm");
        drafts(lang, "starship", "engines", "replicator/chemical_thruster");
        drafts(lang, "starship", "engines", "replicator/ion_thruster");
        drafts(lang, "dyson_tier_3", "The Jump Drive is drafted", "fabricator/jump_drive");
        drafts(lang, "dyson_tier_3", "a core strong enough", "replicator/core_mk4");
    }

    private static void drafts(JsonObject lang, String milestone, String words, String recipe) throws IOException {
        String text = lang.get("log.void_reclaimer." + milestone + ".text").getAsString();
        assertTrue(text.contains(words), "the log of " + milestone + " no longer says \"" + words + "\": " + text);
        JsonObject data = JsonParser.parseString(Files.readString(RECIPES.resolve(recipe + ".json"))).getAsJsonObject();
        assertEquals("void_reclaimer:" + milestone, data.has("milestone") ? data.get("milestone").getAsString() : "none",
                "the log of " + milestone + " says \"" + words + "\", but " + recipe + " opens elsewhere");
    }

    /** A milestone's data may give a text itself (an optional field); otherwise the lang file must hold the default key. */
    private static void need(JsonObject lang, List<String> missing, JsonObject data, String field, String key) {
        if (!data.has(field) && !lang.has(key)) {
            missing.add(key);
        }
    }
}
