package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The goggles count the items waiting in a Fabricator's output: "1 item to take", not "1 items to take". */
class FabricatorOutputLangTest {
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
    void oneItemWaitingSaysOneItemAndNoneOrManySayHowMany() {
        assertEquals("fabricator.output_one", Fabricator.outputKey(1));
        assertEquals("fabricator.output", Fabricator.outputKey(2));
        assertEquals("fabricator.output", Fabricator.outputKey(64));
    }

    @Test
    void bothLinesAreInTheLangFileAndTheSingularNamesNoCount() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : new String[] {Fabricator.outputKey(1), Fabricator.outputKey(2)}) {
            assertTrue(lang.has("goggles.void_reclaimer." + key), "no line for " + key);
        }
        assertEquals("1 item to take", lang.get("goggles.void_reclaimer." + Fabricator.outputKey(1)).getAsString());
        assertTrue(lang.get("goggles.void_reclaimer." + Fabricator.outputKey(2)).getAsString().contains("%s items"), "the plural line takes the count");
    }
}
