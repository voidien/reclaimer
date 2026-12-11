package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * The standing "THRUSTERS OFF" word in the warning band over the body's cluster (the owner's answer of 2026-11-25, row n1125c-space-no-lift): when it shows, and
 * that at every GUI width and for any name of the switch's key one of its forms fits whole, so it is never wrapped or cut.
 */
class ThrustersOffWordTest {
    @Test
    void itShowsExactlyWhenTheSwitchIsOffOnABodyThatFliesByItself() {
        for (int bits = 0; bits < 16; bits++) {
            boolean off = (bits & 1) != 0;
            boolean spectator = (bits & 2) != 0;
            boolean passenger = (bits & 4) != 0;
            boolean creative = (bits & 8) != 0;
            boolean expected = off && !(spectator || passenger || creative);
            assertEquals(expected, FlightHudLayer.offWordShown(off, spectator, passenger, creative),
                    "off " + off + ", spectator " + spectator + ", passenger " + passenger + ", creative without thrusters " + creative);
        }
    }

    /** Seeded, so a failure repeats: random GUI widths and random names of the key, each form of the row measured as the game's font would. */
    @Test
    void oneFormAlwaysFitsWholeAtEveryGuiWidthForAnyKeyName() throws Exception {
        JsonObject lang = lang();
        String full = lang.get("hud.void_reclaimer.thrusters_off").getAsString();
        String mid = lang.get("hud.void_reclaimer.thrusters_off.mid").getAsString();
        String shortForm = lang.get("hud.void_reclaimer.thrusters_off.short").getAsString();
        Random random = new Random(1125);
        String letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 ";
        for (int run = 0; run < 2000; run++) {
            int guiWidth = 320 + random.nextInt(1601);
            int room = HudSlots.leftOfHotbarRoom(guiWidth);
            StringBuilder name = new StringBuilder();
            for (int i = 1 + random.nextInt(12); i > 0; i--) {
                name.append(letters.charAt(random.nextInt(letters.length())));
            }
            String key = name.toString().strip();
            if (key.isEmpty()) {
                key = "X";
            }
            int[] widths = {HudShortFormsTest.width(String.format(full, key)), HudShortFormsTest.width(String.format(mid, key)),
                    HudShortFormsTest.width(shortForm)};
            int shown = HudPiece.firstFitting(room, widths);
            assertTrue(widths[shown] <= room, "GUI " + guiWidth + ", key \"" + key + "\": form " + shown + " is " + widths[shown] + " px in " + room);
            if (widths[0] <= room) {
                assertEquals(0, shown, "the whole sentence shows when it fits, GUI " + guiWidth + ", key \"" + key + "\"");
            }
        }
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(ThrustersOffWordTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
