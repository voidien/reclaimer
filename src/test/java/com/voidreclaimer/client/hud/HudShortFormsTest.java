package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
public class HudShortFormsTest {
    /** Each short form with the widest values it shows. */
    private static final Map<String, Object[]> SHORT_FORMS = Map.ofEntries(
            Map.entry("hud.void_reclaimer.dampener_on.short", new Object[0]),
            Map.entry("hud.void_reclaimer.dampener_off.short", new Object[0]),
            Map.entry("hud.void_reclaimer.thrusters_offline.short", new Object[0]),
            Map.entry("hud.void_reclaimer.thrusters_off.short", new Object[0]),
            Map.entry("hud.void_reclaimer.thrusters_off.mid", new Object[] {"X"}),
            Map.entry("hud.void_reclaimer.low_power.short", new Object[0]),
            Map.entry("hud.void_reclaimer.afterburner.short", new Object[] {100}),
            Map.entry("hud.void_reclaimer.afterburner_cooling.short", new Object[] {100}),
            Map.entry("hud.void_reclaimer.pilot.energy.short", new Object[] {100}),
            Map.entry("hud.void_reclaimer.pilot.fuel.short", new Object[] {100}),
            Map.entry("hud.void_reclaimer.pilot.no_ship.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.no_thrusters.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.far_out.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.too_far_out.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.black_hole.short", new Object[] {"1.3k"}),
            Map.entry("hud.void_reclaimer.pilot.black_hole_close.short", new Object[] {"999"}),
            Map.entry("hud.void_reclaimer.black_hole.short", new Object[] {"1.3k"}),
            Map.entry("hud.void_reclaimer.black_hole_past.short", new Object[] {"1.3k"}),
            Map.entry("hud.void_reclaimer.black_hole_band.short", new Object[] {"1.3k"}),
            Map.entry("hud.void_reclaimer.pilot.steer_mouse.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.steer_aim.short", new Object[0]),
            Map.entry("hud.void_reclaimer.pilot.vertical.short", new Object[] {"-999.9"}),
            Map.entry("hud.void_reclaimer.g_force.short", new Object[] {"999.9"}));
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

    /** The style guide's ▲ or ■ before a warning band row, and its space: the shapes are no wider than 9 px in Minecraft's font. */
    private static final int MARK = 9 + 4;

    /**
     * A flying body's black hole row ({@link BlackHoleHudLine}), in the warning band at the bottom left with its ▲ or ■, shows its middle
     * form from GUI 480 up, where 1080p at GUI scale 4 is, with its widest numbers: so the distance to the point of no return shows there,
     * and only the smallest GUI falls back to the edge alone. Past the point, "NO RETURN: EDGE" still says so there (with the mark, its
     * widest form is 13 px too wide at GUI 480).
     */
    @Test
    void theBlackHoleRowsMiddleFormsFitFromGui480() throws Exception {
        JsonObject lang = lang();
        int room = HudSlots.leftOfHotbarRoom(480);
        for (Map.Entry<String, Object[]> form : Map.of("hud.void_reclaimer.black_hole.mid", new Object[] {"1.3k"},
                "hud.void_reclaimer.black_hole_past.mid", new Object[] {"1.3k"}, "hud.void_reclaimer.black_hole_band.mid", new Object[] {"1.3k"}).entrySet()) {
            String text = String.format(lang.get(form.getKey()).getAsString(), form.getValue());
            assertTrue(MARK + width(text) <= room, form.getKey() + " (\"" + text + "\", " + width(text) + " px and its mark) is wider than the "
                    + room + " px at GUI 480");
        }
    }

    /**
     * The warning band's rows keep their ▲ or ■ on the smallest GUI and fit on one row there with their widest numbers: the black hole
     * row's smallest forms drop the unit for it.
     */
    @Test
    void theWarningBandsMarkedRowsFitOnTheSmallestGui() throws Exception {
        JsonObject lang = lang();
        int room = HudSlots.leftOfHotbarRoom(SMALLEST_GUI);
        for (Map.Entry<String, Object[]> form : Map.of("hud.void_reclaimer.black_hole.tiny", new Object[] {"1.3k"},
                "hud.void_reclaimer.black_hole_band.tiny", new Object[] {"1.3k"}, "hud.void_reclaimer.g_force.short", new Object[] {"999.9"}).entrySet()) {
            String text = String.format(lang.get(form.getKey()).getAsString(), form.getValue());
            assertTrue(MARK + width(text) <= room, form.getKey() + " (\"" + text + "\", " + width(text) + " px and its mark) is wider than the "
                    + room + " px at GUI " + SMALLEST_GUI);
        }
    }

