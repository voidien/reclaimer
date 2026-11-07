package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The stack right of the hotbar on the smallest GUI (docs/design/ui.md, "HUD slots"): a row too wide for the room shows a short form,
 * and every short form fits whole in the 62 px there with its widest numbers, low energy with its LOW mark too, but the falling
 * warning, which wraps onto two rows.
 */
class HudShortFormsTest {
    /** Each short form with the widest values it shows. */
    private static final Map<String, Object[]> SHORT_FORMS = Map.ofEntries(
            Map.entry("hud.void_reclaimer.dampener_on.short", new Object[0]),
            Map.entry("hud.void_reclaimer.dampener_off.short", new Object[0]),
            Map.entry("hud.void_reclaimer.thrusters_offline.short", new Object[0]),
            Map.entry("hud.void_reclaimer.afterburner.short", new Object[] {100}),
            Map.entry("hud.void_reclaimer.afterburner_cooling.short", new Object[] {100}),
            Map.entry("hud.void_reclaimer.pilot.energy.short", new Object[] {100}),
            Map.entry("hud.void_reclaimer.pilot.fuel.short", new Object[] {100}),
            Map.entry("hud.void_reclaimer.pilot.no_ship.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.no_thrusters.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.steer_mouse.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.steer_aim.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.vertical.short", new Object[] {"-999.9"}));
    /** The smallest GUI the HUD is laid out for. */
    private static final int SMALLEST_GUI = 320;

    @Test
    void everyShortFormFitsOnTheSmallestGui() throws Exception {
        JsonObject lang = lang();
        int room = HudSlots.rightOfHotbarRoom(SMALLEST_GUI);
        List<String> wide = new ArrayList<>();
        for (Map.Entry<String, Object[]> form : SHORT_FORMS.entrySet()) {
            String text = String.format(lang.get(form.getKey()).getAsString(), form.getValue());
            if (width(text) > room) {
                wide.add(form.getKey() + " (\"" + text + "\", " + width(text) + " px)");
            }
        }
        String holds = String.format(lang.get("hud.void_reclaimer.pilot.holds").getAsString(),
                lang.get("hud.void_reclaimer.pilot.rcs").getAsString(), lang.get("hud.void_reclaimer.pilot.dampener").getAsString());
        if (width(holds) > room) {
            wide.add("the joined holds (\"" + holds + "\")");
        }
        // Energy keeps its LOW mark when short: by default it is low under a quarter, so at most 24%.
        String lowEnergy = String.format(lang.get("hud.void_reclaimer.pilot.low").getAsString(),
                String.format(lang.get("hud.void_reclaimer.pilot.energy.short").getAsString(), 24));
        if (width(lowEnergy) > room) {
            wide.add("low energy (\"" + lowEnergy + "\")");
        }
        assertTrue(wide.isEmpty(), "short forms wider than the " + room + " px right of the hotbar at GUI " + SMALLEST_GUI + ": " + wide);
    }

    /**
     * The pilot's axis rows break only between groups, and take at most {@link PilotHudLayer#AXIS_ROWS} rows each: in words where they
     * fit on that many, otherwise in codes, which must fit on that many on the smallest GUI.
     */
    @Test
    void everyAxisRowTakesAtMostTwoRowsOnTheSmallestGui() throws Exception {
        JsonObject lang = lang();
        int room = HudSlots.rightOfHotbarRoom(SMALLEST_GUI);
        for (PilotHudLayer.Group[] form : new PilotHudLayer.Group[][] {PilotHudLayer.MOVE_SHORT, PilotHudLayer.TURN_SHORT}) {
            int[] widths = new int[form.length];
            for (int i = 0; i < form.length; i++) {
                for (String text : form[i].texts()) {
                    widths[i] += (widths[i] > 0 ? PilotHudLayer.LABEL_GAP : 0) + width(lang.get("hud.void_reclaimer.pilot." + text).getAsString());
                }
                assertTrue(widths[i] <= room, form[i].texts() + " is " + widths[i] + " px, wider than the " + room + " px room");
            }
            int rows = PilotHudLayer.rows(widths, PilotHudLayer.GROUP_GAP, room).size();
            assertTrue(rows <= PilotHudLayer.AXIS_ROWS, form[0].texts() + "...: the short form takes " + rows + " rows at GUI " + SMALLEST_GUI);
        }
    }

    /** The words show from GUI 480 up; on the smallest GUI they would take three rows each, so the codes show there. */
    @Test
    void theAxisRowsShowInWordsFromGui480() throws Exception {
        JsonObject lang = lang();
        for (PilotHudLayer.Group[] words : new PilotHudLayer.Group[][] {PilotHudLayer.MOVE, PilotHudLayer.TURN}) {
            int[] widths = new int[words.length];
            for (int i = 0; i < words.length; i++) {
                for (String text : words[i].texts()) {
                    widths[i] += (widths[i] > 0 ? PilotHudLayer.LABEL_GAP : 0) + width(lang.get("hud.void_reclaimer.pilot." + text).getAsString());
                }
            }
            assertTrue(PilotHudLayer.inWords(widths, HudSlots.rightOfHotbarRoom(480)), words[0].word() + "...: in words at GUI 480");
            assertTrue(!PilotHudLayer.inWords(widths, HudSlots.rightOfHotbarRoom(SMALLEST_GUI)), words[0].word() + "...: codes at GUI 320");
        }
    }

    @Test
    void theFallingWarningWrapsOntoTwoRows() throws Exception {
        String text = lang().get("hud.void_reclaimer.falling.short").getAsString();
        int room = HudSlots.rightOfHotbarRoom(SMALLEST_GUI);
        int space = text.indexOf(' ');
        assertTrue(width(text.substring(0, space)) <= room && width(text.substring(space + 1)) <= room,
                "\"" + text + "\" should break at its first space into two rows that fit");
    }

    @Test
    void theLeaveSeatLineWrapsOntoTwoRowsWithItsDefaultKey() throws Exception {
        String text = String.format(lang().get("hud.void_reclaimer.pilot.leave.short").getAsString(), "BACKSPACE");
        int room = HudSlots.rightOfHotbarRoom(SMALLEST_GUI);
        int space = text.indexOf(' ');
        assertTrue(width(text.substring(0, space)) <= room && width(text.substring(space + 1)) <= room,
                "\"" + text + "\" should break at its first space into two rows that fit");
    }

    @Test
    void aRowShowsItsFirstFormThatFits() {
        assertEquals(0, HudPiece.firstFitting(62, 60, 40), "the full form when it fits");
        assertEquals(0, HudPiece.firstFitting(62, 62, 40), "a form exactly as wide as the room fits");
        assertEquals(1, HudPiece.firstFitting(62, 80, 58), "the short form when the full one doesn't");
        assertEquals(2, HudPiece.firstFitting(62, 100, 80, 70), "the last when none fits, to be wrapped");
    }

    /** {@code text}'s width in the game's font, for the characters the short forms use; anything else fails the test. */
    static int width(String text) {
        int width = 0;
        for (char c : text.toCharArray()) {
            if (c == ' ') {
                width += 4;
            } else if (c == 'I' || c == '!') {
                width += c == 'I' ? 4 : 2;
            } else if (c == ':' || c == '.') {
                width += 2;
            } else if (c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '%' || c == '/' || c == '+' || c == '-') {
                width += 6;
            } else {
                throw new IllegalArgumentException("no width known for '" + c + "' in \"" + text + "\": a short form is capitals, digits, signs and %");
            }
        }
        return width;
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(HudShortFormsTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
