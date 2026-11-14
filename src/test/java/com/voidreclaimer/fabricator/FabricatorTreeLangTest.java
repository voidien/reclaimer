package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The words a player hears of a tree of crafts: what was queued, and why a tree can't be: no line may be a raw key on the action bar. */
class FabricatorTreeLangTest {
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
    void theTreeMessagesHaveTheirWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : new String[] {"queued", "no_pattern", "cycle", "too_big", "no_room", "bad_request"}) {
            assertTrue(lang.has("message.void_reclaimer.fabricator.tree." + key), "no line for " + key);
        }
    }
}
