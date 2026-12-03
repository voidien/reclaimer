package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.probe.ProbeMenu;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The Probe Launcher's screen: each aim box has a label that fits over it and shows a whole coordinate, and the stats say what their numbers are. */
class ProbeLabelsTest {
    @Test
    void eachBoxHasALabelThatFitsOverIt() throws Exception {
        JsonObject lang = lang();
        for (int axis = 0; axis < 3; axis++) {
            String label = lang.get(ProbeScreen.AXIS + axis).getAsString();
            assertTrue(!label.isBlank(), "the box for axis " + axis + " has no label");
            assertTrue(HudShortFormsTest.width(label) <= ProbeScreen.boxWidth(axis),
                    "\"" + label + "\" is " + HudShortFormsTest.width(label) + " px, wider than its " + ProbeScreen.boxWidth(axis) + " px box");
        }
    }

    /**
     * A box draws its text 4 px in from each side, so it shows whole only what fits in its width less 8: X and Z up to "-29999999", the world
     * border, and Y down to deep space's floor. At 38 px each, "-268150" showed as "68150"; at 59, "-29999999" lost its sign (L146).
     */
    @Test
    void eachBoxShowsAWholeCoordinate() {
        String[] longest = {"-29999999", "-2032", "-29999999"};
        for (int axis = 0; axis < 3; axis++) {
            int room = ProbeScreen.boxWidth(axis) - 8;
            assertTrue(HudShortFormsTest.width(longest[axis]) <= room,
                    "\"" + longest[axis] + "\" is " + HudShortFormsTest.width(longest[axis]) + " px, wider than the " + room + " px inside axis " + axis + "'s box");
        }
    }

    /** The three boxes stand side by side in their row, apart, from the panel's left inner edge to its right one, with the Aim button out of it. */
    @Test
    void theBoxesFillTheirRow() {
        for (int axis = 1; axis < 3; axis++) {
            assertTrue(ProbeScreen.boxX(axis) > ProbeScreen.boxX(axis - 1) + ProbeScreen.boxWidth(axis - 1), "box " + axis + " meets the one before it");
        }
        assertTrue(ProbeScreen.boxX(2) + ProbeScreen.boxWidth(2) <= ProbeScreen.WIDTH - ProbeScreen.BOX_X, "the Z box runs past the panel's inner edge");
        assertTrue(ProbeScreen.AIM_BUTTON_Y + 14 <= ProbeScreen.LABEL_Y, "the Aim button reaches down into the boxes' labels");
    }

    /** The wider panel keeps the player's inventory in its middle; Map, Aim and Fire stand in their column right of INPUT, Blind in the title row. */
    @Test
    void theInventoryStandsInTheMiddleAndTheButtonsAtTheRight() {
        int left = ProbeMenu.INVENTORY_X - 1;
        int right = ProbeScreen.WIDTH - (left + 9 * ProbeMenu.STEP);
        assertEquals(left, right, "the inventory stands " + left + " px from the panel's left side and " + right + " px from its right");
        assertTrue(ProbeScreen.BUTTON_X >= ProbeScreen.BUTTONS_LEFT + 2 && ProbeScreen.BUTTON_X + ProbeScreen.BUTTON_WIDTH <= ProbeScreen.RIGHT - 2,
                "the buttons stand inside their column");
        for (int y : new int[] {ProbeScreen.MAP_Y, ProbeScreen.AIM_BUTTON_Y, ProbeScreen.FIRE_Y}) {
            assertTrue(y >= ProbeScreen.PANES_TOP + 2 && y + 14 <= ProbeScreen.INPUT_BOTTOM - 2, "a button at " + y + " leaves its column");
        }
        assertTrue(ProbeScreen.AIM_BUTTON_Y >= ProbeScreen.MAP_Y + 14 && ProbeScreen.FIRE_Y >= ProbeScreen.AIM_BUTTON_Y + 14, "two buttons overlap");
        assertEquals(ProbeScreen.WIDTH - 8, ProbeScreen.BLIND_X + ProbeScreen.BUTTON_WIDTH, "Blind against the title row's right edge");
        assertTrue(ProbeScreen.BLIND_Y + ProbeScreen.BLIND_HEIGHT <= ProbeScreen.STRIP_Y, "Blind reaches down into the strip");
    }

