package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Text names a key as the player has it bound, never a fixed one (docs/design/ui.md, "Keys in text"): a rebind or another keyboard
 * layout would make "press R" wrong. A key goes into text as a keybind component, or for Ponder as the bound key's name.
 */
class BoundKeysInTextTest {
    /** Named keys, said after "press" or "hold" or on their own. "Shift-click" in a screen is the GUI's own modifier, not a binding. */
    private static final String NAMED = "Space|Spacebar|Shift|Ctrl|Control|Alt|Tab|Enter|Esc|Escape|Backspace|Delete|Caps Lock";
    static final List<Pattern> BARE_KEYS = List.of(
            Pattern.compile("\\b(?:[Pp]ress|[Hh]old|[Hh]olding|[Tt]ap|[Hh]it)(?:ing)? (?:[A-Z0-9]|F\\d{1,2}|" + NAMED + ")\\b"),
            Pattern.compile("\\b(?:SPACE|WASD|ZQSD|Ctrl|Alt)\\b"),
            Pattern.compile("\\b(?:Left|Right) (?:Shift|Ctrl|Control|Alt)\\b"),
            Pattern.compile("\\bShift\\b(?!-click)"),
            Pattern.compile("\\bSpace/|/Space\\b"),
            Pattern.compile("(?<![\\w/])(?!I/O)[A-Z]/[A-Z](?![\\w/])"),
            Pattern.compile("(?i)\\barrow keys\\b"),
            Pattern.compile("(?i)\\bmiddle[- ](?:mouse|click)\\b"));

    /** Vanilla's key mappings a text may name; ours are any {@code key.void_reclaimer.*} with a name in the lang file. */
    private static final Set<String> VANILLA_KEYS = Set.of("key.forward", "key.left", "key.back", "key.right", "key.jump", "key.sneak",
            "key.sprint", "key.inventory", "key.use", "key.attack", "key.drop", "key.pickItem", "key.chat", "key.swapOffhand");

    /** A placeholder, numbered or not; {@code %%} is a literal percent. */
    private static final Pattern PLACEHOLDER = Pattern.compile("%%|%(?:(\\d+)\\$)?s");

    @Test
    void noTextNamesABareKey() throws Exception {
        List<String> found = new ArrayList<>();
        for (Map.Entry<String, JsonElement> line : lang().entrySet()) {
            String bare = bareKey(line.getValue().getAsString());
            if (bare != null) {
                found.add(line.getKey() + " (\"" + bare + "\")");
            }
        }
        assertTrue(found.isEmpty(), "texts naming a fixed key instead of the bound one: " + found);
    }

    @Test
    void theCheckCatchesWhatItShould() {
        for (String bad : List.of("press R to open", "Hold Left Alt to look", "WASD and Space/Shift move it", "Q/E roll",
                "FALLING: SPACE FOR THRUSTERS", "holding G recalls you", "the arrow keys pitch", "Press F8")) {
            assertTrue(bareKey(bad) != null, bad);
        }
        for (String fine : List.of("Deep Space", "Shift-click: both sides", "press %s to open", "Sneak-use it", "Press again to leave",
                "Right-click to sit", "Log 0001: Boot", "I/O ports", "Hold %s to look around")) {
            assertEquals(null, bareKey(fine), fine);
        }
    }

