package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

/**
 * The Backup Core on the machine standard (the UI redo, {@code ui-backup-core}): the strip under the title, the name's pane, the
 * charges' pane with its two reason lines, the buttons under them; the strip's words whole.
 */
class BackupCoreLayoutTest {
    @Test
    void thePanesAndButtonsStackWithoutMeeting() {
        assertTrue(BackupCoreScreen.STRIP_Y + StatusStrip.HEIGHT <= BackupCoreScreen.NAME_TOP, "the strip runs into the name's pane");
        assertTrue(BackupCoreScreen.RENAME_Y > BackupCoreScreen.NAME_TOP && BackupCoreScreen.RENAME_Y + 20 < BackupCoreScreen.NAME_BOTTOM, "the Rename button leaves its pane");
        assertTrue(BackupCoreScreen.NAME_BOX_Y + 16 < BackupCoreScreen.NAME_BOTTOM, "the name's box leaves its pane");
        assertTrue(BackupCoreScreen.NAME_BOTTOM < BackupCoreScreen.CHARGES_TOP, "the two panes meet");
        assertTrue(BackupCoreScreen.CHARGES_Y > BackupCoreScreen.CHARGES_TOP && BackupCoreScreen.CHARGES_Y + 8 < BackupCoreScreen.WHY_TOP, "the charges run into the reasons");
        assertTrue(BackupCoreScreen.WHY_TOP + 10 + 9 < BackupCoreScreen.CHARGES_BOTTOM, "the second reason leaves the pane");
        assertTrue(BackupCoreScreen.CHARGES_BOTTOM < BackupCoreScreen.BUTTONS_Y, "the buttons stand on the pane");
        assertTrue(BackupCoreScreen.BUTTONS_Y + 20 < BackupCoreScreen.HEIGHT, "the buttons leave the panel");
        assertTrue(BackupCoreScreen.HEIGHT <= 236, "a 720p window at GUI scale 3 is 240 tall: " + BackupCoreScreen.HEIGHT);
        assertEquals(BackupCoreScreen.WIDTH - 20, BackupCoreScreen.REASON_ROOM, "the reasons keep 10 px each side, inside the pane");
    }

    @Test
    void theStripWarnsOnlyInTheDarkShortOfFull() {
        assertEquals(StatusStrip.RUNNING, BackupCoreScreen.stripState(1, 3, false), "sunlit and charging");
        assertEquals(StatusStrip.WARNING, BackupCoreScreen.stripState(1, 3, true), "in the dark it gains nothing");
        assertEquals(StatusStrip.RUNNING, BackupCoreScreen.stripState(3, 3, true), "full, the dark costs nothing");
        assertEquals("charging", BackupCoreScreen.stripWord(1, 3, false));
        assertEquals("dark", BackupCoreScreen.stripWord(0, 3, true));
        assertEquals("full", BackupCoreScreen.stripWord(3, 3, false));
    }

    @Test
    void everyStripWordFitsWhole() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(BackupCoreLayoutTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        // ✓ and ▲ are no wider than 9 px in Minecraft's font; the charges are one digit.
        int room = StatusStrip.wordRoom(6 + 9 + 4, BackupCoreScreen.WIDTH - 6 - StatusStrip.BAR);
        for (String word : new String[] {"charging", "dark", "full"}) {
            String text = String.format(lang.get("screen.void_reclaimer.core.strip." + word).getAsString(), 3, 3);
            assertTrue(HudShortFormsTest.width(text) <= room, "\"" + text + "\" is " + HudShortFormsTest.width(text) + " px, wider than the strip's " + room);
        }
    }
}
