package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The name of each of our keys in the Controls screen is in title case ("Toggle Thrusters", "Free Look (hold)"): its words begin
 * with a capital, the small ones ("or", "at") apart, and what is in brackets says how it is used, in lower case. Read from the generated
 * English lang file, so this needs no game.
 */
class KeyLabelCaseTest {
    private static final String PREFIX = "key.void_reclaimer.";
    private static final Set<String> SMALL = Set.of("a", "an", "and", "at", "of", "or", "the", "to");

    private static JsonObject lang() throws IOException {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return JsonParser.parseString(Files.readString(path.resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json"))).getAsJsonObject();
    }

    /** The words of {@code label} that begin with a small letter and are not a small word, from the part before its bracket. */
    static List<String> lowerWords(String label) {
        int bracket = label.indexOf(" (");
        String name = bracket < 0 ? label : label.substring(0, bracket);
        List<String> found = new ArrayList<>();
        for (String word : name.split("[ :/]+")) {
            if (!word.isEmpty() && Character.isLowerCase(word.charAt(0)) && !SMALL.contains(word)) {
                found.add(word);
            }
        }
        return found;
    }

    @Test
    void aLabelInTitleCaseHasNoLowerCaseWord() {
        assertTrue(lowerWords("Toggle Thruster Flight (Creative)").isEmpty());
        assertTrue(lowerWords("Mag Clamps On/Off (at the Helm)").isEmpty());
        assertTrue(lowerWords("Dock, Separate or Rejoin Body").isEmpty());
        assertTrue(lowerWords("Flight: Roll Left").isEmpty());
    }

    @Test
    void aLowerCaseWordInTheNameIsFound() {
        assertEquals(List.of("screens"), lowerWords("Far screens (machines to open from afar)"));
        assertEquals(List.of("ping"), lowerWords("Relic Scanner: ping"));
        assertEquals(List.of("hole", "marks"), lowerWords("Black hole marks (show or hide)"));
        assertFalse(lowerWords("Jump list (at a Helm)").isEmpty());
    }

    @Test
    void everyKeyOfOursIsNamedInTitleCase() throws IOException {
        List<String> wrong = new ArrayList<>();
        int keys = 0;
        for (Map.Entry<String, com.google.gson.JsonElement> line : lang().entrySet()) {
            if (line.getKey().startsWith(PREFIX)) {
                keys++;
                List<String> lower = lowerWords(line.getValue().getAsString());
                if (!lower.isEmpty()) {
                    wrong.add(line.getKey().substring(PREFIX.length()) + " \"" + line.getValue().getAsString() + "\" has " + lower);
                }
            }
        }
        assertTrue(keys > 30, "only " + keys + " keys found: is the lang file read?");
        assertTrue(wrong.isEmpty(), "keys named in lower case: " + wrong);
    }
}
