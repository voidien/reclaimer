package com.voidreclaimer.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;

/**
 * Every Gravity Generator state the goggles have words for reads in the same words on its readout (row
 * n1205d-idea-gravity-state-keys-test): a new state given goggle words but no case in {@code Readouts.gravityState} would read
 * "Dark: needs FE" on a projector. The goggles' keys are walked from the generated en_us.json, so a new one is checked by itself.
 */
class GravityStateKeysTest {
    private static final String PREFIX = "goggles.void_reclaimer.gravity_generator.";

    @Test
    void everyGoggleStateReadsInTheGogglesWordsOnTheReadout() throws IOException {
        JsonObject lang;
        // From the classpath, as TugDescriptionTest reads it: `test` and `fastTest` run in different folders.
        try (Reader in = new InputStreamReader(GravityStateKeysTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        Map<String, String> states = new TreeMap<>();
        for (String key : lang.keySet()) {
            // A state's words take no argument; the goggles' detail lines under the same prefix ("field", "use") do.
            if (key.startsWith(PREFIX) && !lang.get(key).getAsString().contains("%")) {
                states.put(key.substring(PREFIX.length()), lang.get(key).getAsString());
            }
        }
        assertTrue(states.keySet().containsAll(java.util.List.of("on", "dark", "switched_off", "switched_off_by_switch")),
                "the goggles' four known states: " + states.keySet());
        for (Map.Entry<String, String> state : states.entrySet()) {
            String read = Readouts.gravity(new Readouts.Gravity(state.getKey(), "plane", 16, -1, 0, 0, 1, 0, 1, 31)).get(1);
            if (state.getKey().equals("dark")) {
                // The readout's plate is narrow: "Dark: needs FE" for the goggles' "Dark: it needs Forge Energy".
                assertTrue(read.startsWith("Dark") && state.getValue().startsWith("Dark"), "dark reads as dark: " + read);
            } else {
                assertEquals(state.getValue(), read, "the readout's words for the goggles' state " + state.getKey());
            }
        }
    }
}
