package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The Replicator screen's list rows for the keyboard and the narrator (UI 4.4a to f). How to choose one is vanilla's line, so it isn't here. */
class RecipeRowsTest {
    private static JsonObject lang;

    @BeforeAll
    static void readLang() throws Exception {
        try (Reader in = new InputStreamReader(RecipeRowsTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    @Test
    void aDesignRowSaysItsNameWhetherItIsNewItsCostAndWhereItIs() {
        List<Component> cost = List.of(Component.translatable(RecipeRows.COST, 10, Component.literal("Metallic")),
                Component.translatable(RecipeRows.COST, 4, Component.literal("Ice")));
        assertEquals("Mechanical Drill. New design, 10 Metallic, 4 Ice, 6 seconds. Design 3 of 12",
                english(RecipeRows.narration(2, 12, Component.literal("Mechanical Drill"), true, cost, 6, Component.empty())));
        assertEquals("Dust Sensor, 2 seconds. Design 1 of 1",
                english(RecipeRows.narration(0, 1, Component.literal("Dust Sensor"), false, List.of(), 2, Component.empty())));
        assertEquals("Dust Sensor, 1 second. Design 1 of 1",
                english(RecipeRows.narration(0, 1, Component.literal("Dust Sensor"), false, List.of(), 1, Component.empty())));
    }

    @Test
    void aLockedRowSaysWhatUnlocksItNotQuestionMarks() {
        String line = english(RecipeRows.narration(11, 12, null, true, List.of(), 0, Component.literal("Fly into a dust cloud")));
        assertEquals("Locked. Fly into a dust cloud. Design 12 of 12", line);
        assertFalse(line.contains("???"), line);
    }

    @Test
    void aJournalRowSaysItsTitleThenWhereItIs() {
        assertEquals("Hint: Thrust. Entry 7 of 9", english(RecipeRows.journal(6, 9, Component.literal("Hint: Thrust"))));
    }

    @Test
    void aFabricatorRowSaysItsTooltipThenWhetherItCanBeMadeThenWhereItIs() {
        List<Component> lines = List.of(Component.literal("Iron Pickaxe"), Component.literal("3 x Iron Ingot (you have 1)"),
                Component.literal("Each job: 40 energy, 2 s"));
        assertEquals("Iron Pickaxe, 3 x Iron Ingot (you have 1), Each job: 40 energy, 2 s. You haven't what this takes. Recipe 4 of 30",
                english(RecipeRows.fabricator(3, 30, lines, false)));
        assertEquals("Iron Pickaxe, 3 x Iron Ingot (you have 1), Each job: 40 energy, 2 s. Recipe 1 of 30",
                english(RecipeRows.fabricator(0, 30, lines, true)));
    }

    @Test
    void theArrowsScrollOnlyPastTheVisibleEnds() {
        // Five rows show of twelve.
        assertEquals(1, RecipeRows.scrollAfter(4, 0, 5, 12, true), "down from the last row scrolls on");
        assertEquals(7, RecipeRows.scrollAfter(4, 7, 5, 12, true), "not past the last design");
        assertEquals(3, RecipeRows.scrollAfter(2, 3, 5, 12, true), "a middle row moves the focus instead");
        assertEquals(2, RecipeRows.scrollAfter(0, 3, 5, 12, false), "up from the first row scrolls back");
        assertEquals(0, RecipeRows.scrollAfter(0, 0, 5, 12, false), "not before the first design");
        assertEquals(0, RecipeRows.scrollAfter(2, 0, 5, 3, true), "a short list never scrolls");
        // The Journal shows four logs of nine.
        assertEquals(5, RecipeRows.scrollAfter(3, 4, 4, 9, true), "the Journal scrolls on to its last log");
        assertEquals(5, RecipeRows.scrollAfter(3, 5, 4, 9, true), "and no further");
    }

    @Test
    void theReplicateBindingQueuesAndCtrlKeypadEnterOnlyWhileItIsUnchanged() {
        int enter = org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER;
        int keypad = org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER;
        assertTrue(RecipeRows.replicateKey(true, true, enter, true), "the binding's own press");
        assertTrue(RecipeRows.replicateKey(true, false, org.lwjgl.glfw.GLFW.GLFW_KEY_Y, false), "a key the player bound it to");
        assertTrue(RecipeRows.replicateKey(false, true, keypad, true), "Ctrl and the keypad's Enter while it is Ctrl+Enter");
        assertFalse(RecipeRows.replicateKey(false, false, keypad, true), "not once the player bound another key");
        assertFalse(RecipeRows.replicateKey(false, true, keypad, false), "the keypad's Enter alone only chooses");
        assertFalse(RecipeRows.replicateKey(false, true, enter, false), "plain Enter only chooses");
        assertFalse(RecipeRows.replicateKey(false, true, org.lwjgl.glfw.GLFW.GLFW_KEY_R, true), "R closes the screen");
    }

    @Test
    void theFocusMovesWithItsRecipeWhenTheListSortsAgain() {
        // Six rows show of thirty: the Fabricator's list.
        assertEquals(new RecipeRows.Place(8, 2), RecipeRows.follow(10, 2, 6, 30), "the same row, the list scrolled under it");
        assertEquals(new RecipeRows.Place(0, 1), RecipeRows.follow(1, 4, 6, 30), "near the top the list can't scroll back far enough");
        assertEquals(new RecipeRows.Place(24, 5), RecipeRows.follow(29, 0, 6, 30), "near the end the row moves down instead");
        assertEquals(new RecipeRows.Place(0, 3), RecipeRows.follow(3, 0, 6, 4), "a short list never scrolls");
    }

    @Test
    void aQueuedJobSaysWhatItMakesHowFarAlongAndWhereItIs() {
        assertEquals("Iron Axe: 40% made. Job 1 of 3", english(RecipeRows.job(0, 3, Component.literal("Iron Axe"), 0.404f)));
        assertEquals("4 Iron Plate: 0% made. Job 3 of 3", english(RecipeRows.job(2, 3, Component.literal("4 Iron Plate"), 0f)));
        assertEquals("Iron Axe: 100% made. Job 1 of 1", english(RecipeRows.job(0, 1, Component.literal("Iron Axe"), 1.2f)), "never past 100%");
    }

    @Test
    void deleteOrBackspaceCancelsAJobAndEnterDoesNot() {
        assertTrue(RecipeRows.cancels(org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE));
        assertTrue(RecipeRows.cancels(org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE));
        assertFalse(RecipeRows.cancels(org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER), "a stray Enter can't lose a job's progress");
        assertFalse(RecipeRows.cancels(org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER));
        assertFalse(RecipeRows.cancels(org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE));
    }

    @Test
    void aWaitingJobMovesOnePlaceButNeverInFrontOfTheRunningOne() {
        // Four jobs; job 0 is being made.
        assertEquals(2, RecipeRows.moveTo(1, 4, true), "down one place");
        assertEquals(1, RecipeRows.moveTo(2, 4, false), "up one place");
        assertEquals(-1, RecipeRows.moveTo(1, 4, false), "not in front of the running job");
        assertEquals(-1, RecipeRows.moveTo(0, 4, true), "the running job never moves");
        assertEquals(-1, RecipeRows.moveTo(3, 4, true), "not past the last job");
        assertEquals(-1, RecipeRows.moveTo(4, 4, false), "a place with no job");
    }

    @Test
    void aSocketRowSaysTheSocketItsSectionAndWhereItIsThenWhetherItsDetailsShow() {
        assertEquals("Hips: Basic Hips. Socket 2 of 9",
                english(RecipeRows.socket(1, 9, Component.literal("Hips"), Component.literal("Basic Hips"), false)));
        assertEquals("Left arm: No section installed. Socket 9 of 9. Details shown",
                english(RecipeRows.socket(8, 9, Component.literal("Left arm"), Component.translatable("body.void_reclaimer.empty_socket"), true)));
    }

    @Test
    void aPartPlaceSaysWhatEnterDoesThenWhereItIs() {
        assertEquals("Tool mount: Mining Drill. Part 1 of 5",
                english(RecipeRows.mount(0, 5, Component.literal("Tool"), Component.literal("Mining Drill"), false)));
        assertEquals("Sensor mount: empty. Its modules listed. Part 2 of 5",
                english(RecipeRows.mount(1, 5, Component.literal("Sensor"), null, true)));
        assertEquals("Install Basic Hips. Part 3 of 5", english(RecipeRows.install(2, 5, Component.literal("Basic Hips"), null)));
        assertEquals("Colossus Hips. Too heavy for this frame. Part 4 of 5",
                english(RecipeRows.install(3, 5, Component.literal("Colossus Hips"), Component.literal("Too heavy for this frame"))));
        assertEquals("Queue Dust Sensor in the Replicator. Part 5 of 5", english(RecipeRows.queue(4, 5, Component.literal("Dust Sensor"))));
    }

    /** A kit is drawn as its first part, so the tooltip's last line names the kit and counts its parts; one part needs no name. */
    @Test
    void aKitInTheQueueRowIsNamedAsAKit() {
        assertEquals("Click to queue in the Replicator", english(RecipeRows.queueHint(Component.literal("Colossus Torso"), 1)));
        assertEquals("Click to queue the Colossus Core Kit: 3 parts", english(RecipeRows.queueHint(Component.literal("Colossus Core Kit"), 3)));
        assertEquals("Queue Colossus Core Kit in the Replicator. Part 2 of 8", english(RecipeRows.queue(1, 8, Component.literal("Colossus Core Kit"))));
    }

    /** {@code text} in English, from our lang file; a key it lacks fails the test. */
    private static String english(Component text) {
        StringBuilder out = new StringBuilder();
        if (text.getContents() instanceof TranslatableContents translatable) {
            Object[] args = Arrays.stream(translatable.getArgs()).map(arg -> arg instanceof Component part ? english(part) : String.valueOf(arg)).toArray();
            assertNotNull(lang.get(translatable.getKey()), translatable.getKey() + " has no English line");
            out.append(String.format(lang.get(translatable.getKey()).getAsString(), args));
        } else if (text.getContents() instanceof PlainTextContents plain) {
            out.append(plain.text());
        }
        for (Component sibling : text.getSiblings()) {
            out.append(english(sibling));
        }
        return out.toString();
    }

    @Test
    void aSecondCancelInsideTheGapIsDropped() {
        assertFalse(RecipeRows.cancelTooSoon(RecipeRows.NO_CANCEL, 0), "the first cancel was dropped");
        assertFalse(RecipeRows.cancelTooSoon(RecipeRows.NO_CANCEL, Long.MIN_VALUE + 1), "the first cancel was dropped near the clock's start");
        assertTrue(RecipeRows.cancelTooSoon(1_000, 1_150), "a double-click's second cancel went through");
        assertTrue(RecipeRows.cancelTooSoon(1_000, 1_000 + RecipeRows.CANCEL_GAP_MS - 1), "a cancel just inside the gap went through");
        assertFalse(RecipeRows.cancelTooSoon(1_000, 1_000 + RecipeRows.CANCEL_GAP_MS), "a cancel after the gap was dropped");
        assertFalse(RecipeRows.cancelTooSoon(1_000, 900), "a clock that went back held cancels off");
    }

    /** A searched Fabricator list puts a whole-word match first: "press" finds the Mechanical Press before five Pressure Plates. */
    @Test
    void aWholeWordMatchRanksFirst() {
        assertEquals(2, RecipeRows.searchRank("mechanical press", "press"), "the press is not a whole-word match for press");
        assertEquals(4, RecipeRows.searchRank("oak pressure plate", "press"), "a pressure plate ranks with the press");
        assertEquals(0, RecipeRows.searchRank("press", "press"), "the whole name is not the name");
        assertEquals(0, RecipeRows.searchRank("andesite alloy", "andesite alloy"), "two words typed are not matched whole");
        assertEquals(2, RecipeRows.searchRank("micro-alloy sheet", "alloy"), "a word after a hyphen is not whole");
        assertEquals(2, RecipeRows.searchRank("compressor press", "press"), "a later whole word was missed after a part-word match");
        assertEquals(4, RecipeRows.searchRank("mechanical press", "pres"), "part of a word inside ranks as a whole word");
        assertEquals(4, RecipeRows.searchRank("mechanical press", ""), "an empty search ranks rows apart");
        List<String> names = new java.util.ArrayList<>(List.of("oak pressure plate", "mechanical press", "birch pressure plate"));
        names.sort(java.util.Comparator.<String>comparingInt(name -> RecipeRows.searchRank(name, "press")).thenComparing(name -> name));
        assertEquals(List.of("mechanical press", "birch pressure plate", "oak pressure plate"), names);
    }

    /**
     * The name that is the search comes first, then names starting with it, then the rest, each group in its old order (playthrough of
     * 2026-12-20, n1220c-da-fab-search-exact-first): "shaft" put Shaft fourth and "iron nugget" put Cast Iron Nugget first.
     */
    @Test
    void theNameThatIsTheSearchRanksFirst() {
        assertEquals(1, RecipeRows.searchRank("shaft x", "shaft"), "a name starting with the whole word does not rank next");
        assertEquals(1, RecipeRows.searchRank("iron nugget block", "iron nugget"), "a name starting with two whole words does not rank next");
        assertEquals(3, RecipeRows.searchRank("shafting", "shaft"), "a name starting with part of a word ranks with whole words");
        assertEquals(List.of("shaft", "auger shaft", "gantry shaft"),
                searched(List.of("auger shaft", "gantry shaft", "shaft"), "shaft"), "Shaft was not first for shaft");
        assertEquals(List.of("iron nugget", "cast iron nugget"),
                searched(List.of("cast iron nugget", "iron nugget"), "iron nugget"), "Iron Nugget was not first for iron nugget");
        assertEquals(List.of("shaft", "shaft gear", "auger shaft", "gantry shaft", "shafting", "camshafts"),
                searched(List.of("camshafts", "auger shaft", "shafting", "shaft gear", "gantry shaft", "shaft"), "shaft"),
                "the groups are out of order, or a group lost its old order");
        List<String> old = List.of("gantry shaft", "shaft", "auger shaft", "cast iron nugget");
        assertEquals(old, searched(old, ""), "an empty search changed the order");
    }

    /** The rows a search keeps, sorted by {@link RecipeRows#searchRank} alone, a stable sort, as the Fabricator's sort does first. */
    private static List<String> searched(List<String> rows, String typed) {
        List<String> kept = new java.util.ArrayList<>(rows.stream().filter(name -> name.contains(typed)).toList());
        kept.sort(java.util.Comparator.comparingInt(name -> RecipeRows.searchRank(name, typed)));
        return kept;
    }
}
