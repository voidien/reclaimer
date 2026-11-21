package com.voidreclaimer.blueprint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Saving a vessel as a blueprint says how many blocks: "1 block", not "1 blocks". */
class ShipBlueprintsTextTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");

    /** The repository's root, whatever folder the test task runs in: the build's `test` task does not run in it, `fastTest` does. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    @Test
    void aVesselOfOneBlockUsesTheSingularLineAndOtherSizesTheCountedOne() {
        assertEquals("message.void_reclaimer.ship_blueprint.saved_one", ShipBlueprints.savedKey(1));
        assertEquals("message.void_reclaimer.ship_blueprint.saved", ShipBlueprints.savedKey(2));
        assertEquals("message.void_reclaimer.ship_blueprint.saved", ShipBlueprints.savedKey(480));
    }

    @Test
    void bothLinesAreInTheLangFileAndTheSingularNamesOneBlockAndTheFileByPosition() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String many = lang.get(ShipBlueprints.savedKey(2)).getAsString();
        String one = lang.get(ShipBlueprints.savedKey(1)).getAsString();
        assertTrue(many.contains("%s blocks"), "the plural line takes the count: " + many);
        // Both are given the count, then the file, so the singular names the file as the second argument.
        assertEquals("Saved this vessel's 1 block as blueprint %2$s", one);
    }
}
