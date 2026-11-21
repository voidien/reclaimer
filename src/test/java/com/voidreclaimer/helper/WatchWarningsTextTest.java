package com.voidreclaimer.helper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.api.event.WatchDroneWarningEvent.Kind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** A watch drone's rocks warning counts the rocks: "1 rock on course", not "1 rocks on course". */
class WatchWarningsTextTest {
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
    void oneRockSaysOneRockAndNoneOrManySayHowMany() {
        assertEquals("message.void_reclaimer.helper.watch.rocks_one", WatchWarnings.key(Kind.ROCKS, 1));
        assertEquals("message.void_reclaimer.helper.watch.rocks", WatchWarnings.key(Kind.ROCKS, 0));
        assertEquals("message.void_reclaimer.helper.watch.rocks", WatchWarnings.key(Kind.ROCKS, 2));
        assertEquals("message.void_reclaimer.helper.watch.rocks", WatchWarnings.key(Kind.ROCKS, 40));
    }

    @Test
    void theWeatherLinesKeepTheirKeyWhateverTheRockCount() {
        for (Kind kind : Kind.values()) {
            if (kind != Kind.ROCKS) {
                assertEquals("message.void_reclaimer.helper.watch." + kind.name().toLowerCase(java.util.Locale.ROOT), WatchWarnings.key(kind, 1),
                        kind + " is not about rocks");
            }
        }
    }

    @Test
    void bothRockLinesAreInTheLangFileAndTheSingularReadsThePadByPosition() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String one = lang.get(WatchWarnings.key(Kind.ROCKS, 1)).getAsString();
        String many = lang.get(WatchWarnings.key(Kind.ROCKS, 2)).getAsString();
        assertEquals("Watch drone at %1$s: 1 rock on course", one);
        assertTrue(many.contains("%s rocks on course"), "the plural line takes the count");
    }
}
