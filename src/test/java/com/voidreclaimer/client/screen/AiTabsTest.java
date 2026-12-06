package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AiTabsTest {
    /** Both AI screens are 320 wide, with 6 px inside the frame on each side. */
    private static final int PANEL = 320;
    /** The terminal's six planned tabs in en_us; "Info/GPS" is not built yet (docs/design/ui.md, "The terminal"). */
    private static final List<String> SIX = List.of("Inventory", "Replicator", "Body", "Codex", "Control", "Info/GPS");
    /** The room the bar has in the narrow panel: 6 px kept each side. */
    private static final int ROOM = PANEL - 2 * AiTabs.SIDE;
    /** Vanilla's advance widths for printable ASCII, from {@code minecraft:textures/font/ascii.png} (the glyph and its 1 px gap). */
    private static final Map<Character, Integer> ADVANCE = advances();

    private static Map<Character, Integer> advances() {
        Map<Character, Integer> advance = new HashMap<>();
        for (char c = ' '; c <= '~'; c++) {
            advance.put(c, 6);
        }
        for (char c : "!',.:;i|".toCharArray()) {
            advance.put(c, 2);
        }
        for (char c : "`l".toCharArray()) {
            advance.put(c, 3);
        }
        for (char c : " \"()*I[]t{}".toCharArray()) {
            advance.put(c, 4);
        }
        for (char c : "<>fk".toCharArray()) {
            advance.put(c, 5);
        }
        for (char c : "@~".toCharArray()) {
            advance.put(c, 7);
        }
        return advance;
    }

    /** {@code text}'s width in the game's font; a character outside printable ASCII fails the test. */
    private static int width(String text) {
        int width = 0;
        for (char c : text.toCharArray()) {
            Integer advance = ADVANCE.get(c);
            if (advance == null) {
                throw new IllegalArgumentException("no width known for '" + c + "' in \"" + text + "\"");
            }
            width += advance;
        }
        return width;
    }

    /** {@code text} 40% longer, as {@code tools/client-test/pseudo_locale.py} makes it: letters spread along it doubled. */
    private static String longer(String text) {
        int extra = (int) Math.ceil(text.length() * 0.4);
        List<Integer> letters = new ArrayList<>();
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetter(text.charAt(i))) {
                letters.add(i);
            }
        }
        int[] repeats = new int[text.length()];
        for (int k = 0; k < extra; k++) {
            repeats[letters.get(k * letters.size() / extra)]++;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            out.append(String.valueOf(text.charAt(i)).repeat(1 + repeats[i]));
        }
        return out.toString();
    }

    /** Every tab of {@code widths} ends inside the panel, and its label, as KitButton draws it (LabelFit), ends inside its tab. */
    private static void assertEveryLabelEndsInsideThePanel(List<String> labels, int[] widths) {
        AiTabs.Bar bar = AiTabs.Bar.of(widths);
        assertTrue(bar.end() <= PANEL - AiTabs.SIDE, "the bar ends at " + bar.end() + " in a panel " + PANEL + " wide");
        for (int i = 0; i < labels.size(); i++) {
            assertTrue(widths[i] > 0, labels.get(i) + " has no tab");
            int room = widths[i] - 2 * KitButton.EDGE;
            LabelFit fit = LabelFit.of(width(labels.get(i)), room);
            assertTrue(fit.textRoom() * fit.scale() <= room, labels.get(i) + " runs out of its tab");
        }
    }

    @Test
    void allSixPlannedTabsFitAtTheirLabelsWidthWithoutCutting() {
        int[] widths = AiTabs.widths(SIX, AiTabsTest::width, ROOM);
        for (int i = 0; i < SIX.size(); i++) {
            assertEquals(width(SIX.get(i)) + AiTabs.PAD, widths[i], SIX.get(i) + ": its label's width and the room round it");
        }
        assertEveryLabelEndsInsideThePanel(SIX, widths);
    }

    @Test
    void aLongerTranslationSqueezesTheTabsThenCutsTheLongestAndKeepsItWholeForTheTooltip() {
        List<String> longer = SIX.stream().map(AiTabsTest::longer).toList();
        assertTrue(longer.get(0).length() >= Math.ceil(SIX.get(0).length() * 1.4), longer.get(0));
        int[] widths = AiTabs.widths(longer, AiTabsTest::width, ROOM);
        assertEveryLabelEndsInsideThePanel(longer, widths);
        int widest = Arrays.stream(widths).max().orElseThrow();
        boolean anyCut = false;
        for (int i = 0; i < longer.size(); i++) {
            int label = width(longer.get(i));
            assertTrue(widths[i] <= label + AiTabs.TIGHT_PAD, longer.get(i) + ": the room round the labels goes first");
            assertTrue(widths[i] == widest || widths[i] == label + AiTabs.TIGHT_PAD,
                    longer.get(i) + ": only the longest tabs are narrowed, all to one width");
            if (LabelFit.of(label, widths[i] - 2 * KitButton.EDGE).cut()) {
                anyCut = true;
                // KitButton reads a cut label whole under the mouse from its message, which AiTabs gives as the whole label.
                assertEquals(widest, widths[i], longer.get(i) + " is cut but is not one of the longest");
            }
        }
        assertTrue(anyCut, "at 1.4x the six tabs fit 308 px only by cutting the longest");
        assertTrue(widths[AiTabs.BODY] == width(longer.get(AiTabs.BODY)) + AiTabs.TIGHT_PAD, "the shortest keeps its whole label");
    }

    @Test
    void labelsJustTooWideForTheirRoomSqueezeTheRoomBeforeAnyIsCut() {
        // Room for 6 px round each label and 3 px to spare: each tab keeps the most room that fits all six, the same for every one.
        int room = SIX.stream().mapToInt(AiTabsTest::width).sum() + 5 * AiTabs.GAP + 6 * (AiTabs.TIGHT_PAD + 2) + 3;
        int[] widths = AiTabs.widths(SIX, AiTabsTest::width, room);
        for (int i = 0; i < SIX.size(); i++) {
            assertEquals(width(SIX.get(i)) + AiTabs.TIGHT_PAD + 2, widths[i], SIX.get(i) + ": squeezed, not cut");
        }
        assertTrue(Arrays.stream(widths).sum() + 5 * AiTabs.GAP <= room);
    }

    @Test
    void theFourBuiltTabsFitTheNarrowPanelAtTheirLabelsWidth() {
        List<String> four = SIX.subList(0, 4);
        int[] widths = AiTabs.widths(four, AiTabsTest::width, ROOM);
        assertEquals(width("Inventory") + AiTabs.PAD, widths[AiTabs.INVENTORY]);
        assertEquals(width("Codex") + AiTabs.PAD, widths[AiTabs.CODEX]);
        assertEveryLabelEndsInsideThePanel(four, widths);
    }

    @Test
    void theTabsSitInOrderWithoutTouching() {
        AiTabs.Bar bar = AiTabs.Bar.of(AiTabs.widths(SIX, AiTabsTest::width, ROOM));
        for (int i = 1; i < SIX.size(); i++) {
            assertEquals(bar.x(i - 1) + bar.width(i - 1) + AiTabs.GAP, bar.x(i));
        }
        assertEquals(6, bar.x(AiTabs.INVENTORY), "the bar starts where the panel's content does");
    }

    @Test
    void chipsShareTheRowWhenADatapackAddsMany() {
        int room = PANEL - 12;
        assertEquals(AiTabs.CHIP_MOST, AiTabs.chipWidth(5, room), "the five built-in categories at their widest");
        for (int count = 1; count <= 20; count++) {
            int width = AiTabs.chipWidth(count, room);
            assertTrue(count * width + (count - 1) * AiTabs.GAP <= room, count + " chips of " + width + " overflow");
        }
    }
    @Test
    void kOpensTheTabLastClosedOnAndIgnoresNoTab() {
        AiTabs.closedOn(AiTabs.CODEX);
        assertEquals(AiTabs.CODEX, AiTabs.last());
        AiTabs.closedOn(AiTabs.INVENTORY);
        assertEquals(AiTabs.INVENTORY, AiTabs.last());
        AiTabs.closedOn(AiTabs.BODY);
        AiTabs.closedOn(-1);
        AiTabs.closedOn(AiTabs.CONTROL + 1);
        assertEquals(AiTabs.BODY, AiTabs.last(), "a tab that isn't one is not remembered");
        AiTabs.closedOn(AiTabs.CONTROL);
        assertEquals(AiTabs.CONTROL, AiTabs.last(), "K opens the terminal on Control after it closed there");
        assertEquals(AiTabs.Target.CONTROL, AiTabs.route(AiTabs.last()));
        AiTabs.closedOn(AiTabs.INVENTORY);
    }

    @Test
    void aTabsKeyClosesFromItsOwnTabAndOpensFromAnother() {
        for (int key = AiTabs.INVENTORY; key <= AiTabs.CONTROL; key++) {
            for (int open = AiTabs.INVENTORY; open <= AiTabs.CONTROL; open++) {
                assertEquals(key == open, AiTabs.closes(key, open), "key " + key + " on tab " + open);
            }
        }
        assertFalse(AiTabs.closes(AiTabs.BODY, AiTabs.REPLICATOR));
    }

    @Test
    void eachTabRoutesToItsOwnTarget() {
        assertEquals(AiTabs.Target.INVENTORY, AiTabs.route(AiTabs.INVENTORY));
        assertEquals(AiTabs.Target.REPLICATOR, AiTabs.route(AiTabs.REPLICATOR));
        assertEquals(AiTabs.Target.BODY, AiTabs.route(AiTabs.BODY));
        assertEquals(AiTabs.Target.CODEX, AiTabs.route(AiTabs.CODEX));
        assertEquals(AiTabs.Target.CONTROL, AiTabs.route(AiTabs.CONTROL));
    }

    @Test
    void theControlTabOpensItsOwnScreenAndIsNoReplicatorTab() {
        assertInstanceOf(ControlScreen.class, AiTabs.screen(AiTabs.Target.CONTROL));
        assertThrows(IllegalStateException.class, () -> AiTabs.Target.CONTROL.start(), "Control is no Replicator tab");
        assertThrows(IllegalStateException.class, () -> AiTabs.screen(AiTabs.Target.INVENTORY), "each caller opens the Inventory its own way");
    }

    @Test
    void aNumberThatIsNoTabThrowsInsteadOfOpeningTheReplicator() {
        assertThrows(IllegalArgumentException.class, () -> AiTabs.route(-1));
        assertThrows(IllegalArgumentException.class, () -> AiTabs.route(AiTabs.CONTROL + 1));
    }

    @Test
    void eachReplicatorTabStartsTheReplicatorsScreenOnItself() {
        assertEquals(ReplicatorScreen.Start.RECIPES, AiTabs.route(AiTabs.REPLICATOR).start());
        assertEquals(ReplicatorScreen.Start.BODY, AiTabs.route(AiTabs.BODY).start());
        assertEquals(ReplicatorScreen.Start.CODEX, AiTabs.route(AiTabs.CODEX).start());
        assertThrows(IllegalStateException.class, () -> AiTabs.route(AiTabs.INVENTORY).start(), "the Inventory is no Replicator tab");
    }

    /** Every tab the bar adds is in kit 3's thin look on every screen that has the bar, not kit 2's picture squeezed to 14 px. */
    @Test
    void everyTabTheBarAddsIsThin() {
        List<KitButton> tabs = new ArrayList<>();
        AiTabs.add(button -> {
            tabs.add(button);
            return button;
        }, label -> label.length() * 6, 0, 0, PANEL, () -> AiTabs.INVENTORY, index -> { });
        assertEquals(5, tabs.size(), "the five built tabs");
        assertTrue(tabs.stream().allMatch(KitButton::isThin), "every tab in the thin look");
    }
}