    /**
     * The vessel's row over the attitude box gets the room of the widest row there, pitch and roll at their widest: on the smallest GUI
     * the words it falls back on fit whole.
     */
    @Test
    void theVesselRowsWordsFitOverTheAttitudeBoxOnTheSmallestGui() throws Exception {
        JsonObject lang = lang();
        int widest = Math.max(width(String.format(lang.get("hud.void_reclaimer.pilot.tilt").getAsString(), "+90", "-180")),
                width(String.format(lang.get("hud.void_reclaimer.pilot.heading").getAsString(), "000")));
        int room = PilotHudLayer.rowRoom(HudSlots.attitudeX(SMALLEST_GUI), widest);
        for (String key : List.of("hud.void_reclaimer.pilot.docked.short", "hud.void_reclaimer.pilot.vessel_unnamed")) {
            String text = lang.get(key).getAsString();
            assertTrue(width(text) <= room, key + " (\"" + text + "\", " + width(text) + " px) is wider than the " + room + " px over the attitude box");
        }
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

    /** Every built-in tool module, by its item's id. */
    private static final List<String> TOOL_MODULES = List.of("mechanical_drill", "salvage_tool", "nanite_swarm", "matter_harvester",
            "cloud_collector", "cutting_torch", "repair_arm", "mining_laser", "tractor_beam");

    /**
     * The active tool module's row ({@link ModuleHudLayer}): every built-in tool has a short name, and it fits whole beside the icon on the
     * smallest GUI, where "Mechanical Drill" was cut to "Mechani...".
     */
    @Test
    void everyToolModulesShortNameFitsBesideItsIconOnTheSmallestGui() throws Exception {
        JsonObject lang = lang();
        int room = HudSlots.rightOfHotbarRoom(SMALLEST_GUI) - ModuleHudLayer.NAME_LEFT;
        List<String> wrong = new ArrayList<>();
        for (String tool : TOOL_MODULES) {
            String key = "item.void_reclaimer." + tool + ".short";
            if (!lang.has(key)) {
                wrong.add(tool + " has none");
            } else if (width(lang.get(key).getAsString()) > room) {
                wrong.add(key + " (\"" + lang.get(key).getAsString() + "\", " + width(lang.get(key).getAsString()) + " px)");
            }
        }
        assertTrue(wrong.isEmpty(), "tool short names that do not fit the " + room + " px beside the icon at GUI " + SMALLEST_GUI + ": " + wrong);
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

    /** Vanilla draws a title at four times the font's size and its subtitle at twice, uncut: the Climate Shield's must fit the smallest GUI. */
    @Test
    void theClimateShieldsTitleFitsTheSmallestGui() throws Exception {
        String title = lang().get("title.void_reclaimer.shield_up").getAsString();
        String subtitle = lang().get("title.void_reclaimer.shield_up.subtitle").getAsString();
        assertTrue(width(title) * 4 <= SMALLEST_GUI, "\"" + title + "\" is " + width(title) * 4 + " px as a title, wider than " + SMALLEST_GUI);
        assertTrue(width(subtitle) * 2 <= SMALLEST_GUI, "\"" + subtitle + "\" is " + width(subtitle) * 2 + " px as a subtitle, wider than " + SMALLEST_GUI);
    }

    @Test
    void aRowShowsItsFirstFormThatFits() {
        assertEquals(0, HudPiece.firstFitting(62, 60, 40), "the full form when it fits");
        assertEquals(0, HudPiece.firstFitting(62, 62, 40), "a form exactly as wide as the room fits");
        assertEquals(1, HudPiece.firstFitting(62, 80, 58), "the short form when the full one doesn't");
        assertEquals(2, HudPiece.firstFitting(62, 100, 80, 70), "the last when none fits, to be wrapped");
    }

    @Test
    void aTopCentreLineWrapsOntoTwoRowsAtMostAndIsCutPastThat() {
        assertFalse(HudPiece.wraps(0, HudPiece.MAX_CENTRED_ROWS), "a line that fits is not wrapped");
        assertFalse(HudPiece.wraps(1, HudPiece.MAX_CENTRED_ROWS));
        assertTrue(HudPiece.wraps(2, HudPiece.MAX_CENTRED_ROWS), "two rows: wrapped");
        assertFalse(HudPiece.wraps(3, HudPiece.MAX_CENTRED_ROWS), "three rows at the top centre: cut instead (the owner's answer of 2026-11-11)");
        assertTrue(HudPiece.wraps(3, HudPiece.MAX_ROWS), "right of the hotbar a line still wraps onto three");
        assertFalse(HudPiece.wraps(4, HudPiece.MAX_ROWS));
    }

    /** {@code text}'s width in the game's font, for the characters the short forms use; anything else fails the test. */
    public static int width(String text) {
        int width = 0;
        for (char c : text.toCharArray()) {
            if (c == ' ') {
                width += 4;
            } else if (c == 'I' || c == '!') {
                width += c == 'I' ? 4 : 2;
            } else if (c == ':' || c == '.' || c == ',') {
                width += 2;
            } else if (c == 'i' || c == 'l' || c == 't' || c == 'f' || c == 'k') {
                // Minecraft's narrow small letters, with the pixel between glyphs.
                width += c == 'i' ? 2 : c == 'l' ? 3 : c == 't' ? 4 : 5;
            } else if (c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '%' || c == '/' || c == '+' || c == '-') {
                width += 6;
            } else {
                throw new IllegalArgumentException("no width known for '" + c + "' in \"" + text + "\": a short form is letters, digits, signs and %");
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
