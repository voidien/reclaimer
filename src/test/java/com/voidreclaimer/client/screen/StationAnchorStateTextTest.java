package com.voidreclaimer.client.screen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.hud.HudShortFormsTest;
import com.voidreclaimer.station.StationAnchorMenu;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * The Station Anchor screen's state line is drawn left of its panel's right edge and no further: "Can't hold: this vessel isn't its
 * station" (the first look at the new state, 2026-11-19) ran 27 px past the frame, which only a look at the screen showed.
 */
class StationAnchorStateTextTest {
    /** The five states ({@code AnchorRules}: not a station yet, holding, switched off, empty, not its station). */
    private static final int STATES = 5;

    /** The apostrophe in the game's font: 1 px wide and the pixel between glyphs; {@link HudShortFormsTest#width} knows letters only. */
    private static final int APOSTROPHE = 2;

    @Test
    void everyStateLineFitsTheRoomBetweenTheMargins() throws Exception {
        int room = StationAnchorScreen.WIDTH - 2 * StationAnchorMenu.SLOT_X;
        JsonObject lang;
        try (Reader in = new InputStreamReader(StationAnchorStateTextTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            lang = JsonParser.parseReader(in).getAsJsonObject();
        }
        List<String> tooWide = new ArrayList<>();
        for (int state = 0; state < STATES; state++) {
            String key = "screen.void_reclaimer.station_anchor.state." + state;
            String text = lang.get(key).getAsString();
            int apostrophes = (int) text.chars().filter(c -> c == '\'').count();
            int width = HudShortFormsTest.width(text.replace("'", "")) + apostrophes * APOSTROPHE;
            if (width > room) {
                tooWide.add(key + " (\"" + text + "\", " + width + " of " + room + " px)");
            }
        }
        assertTrue(tooWide.isEmpty(), "state lines wider than the panel's room: " + tooWide);
    }
}
