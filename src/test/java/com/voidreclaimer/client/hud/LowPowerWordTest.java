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
 * The standing "LOW POWER" word in the warning band over the body's cluster (the owner's answer of 2026-11-25, row n1125b-stranded-dark-side): when it shows, and
 * that at every GUI width one of its forms fits whole, so it is never wrapped or cut.
 */
class LowPowerWordTest {
    @Test
    void itShowsExactlyWhenTheBodyIsOutOfPowerAndNotARider() {
        for (int bits = 0; bits < 4; bits++) {
            boolean powered = (bits & 1) != 0;
            boolean passenger = (bits & 2) != 0;
            assertEquals(!powered && !passenger, FlightHudLayer.lowPowerWordShown(powered, passenger),
                    "can power systems " + powered + ", passenger " + passenger);
        }
    }

    /**
     * The warning band's flight row (the UI redo, {@code band-low-power}): LOW POWER before THRUSTERS OFF, and neither while the
     * thrusters are active, whose readout in the body's cluster speaks then. Every case of the six inputs.
     */
    @Test
    void theBandShowsLowPowerFirstAndNothingWhileFlying() {
        for (int bits = 0; bits < 64; bits++) {
            boolean active = (bits & 1) != 0;
            boolean powered = (bits & 2) != 0;
            boolean passenger = (bits & 4) != 0;
            boolean off = (bits & 8) != 0;
            boolean spectator = (bits & 16) != 0;
            boolean creative = (bits & 32) != 0;
            String expected = active ? null
                    : !powered && !passenger ? "low_power"
                    : off && !spectator && !passenger && !creative ? "thrusters_off" : null;
            assertEquals(expected, FlightHudLayer.bandWordKey(active, powered, passenger, off, spectator, creative), "case " + bits);
        }
    }

    /** Seeded, so a failure repeats: random GUI widths, each form of the row measured as the game's font would. */
    @Test
    void oneFormAlwaysFitsWholeAtEveryGuiWidth() throws Exception {
        JsonObject lang = lang();
        String full = lang.get("hud.void_reclaimer.low_power").getAsString();
        String mid = lang.get("hud.void_reclaimer.low_power.mid").getAsString();
        String shortForm = lang.get("hud.void_reclaimer.low_power.short").getAsString();
        int[] widths = {HudShortFormsTest.width(full), HudShortFormsTest.width(mid), HudShortFormsTest.width(shortForm)};
        Random random = new Random(1125);
        for (int run = 0; run < 2000; run++) {
            int guiWidth = 320 + random.nextInt(1601);
            int room = HudSlots.leftOfHotbarRoom(guiWidth);
            int shown = HudPiece.firstFitting(room, widths);
            assertTrue(widths[shown] <= room, "GUI " + guiWidth + ": form " + shown + " is " + widths[shown] + " px in " + room);
            if (widths[0] <= room) {
                assertEquals(0, shown, "the whole sentence shows when it fits, GUI " + guiWidth);
            }
        }
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(LowPowerWordTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