    /** The machine standard: the strip under the title, INPUT round the slots, the aim pane round the stats and boxes, the inventory under it all. */
    @Test
    void everythingStandsInItsPane() {
        assertTrue(ProbeScreen.STRIP_Y + StatusStrip.HEIGHT <= ProbeScreen.PANES_TOP, "the strip runs into the panes");
        int lastCoilRow = ProbeMenu.COILS_Y + (ProbeMenu.COIL_ROWS - 1) * ProbeMenu.STEP;
        // A slot is drawn from one pixel above and left of its place, 18 px square.
        assertTrue(ProbeMenu.PAYLOAD_Y - 1 >= ProbeScreen.PANES_TOP + 2, "the payload's slot leaves INPUT at the top");
        assertTrue(lastCoilRow + 17 <= ProbeScreen.INPUT_BOTTOM - 1, "the coils leave INPUT at the bottom");
        assertTrue(ProbeMenu.SLOT_X + ProbeMenu.COIL_COLUMNS * ProbeMenu.STEP - 1 <= ProbeScreen.INPUT_RIGHT - 1, "the coils leave INPUT at the right");
        assertTrue(ProbeScreen.INPUT_RIGHT < ProbeScreen.BUTTONS_LEFT, "INPUT and the button column overlap");
        assertTrue(ProbeScreen.STATS_Y >= ProbeScreen.AIM_TOP + 2, "the stats leave the aim pane at the top");
        assertTrue(ProbeScreen.STATS_Y + 10 + 9 <= ProbeScreen.LABEL_Y, "the stats run into the boxes' labels");
        assertTrue(ProbeMenu.AIM_Y + 14 <= ProbeScreen.AIM_BOTTOM - 2, "the boxes leave the aim pane");
        assertTrue(ProbeScreen.AIM_BOTTOM < ProbeMenu.INVENTORY_Y - 1, "the aim pane runs into the inventory");
        assertTrue(ProbeMenu.HOTBAR_Y + 18 <= ProbeScreen.HEIGHT, "the hotbar leaves the panel");
        assertTrue(ProbeScreen.HEIGHT <= 236, "a 720p window at GUI scale 3 is 240 tall: " + ProbeScreen.HEIGHT);
    }

    /** The strip says every reason whole, and the ready line with the longest flight: the percent beside its bar gives way first. */
    @Test
    void theStripSaysEveryReasonWhole() throws Exception {
        JsonObject lang = lang();
        // ✓ and ■ are no wider than 9 px in Minecraft's font.
        int wordX = 6 + 9 + 4;
        int room = StatusStrip.wordRoom(wordX, ProbeScreen.WIDTH - 6 - StatusStrip.BAR);
        java.util.List<String> words = new java.util.ArrayList<>();
        words.add(String.format(lang.get("screen.void_reclaimer.probe.ready").getAsString(), 32767));
        for (String why : com.voidreclaimer.probe.ProbeLauncherBlockEntity.WHY_NOT) {
            words.add(lang.get("screen.void_reclaimer.probe." + why).getAsString());
        }
        for (String word : words) {
            assertTrue(HudShortFormsTest.width(word) <= room, "\"" + word + "\" is " + HudShortFormsTest.width(word) + " px, wider than the strip's " + room);
        }
    }

    /** Each of the launcher's slots shows a ghost of what it takes; the inventory's show none. */
    @Test
    void eachSlotKnowsItsGroup() {
        assertEquals(0, ProbeScreen.group(ProbeMenu.PAYLOAD_SLOT));
        assertEquals(1, ProbeScreen.group(ProbeMenu.CASING_SLOT));
        for (int coil = 0; coil < com.voidreclaimer.probe.ProbeLauncherBlockEntity.COIL_SLOTS; coil++) {
            assertEquals(2, ProbeScreen.group(ProbeMenu.COILS_START + coil), "coil " + coil);
        }
        assertEquals(-1, ProbeScreen.group(ProbeMenu.COILS_START + com.voidreclaimer.probe.ProbeLauncherBlockEntity.COIL_SLOTS), "the inventory's first slot");
    }

    @Test
    void theStatsNameTheirUnitsAndFitBesideThePayload() throws Exception {
        JsonObject lang = lang();
        // A synced number is a short, so a range is at most five digits; Create's shafts top out at 256 RPM.
        String range = String.format(lang.get(ProbeScreen.RANGE).getAsString(), 32767);
        String drive = String.format(lang.get(ProbeScreen.DRIVE).getAsString(), 256, 100);
        assertTrue(range.contains("blocks"), range);
        assertTrue(drive.contains("RPM") && drive.contains("% power"), drive);
        for (String line : new String[] {range, drive}) {
            assertTrue(HudShortFormsTest.width(line) <= ProbeScreen.STATS_ROOM,
                    "\"" + line + "\" is " + HudShortFormsTest.width(line) + " px, wider than the " + ProbeScreen.STATS_ROOM + " px of the aim pane");
        }
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(ProbeLabelsTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
