package com.voidreclaimer.body;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * A refused part says what to do next (first-hour pass, 2026-11-21: a Mech Torso offered on a Drone's Core Mk I said only "The core can't run
 * a part of that tier", with nothing of the stronger core it waited for).
 */
class BodyRefusalWordsTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");

    /** The repository's root, whatever folder the test task runs in. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void aPartAboveTheCoresTierSaysToFitAStrongerCoreFirst() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String line = lang.get("message.void_reclaimer.body.tier_too_high").getAsString();
        assertTrue(line.contains("stronger core module"), "the tier refusal names the way on: " + line);
    }

    /**
     * A new frame's swap sends the old sections' modules back, and says which (the replay of 2026-11-24: a Drone made a Mech read "Accel 0.000"
     * with no word that its thruster, sensor and tool had come off; the owner's answer names them): no line for none, a line with a place for
     * each name up to three, and for more three names and the count of the rest.
     */
    @Test
    void aSwapThatSendsModulesBackNamesThem() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertNull(BodyRules.modulesReturnedKey(0), "nothing came off, nothing is said");
        for (int modules = 1; modules <= 6; modules++) {
            String line = lang.get(BodyRules.modulesReturnedKey(modules)).getAsString();
            int places = line.split("%s", -1).length - 1;
            int named = Math.min(modules, BodyRules.MODULES_NAMED);
            assertEquals(named + (modules > named ? 1 : 0), places, modules + " modules: " + line);
            assertTrue(line.contains("returned: fit " + (modules == 1 ? "it once its section is" : "them once their sections are") + " in"),
                    "the line says what to do with them: " + line);
        }
        assertTrue(lang.get("codex.void_reclaimer.body.text").getAsString().contains("come off with their modules"), "the Codex says the same");
    }
}
