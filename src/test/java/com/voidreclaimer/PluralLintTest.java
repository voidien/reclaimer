package com.voidreclaimer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * A count before a plural noun in the English lang file, as in "%s blocks", needs a one-item line ({@code <key>_one}), or a player reads
 * "1 blocks" (the plural pass of 2026-11-22 fixed about a dozen such lines one by one, each found in a client look; idea t1121a-plural-lint).
 * A word after a placeholder that ends in "s" is taken as a plural noun, but for a few verbs ({@link #VERBS}) and words ending in "ss"; a
 * placeholder right after "of " or "/" is a total ("%s of %s blocks") and is not looked at. Today's lines that pass without a one-item line
 * are in {@code src/test/resources/plural-lint-allowed.txt}, each with why: {@code measure} (a distance, size or time, seldom exactly 1),
 * {@code limit} (a capacity or a set limit, more than 1 in play) or {@code count} (a count that can be 1: to fix, then take off the list).
 * That some code picks each line: {@link #everyOneItemLineIsPickedSomewhere}. Reads the generated lang file: run runData after changing the provider.
 */
class PluralLintTest {
    private static final Path ROOT = root();
    /** Words after a placeholder that end in "s" and are verbs, not plural nouns ("%s sends", "%s is"). */
    static final Set<String> VERBS = Set.of("is", "has", "sends", "shows", "lets", "switches", "gets", "picks", "opens", "hides", "stops",
            "changes", "fails", "recalls", "chooses", "turns", "runs");
    private static final Pattern COUNTED = Pattern.compile("(of |/ ?)?%(?:\\d+\\$)?[sd] ([a-z]+s)\\b");
    private static final Set<String> REASONS = Set.of("measure", "limit", "count");

    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    /** The keys whose line has a count before a plural noun and no one-item line, each with the nouns so counted. */
    static Map<String, Set<String>> countedPlurals(Map<String, String> lang) {
        Map<String, Set<String>> found = new TreeMap<>();
        lang.forEach((key, text) -> {
            if (key.endsWith("_one") || lang.containsKey(key + "_one")) {
                return;
            }
            Matcher m = COUNTED.matcher(text);
            while (m.find()) {
                String word = m.group(2);
                if (m.group(1) == null && !VERBS.contains(word) && !word.endsWith("ss")) {
                    found.computeIfAbsent(key, k -> new TreeSet<>()).add(word);
                }
            }
        });
        return found;
    }

    private static Map<String, String> english() throws IOException {
        JsonObject json = JsonParser.parseString(Files.readString(ROOT.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json")))
                .getAsJsonObject();
        Map<String, String> lang = new TreeMap<>();
        for (Map.Entry<String, JsonElement> e : json.entrySet()) {
            lang.put(e.getKey(), e.getValue().getAsString());
        }
        return lang;
    }

    /** The allow list: key, then its reason, then "#" and why in words. */
    private static Map<String, String> allowed() throws IOException {
        Map<String, String> allowed = new TreeMap<>();
        for (String line : Files.readAllLines(ROOT.resolve("src/test/resources/plural-lint-allowed.txt"))) {
            String body = line.contains("#") ? line.substring(0, line.indexOf('#')) : line;
            if (body.isBlank()) {
                continue;
            }
            String[] parts = body.trim().split("\\s+");
            assertEquals(2, parts.length, "an allow list line is a key and a reason: " + line);
            assertTrue(REASONS.contains(parts[1]), "the reason is one of " + REASONS + ": " + line);
            allowed.put(parts[0], parts[1]);
        }
        return allowed;
    }

    @Test
    void everyCountBeforeAPluralHasAOneItemLineOrIsListed() throws IOException {
        Map<String, Set<String>> found = countedPlurals(english());
        Map<String, String> allowed = allowed();
        List<String> missing = new ArrayList<>();
        found.forEach((key, words) -> {
            if (!allowed.containsKey(key)) {
                missing.add(key + " " + words);
            }
        });
        assertEquals(List.of(), missing, "a count before a plural noun with no one-item line (add <key>_one and use it for 1, or list the key in"
                + " src/test/resources/plural-lint-allowed.txt with why); a player would read \"1 blocks\"");
        List<String> stale = allowed.keySet().stream().filter(key -> !found.containsKey(key)).toList();
        assertEquals(List.of(), stale, "listed but no longer a count before a plural without a one-item line: take it off the allow list");
    }

    /**
     * A one-item line no code picks is as good as none: each {@code <key>_one} beside its plural is named in the main sources, by the end of
     * its key, or its plural is named in a file that adds {@code "_one"} to a key.
     */
    @Test
    void everyOneItemLineIsPickedSomewhere() throws IOException {
        Map<String, String> lang = english();
        List<String> sources = new ArrayList<>();
        try (var files = Files.walk(ROOT.resolve("src/main/java/com/voidreclaimer"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java") && !f.toString().contains("/datagen/") && !f.toString().contains("/gametest/")).toList()) {
                sources.add(Files.readString(file));
            }
        }
        List<String> unused = lang.keySet().stream().filter(key -> key.endsWith("_one") && lang.containsKey(key.substring(0, key.length() - 4)))
                .filter(key -> {
                    String end = key.substring(key.lastIndexOf('.') + 1);
                    String plural = end.substring(0, end.length() - 4);
                    return sources.stream().noneMatch(s -> s.contains(end + "\"") || s.contains("_one\"") && s.contains(plural + "\""));
                }).toList();
        assertEquals(List.of(), unused, "one-item lines no code picks: a player still reads the plural for 1");
    }

    @Test
    void theRuleReadsCountsNotTotalsOrVerbs() {
        Map<String, String> lang = Map.of(
                "a", "%s blocks placed",
                "b", "%s of %s blocks",
                "c", "%s sends a signal",
                "d", "%1$s drones within reach",
                "e", "%s items", "e_one", "%s item",
                "f", "%s/%s cells",
                "g", "%s truss modules");
        assertEquals(Map.of("a", Set.of("blocks"), "d", Set.of("drones")), countedPlurals(lang));
    }
}
