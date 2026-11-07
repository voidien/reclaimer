package com.voidreclaimer.client;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * One set of units and words (docs/design/ui.md, "Units"): distances in blocks ("19 b" on the HUD, "blocks" in screens and
 * tooltips), speeds in blocks a second ("b/s"), and health in the health points the HUD's health bar counts, never hearts.
 */
class UnitsInTextTest {
    static final List<Pattern> WRONG_UNITS = List.of(
            // Metres a second.
            Pattern.compile("\\bm/s\\b"),
            // A number or a placeholder in metres: "19 m", "%sm", "%1$s m". "%s more" is fine.
            Pattern.compile("(?:%(?:\\d+\\$)?[sd]|\\d) ?m\\b"),
            // The unit spelt out; the dust meter is a gauge, not a unit.
            Pattern.compile("(?i)\\b(?:kilo)?metres?\\b"),
            Pattern.compile("(?i)(?:%(?:\\d+\\$)?[sd]|\\d) (?:kilo)?meters?\\b"),
            // Hearts: the HUD counts health points, two to a heart.
            Pattern.compile("(?i)\\bhearts\\b"));

    @Test
    void everyTextUsesBlocksAndHealth() throws Exception {
        List<String> found = new ArrayList<>();
        for (Map.Entry<String, JsonElement> line : lang().entrySet()) {
            String wrong = wrongUnit(line.getValue().getAsString());
            if (wrong != null) {
                found.add(line.getKey() + " (\"" + wrong + "\")");
            }
        }
        assertTrue(found.isEmpty(), "texts in metres or hearts instead of blocks and health: " + found);
    }

    @Test
    void theCheckCatchesWhatItShould() {
        for (String bad : List.of("%s m/s", "CORE %sm", "%s m, %s RPM", "Wreck %1$s m", "brakes from 30 m", "200 metres off",
                "a kilometre an hour", "%s meters away", "+%s hearts", "Hearts")) {
            assertNotNull(wrongUnit(bad), bad);
        }
        for (String good : List.of("%s b/s", "CORE %s b", "%s blocks from here", "+%s more", "%s RPM", "+%s health",
                "The heart of a station", "%s min", "FUEL %s/%s mB", "under the dust meter")) {
            assertNull(wrongUnit(good), good);
        }
    }

    /** The first wrong unit in {@code text}, or null. */
    static String wrongUnit(String text) {
        for (Pattern pattern : WRONG_UNITS) {
            Matcher matcher = pattern.matcher(text);
            if (matcher.find()) {
                return matcher.group();
            }
        }
        return null;
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(UnitsInTextTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
