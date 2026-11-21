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

    @Test
    void theKeepPanelAndItsGridButtonHaveTheirWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : new String[] {"keep", "keep.tip", "keep.label", "keep.stop", "keep.none", "keep.holds", "keep.stocked", "keep.making", "keep.ready",
                "keep.off", "keep.full"}) {
            assertTrue(lang.has("screen.void_reclaimer.fabricator." + key), "no line for " + key);
        }
    }

    /** A short order says why it waits: every reason a check can give but QUEUED (which the panel words as "ready") has a line. */
    @Test
    void everyReasonAnOrderCanBeShortForHasAWord() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (FabricatorRules.Result result : FabricatorRules.Result.values()) {
            if (result != FabricatorRules.Result.QUEUED) {
                String key = "screen.void_reclaimer.fabricator.keep.why." + result.name().toLowerCase(java.util.Locale.ROOT);
                assertTrue(lang.has(key), "no line for " + key);
            }
        }
    }

    @Test
    void theOrdersTabHasItsWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (String key : new String[] {"orders", "orders.empty", "orders.hint"}) {
            assertTrue(lang.has("screen.void_reclaimer.fabricator." + key), "no line for " + key);
        }
    }

    /**
     * A tree that fails for want of a saved pattern says how to save one, since a new player has none and the row's tooltip invites the
     * right-click (first-hour pass, 2026-11-21): it names the star, and its count reads for one as for many ("1 short", not "1 are short").
     */
    @Test
    void aTreeWithNoPatternSaysTheStarSavesOne() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String line = lang.get("message.void_reclaimer.fabricator.tree.no_pattern").getAsString();
        assertTrue(line.contains("star"), "the no-pattern line does not say the star saves a pattern: " + line);
        assertTrue(!line.contains(" are ") && !line.contains(" is "), "the no-pattern line's count takes a verb, wrong for one or for many: " + line);
        assertTrue(line.indexOf("%s") >= 0 && line.indexOf("%s") != line.lastIndexOf("%s"), "the no-pattern line lost the item or the count: " + line);
    }
}
