package com.voidreclaimer.body;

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
}
