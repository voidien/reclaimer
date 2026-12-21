package com.voidreclaimer.fabricator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The line a refused queue is told with ({@link Fabricator#refusalKey}): from afar a Fabricator set to pay from the body has nothing to pay
 * with, and says so rather than "missing items" ({@code n1117i-far-body-pay-line}).
 */
class FabricatorRefusalTest {
    private static final Path LANG = root().resolve("src/generated/resources/assets/void_reclaimer/lang/en_us.json");

    /** The repository's root, whatever folder the test task runs in: the build's `test` task does not run in it, `fastTest` does. */
    private static Path root() {
        Path path = Path.of("").toAbsolutePath();
        while (!Files.exists(path.resolve("CLAUDE.md"))) {
            path = path.getParent();
        }
        return path;
    }

    private static final String MISSING = "message.void_reclaimer.fabricator.missing_items";

    @Test
    void aJobFromAfarAtAFabricatorThatPaysFromTheBodyIsToldWhy() {
        assertEquals(Fabricator.FAR_PAY_BODY, Fabricator.refusalKey(FabricatorRules.Result.MISSING_ITEMS, true, PayFrom.BODY));
    }

    @Test
    void everyOtherCaseKeepsItsOwnLine() {
        for (PayFrom pay : PayFrom.values()) {
            for (boolean far : new boolean[] {false, true}) {
                if (far && pay == PayFrom.BODY) {
                    continue;
                }
                assertEquals(MISSING, Fabricator.refusalKey(FabricatorRules.Result.MISSING_ITEMS, far, pay), "far " + far + " pay " + pay);
            }
        }
        // By hand at the block the body does pay, so "missing items" is still true there.
        assertEquals(MISSING, Fabricator.refusalKey(FabricatorRules.Result.MISSING_ITEMS, false, PayFrom.BODY));
        // Only the missing-items refusal is about what pays; a full queue from afar is a full queue whatever pays.
        for (FabricatorRules.Result why : FabricatorRules.Result.values()) {
            if (why != FabricatorRules.Result.MISSING_ITEMS) {
                assertEquals("message.void_reclaimer.fabricator." + why.name().toLowerCase(java.util.Locale.ROOT),
                        Fabricator.refusalKey(why, true, PayFrom.BODY), "why " + why);
            }
        }
    }

    /** The tree panel and the action bar tell a tree that can't be planned with the same rule ({@code t1120d-far-tree-panel-line}). */
    @Test
    void aTreeThatCantBePlannedFromAfarAtAFabricatorThatPaysFromTheBodyIsToldWhy() {
        TreePlanner.Result noPattern = new TreePlanner.Result.NoPattern("minecraft:oak_planks", 2);
        assertTrue(Fabricator.farBodyPays(noPattern, true, PayFrom.BODY));
        for (PayFrom pay : PayFrom.values()) {
            for (boolean far : new boolean[] {false, true}) {
                if (far && pay == PayFrom.BODY) {
                    continue;
                }
                assertFalse(Fabricator.farBodyPays(noPattern, far, pay), "far " + far + " pay " + pay);
            }
        }
        // A loop, a tree too big and a bad request are what they say whatever pays.
        for (TreePlanner.Result why : java.util.List.of(new TreePlanner.Result.Cycle("minecraft:chest"), new TreePlanner.Result.TooBig(9),
                new TreePlanner.Result.BadRequest())) {
            assertFalse(Fabricator.farBodyPays(why, true, PayFrom.BODY), "why " + why);
        }
    }

    /**
     * A tree short of an item a recipe in the list makes says the star saves its pattern; short of one no recipe in the list makes
     * (Andesite Casing, made by hand with Create) it says this Fabricator can't make it, since there is no row to star
     * ({@code n1220c-da-fab-tree-not-made}).
     */
    @Test
    void aTreeShortOfAnItemNoRecipeMakesSaysSoNotTheStar() throws IOException {
        assertEquals(Fabricator.TREE_NO_PATTERN, Fabricator.noPatternKey(true));
        assertEquals(Fabricator.TREE_NOT_MADE, Fabricator.noPatternKey(false));
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        String line = lang.get(Fabricator.TREE_NOT_MADE).getAsString();
        assertFalse(line.contains("star"), "the line for an item no recipe makes sends the player to a star there is none of: " + line);
        assertTrue(line.contains("no recipe"), "the line for an item no recipe makes does not say there is none: " + line);
        assertTrue(line.indexOf("%s") >= 0 && line.indexOf("%s") != line.lastIndexOf("%s"), "the line lost the item or the count: " + line);
        assertTrue(lang.get(Fabricator.TREE_NO_PATTERN).getAsString().contains("star"), "the no-pattern line lost the star");
        String madeBy = lang.get(Fabricator.TREE_MADE_BY).getAsString();
        assertTrue(madeBy.toLowerCase(java.util.Locale.ROOT).contains("no recipe") && !madeBy.contains("star"),
                "the made-by line must say there is no recipe here and no star: " + madeBy);
        assertEquals(3, madeBy.split("%s", -1).length - 1, "the made-by line names the item, the count and the way: " + madeBy);
    }

    @Test
    void everyRefusalHasItsLine() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        for (FabricatorRules.Result why : FabricatorRules.Result.values()) {
            if (why != FabricatorRules.Result.QUEUED) {
                assertTrue(lang.has(Fabricator.refusalKey(why, false, PayFrom.BOTH)), "no line for " + why);
            }
        }
        assertTrue(lang.has(Fabricator.FAR_PAY_BODY), "no line for a far job paid from the body");
    }
}