    @Test
    void placeholdersInDataTextsGetTheirArguments() throws Exception {
        JsonObject lang = lang();
        List<String> problems = new ArrayList<>();
        for (Path file : files("/data/void_reclaimer/recipe/replicator")) {
            String name = file.getFileName().toString().replace(".json", "");
            check(lang, "replicator.void_reclaimer.description." + name, read(file).get("description"), "recipe " + name, problems);
        }
        for (Path file : files("/data/void_reclaimer/void_reclaimer/milestone")) {
            String name = file.getFileName().toString().replace(".json", "");
            JsonObject milestone = read(file);
            check(lang, "milestone.void_reclaimer." + name, milestone.get("title"), "milestone " + name, problems);
            check(lang, "milestone.void_reclaimer." + name + ".hint", milestone.get("hint"), "milestone " + name, problems);
            check(lang, "log.void_reclaimer." + name + ".title", milestone.get("log_title"), "milestone " + name, problems);
            check(lang, "log.void_reclaimer." + name + ".text", milestone.get("log_text"), "milestone " + name, problems);
        }
        for (Path file : files("/data/void_reclaimer/void_reclaimer/hint")) {
            String name = file.getFileName().toString().replace(".json", "");
            JsonObject hint = read(file);
            check(lang, "hint.void_reclaimer." + name + ".title", hint.get("title"), "hint " + name, problems);
            check(lang, "hint.void_reclaimer." + name + ".text", hint.get("text"), "hint " + name, problems);
        }
        for (Path file : files("/data/void_reclaimer/void_reclaimer/codex")) {
            String name = file.getFileName().toString().replace(".json", "");
            JsonObject page = read(file);
            check(lang, "codex.void_reclaimer." + name + ".title", page.get("title"), "codex " + name, problems);
            check(lang, "codex.void_reclaimer." + name + ".text", page.get("text"), "codex " + name, problems);
            if (page.has("keys")) {
                for (JsonElement key : page.getAsJsonArray("keys")) {
                    // The list shows our own keys only: vanilla's names ("Jump") read wrong in space.
                    if (!(key.getAsString().startsWith("key.void_reclaimer.") && lang.has(key.getAsString()))) {
                        problems.add("codex " + name + ": keys names no key mapping of ours: " + key.getAsString());
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void theBootLogNamesTheReplicatorKey() throws Exception {
        JsonObject text = read(files("/data/void_reclaimer/void_reclaimer/milestone").stream()
                .filter(p -> p.getFileName().toString().equals("awakening.json")).findFirst().orElseThrow()).getAsJsonObject("log_text");
        assertEquals("key.void_reclaimer.replicator", text.getAsJsonArray("with").get(0).getAsJsonObject().get("keybind").getAsString());
    }

    /**
     * The built-in text under {@code langKey} as data gives it: when the line has placeholders, the data must give that text with
     * enough arguments, or the screen shows a raw {@code %s}; and every keybind argument must name a real key mapping.
     */
    private static void check(JsonObject lang, String langKey, JsonElement given, String where, List<String> problems) {
        JsonElement line = lang.get(langKey);
        int needed = line == null ? 0 : placeholders(line.getAsString());
        if (given == null || !given.isJsonObject() || !given.getAsJsonObject().has("translate")) {
            if (needed > 0) {
                problems.add(where + ": " + langKey + " has " + needed + " placeholders but the data gives no arguments");
            }
            return;
        }
        JsonObject text = given.getAsJsonObject();
        String key = text.get("translate").getAsString();
        int args = text.has("with") ? text.getAsJsonArray("with").size() : 0;
        int keyNeeded = lang.has(key) ? placeholders(lang.get(key).getAsString()) : 0;
        if (args < keyNeeded) {
            problems.add(where + ": " + key + " has " + keyNeeded + " placeholders but " + args + " arguments");
        }
        if (text.has("with")) {
            for (JsonElement arg : text.getAsJsonArray("with")) {
                if (arg.isJsonObject() && arg.getAsJsonObject().has("keybind")) {
                    String bind = arg.getAsJsonObject().get("keybind").getAsString();
                    if (!VANILLA_KEYS.contains(bind) && !(bind.startsWith("key.void_reclaimer.") && lang.has(bind))) {
                        problems.add(where + ": no key mapping " + bind);
                    }
                }
            }
        }
    }

    static String bareKey(String text) {
        for (Pattern pattern : BARE_KEYS) {
            Matcher m = pattern.matcher(text);
            if (m.find()) {
                return m.group();
            }
        }
        return null;
    }

    static int placeholders(String text) {
        Matcher m = PLACEHOLDER.matcher(text);
        int plain = 0;
        int numbered = 0;
        while (m.find()) {
            if (m.group().equals("%%")) {
                continue;
            }
            if (m.group(1) != null) {
                numbered = Math.max(numbered, Integer.parseInt(m.group(1)));
            } else {
                plain++;
            }
        }
        return Math.max(plain, numbered);
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(BoundKeysInTextTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    private static List<Path> files(String resource) throws Exception {
        try (var list = Files.list(Path.of(BoundKeysInTextTest.class.getResource(resource).toURI()))) {
            return list.toList();
        }
    }

    private static JsonObject read(Path file) throws Exception {
        try (Reader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
