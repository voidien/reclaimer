package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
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
     * A box draws its text 4 px in from each side, so it shows whole only what fits in its width less 8: X and Z up to "-9999999", past where
     * the HUD says a body is too far out, and Y down to deep space's floor. At 38 px each, "-268150" showed as "68150".
     */
    @Test
    void eachBoxShowsAWholeCoordinate() {
        String[] longest = {"-9999999", "-2032", "-9999999"};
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
                    "\"" + line + "\" is " + HudShortFormsTest.width(line) + " px, wider than the " + ProbeScreen.STATS_ROOM + " px beside the payload");
        }
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(ProbeLabelsTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
