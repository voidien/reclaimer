package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The Fabricator screen's two switches say what the block is set to and, in a tooltip, what a click does: every mode of {@link PayFrom}
 * and {@link OutputTo} has both lines, so a mode added later cannot show a raw key on the screen.
 */
class FabricatorSwitchLangTest {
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
    void everyModeOfTheTwoSwitchesHasItsWordsAndItsTooltip() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (PayFrom mode : PayFrom.values()) {
            for (String key : new String[] {"pay." + mode.getSerializedName(), "pay.tip." + mode.getSerializedName()}) {
                assertTrue(lang.has("screen.void_reclaimer.fabricator." + key), "no line for " + key);
            }
        }
        for (OutputTo mode : OutputTo.values()) {
            for (String key : new String[] {"output." + mode.getSerializedName(), "output.tip." + mode.getSerializedName()}) {
                assertTrue(lang.has("screen.void_reclaimer.fabricator." + key), "no line for " + key);
            }
        }
    }

    @Test
    void theStorageTabHasItsWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : new String[] {"storage", "storage.empty", "storage.count", "storage.take", "storage.take_one", "storage.take_quick", "storage.put", "storage.more"}) {
            assertTrue(lang.has("screen.void_reclaimer.fabricator." + key), "no line for " + key);
        }
    }

    @Test
    void thePatternsTabAndItsStarsHaveTheirWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : new String[] {"patterns", "patterns.empty", "pattern.save", "pattern.forget", "pattern.off", "pattern.full", "pattern.unread"}) {
            assertTrue(lang.has("screen.void_reclaimer.fabricator." + key), "no line for " + key);
        }
    }

    @Test
    void aTooltipSaysWhatAClickDoes() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (PayFrom mode : PayFrom.values()) {
            String tip = lang.get("screen.void_reclaimer.fabricator.pay.tip." + mode.getSerializedName()).getAsString();
            assertTrue(tip.contains("\nClick to"), "the pay tooltip of " + mode + " does not say what a click does: " + tip);
        }
        for (OutputTo mode : OutputTo.values()) {
            String tip = lang.get("screen.void_reclaimer.fabricator.output.tip." + mode.getSerializedName()).getAsString();
            assertTrue(tip.contains("\nClick to"), "the output tooltip of " + mode + " does not say what a click does: " + tip);
        }
    }
}
