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
 * The Gravity Generator on the machine standard (the UI redo, {@code ui-gravity-generator}): the strip under the title, every row of
 * the settings pane inside it, the field button's row at its foot, and the strip's three words whole.
 */
class GravityGeneratorLayoutTest {
    @Test
    void theRowsKeepInsideTheSettingsPaneUnderTheStrip() {
        assertTrue(GravityGeneratorScreen.STRIP_Y + StatusStrip.HEIGHT <= GravityGeneratorScreen.PANES_TOP, "the strip runs into the pane");
        assertTrue(GravityGeneratorScreen.TOP > GravityGeneratorScreen.PANES_TOP, "the first row's buttons stand on the pane's edge");
        int lastSetting = GravityGeneratorScreen.TOP + (GravityGeneratorScreen.ROWS - 2) * GravityGeneratorScreen.ROW + GravityGeneratorScreen.BUTTON_HEIGHT;
        assertTrue(lastSetting <= GravityGeneratorScreen.PREVIEW_Y, "the strength row runs into the field button's row");
        assertTrue(GravityGeneratorScreen.PREVIEW_Y + GravityGeneratorScreen.BUTTON_HEIGHT < GravityGeneratorScreen.PANE_BOTTOM, "the field button leaves the pane");
        assertTrue(GravityGeneratorScreen.PANE_BOTTOM < GravityGeneratorScreen.HEIGHT, "the pane leaves the panel");
        assertTrue(GravityGeneratorScreen.MORE_X + GravityGeneratorScreen.STEP_WIDTH < GravityGeneratorScreen.PANE_RIGHT, "the plus buttons leave the pane");
        assertTrue(GravityGeneratorScreen.HEIGHT <= 236, "a 720p window at GUI scale 3 is 240 tall: " + GravityGeneratorScreen.HEIGHT);
    }

    @Test
    void theUseLineKeepsLeftOfTheFieldButton() {
        // Five digits of use: "Uses 12345 FE/t".
        assertTrue(GravityGeneratorScreen.LEFT + HudShortFormsTest.width("Uses 12345 FE/t") + 4 <= GravityGeneratorScreen.PREVIEW_X, "the use line runs under the field button");
    }

    @Test
    void theStripMarksDarkRedAndSwitchedOffDim() {
        assertEquals(StatusStrip.RUNNING, GravityGeneratorScreen.stripState(true, false));
        assertEquals(StatusStrip.STOPPED, GravityGeneratorScreen.stripState(false, false), "dark for want of power is what is wrong");
        assertEquals(StatusStrip.OFF, GravityGeneratorScreen.stripState(false, true), "redstone switched it off: the player's choice");
        assertEquals("on", GravityGeneratorScreen.stripWord(true, false));
        assertEquals("dark", GravityGeneratorScreen.stripWord(false, false));
        assertEquals("switched_off", GravityGeneratorScreen.stripWord(false, true));
    }

    @Test
    void everyStripWordFitsWhole() throws Exception {
        JsonObject lang;
        try (Reader in = new InputStreamReader(GravityGeneratorLayoutTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        // ✓ and ■ are no wider than 9 px in Minecraft's font.
        int room = StatusStrip.wordRoom(6 + 9 + 4, GravityGeneratorScreen.WIDTH - 6 - StatusStrip.BAR);
        for (String word : new String[] {"on", "dark", "switched_off"}) {
            String text = lang.get("screen.void_reclaimer.gravity_generator.strip." + word).getAsString();
            assertTrue(HudShortFormsTest.width(text) <= room, "\"" + text + "\" is " + HudShortFormsTest.width(text) + " px, wider than the strip's " + room);
        }
    }
}
