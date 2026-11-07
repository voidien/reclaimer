package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/** The Probe Launcher's screen: each aim box has a label that fits over it, and the stats say what their numbers are. */
class ProbeLabelsTest {
    @Test
    void eachBoxHasALabelThatFitsOverIt() throws Exception {
        JsonObject lang = lang();
        for (int axis = 0; axis < 3; axis++) {
            String label = lang.get(ProbeScreen.AXIS + axis).getAsString();
            assertTrue(!label.isBlank(), "the box for axis " + axis + " has no label");
            assertTrue(HudShortFormsTest.width(label) <= ProbeScreen.BOX_WIDTH,
                    "\"" + label + "\" is " + HudShortFormsTest.width(label) + " px, wider than its " + ProbeScreen.BOX_WIDTH + " px box");
        }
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
