package com.voidreclaimer.client.hud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.voidreclaimer.client.screen.Kit;
import com.voidreclaimer.ship.DockingApproach;
import com.voidreclaimer.station.DockingClampBlockEntity.Status;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Docking mode's block under the crosshair and its target (UI 5.3b): what the last row says, in which colour, and that every row fits. */
class DockingLayerTest {
    private static final String[] VERDICTS = {"ready", "unpowered", "face_blocked", "line_up", "refused_misaligned", "refused_blocked"};

    private static DockingApproach approach(double yaw, double level, boolean powered, boolean faceClear, Status refused) {
        return new DockingApproach("DockAhead", 3.5, 0.8, new double[] {0.8, 0, 0}, yaw, level, 10.0, powered, faceClear, refused,
                new Vec3(0, 0, 0));
    }

    @Test
    void theTargetIsWholeCentredAndNotThePrograde() {
        assertEquals(ProgradeLayer.SIZE, DockingLayer.TARGET.size(), "rows");
        for (String row : DockingLayer.TARGET) {
            assertEquals(ProgradeLayer.SIZE, row.length(), "a row: " + row);
        }
        assertEquals('#', DockingLayer.TARGET.get(ProgradeLayer.HALF).charAt(ProgradeLayer.HALF), "a dot on the point itself");
        assertNotEquals(ProgradeLayer.PROGRADE, DockingLayer.TARGET);
        assertNotEquals(ProgradeLayer.RETROGRADE, DockingLayer.TARGET);
    }

    @Test
    void theVerdictSaysTheRefusalFirstThenWhatTheClampStillNeeds() {
        assertEquals("hud.void_reclaimer.docking.ready", DockingLayer.verdict(approach(2, 1, true, true, Status.IDLE)));
        assertEquals("hud.void_reclaimer.docking.line_up", DockingLayer.verdict(approach(12, 1, true, true, Status.IDLE)), "turned too far");
        assertEquals("hud.void_reclaimer.docking.line_up", DockingLayer.verdict(approach(2, 11, true, true, Status.IDLE)), "leaning too far");
        assertEquals("hud.void_reclaimer.docking.face_blocked", DockingLayer.verdict(approach(12, 1, true, false, Status.IDLE)),
                "a blocked face before lining up");
        assertEquals("hud.void_reclaimer.docking.unpowered", DockingLayer.verdict(approach(12, 1, false, false, Status.IDLE)),
                "power before everything");
        assertEquals("hud.void_reclaimer.docking.refused_misaligned", DockingLayer.verdict(approach(12, 1, false, false, Status.MISALIGNED)),
                "a refusal before everything");
        assertEquals("hud.void_reclaimer.docking.refused_blocked", DockingLayer.verdict(approach(2, 1, true, true, Status.BLOCKED)),
                "a blocked landing even when lined up");
        assertEquals("hud.void_reclaimer.docking.ready", DockingLayer.verdict(approach(2, 1, true, true, Status.DOCKED)),
                "a status that is no refusal is not one");
    }

    @Test
    void readyIsGreenARefusalRedAndWhatIsNeededAmber() {
        assertEquals(Kit.OK, DockingLayer.verdictColour(approach(2, 1, true, true, Status.IDLE)));
        assertEquals(Kit.CRITICAL, DockingLayer.verdictColour(approach(12, 1, true, true, Status.MISALIGNED)));
        assertEquals(Kit.CAUTION, DockingLayer.verdictColour(approach(2, 1, false, true, Status.IDLE)));
        assertNotEquals(Kit.CAUTION, DockingLayer.targetColour(approach(2, 1, false, true, Status.IDLE)), "the target stays cyan while waiting");
        assertEquals(Kit.OK, DockingLayer.targetColour(approach(2, 1, true, true, Status.IDLE)));
        assertTrue(DockingLayer.aligned(approach(10, 10, true, true, Status.IDLE)), "at the tolerance is within it");
        assertFalse(DockingLayer.aligned(approach(10.5, 0, true, true, Status.IDLE)));
    }

    @Test
    void theRowsSayTheStationTheClosingAndTheAlignment() {
        List<DockingLayer.Row> rows = DockingLayer.rows(approach(12, 1, true, true, Status.IDLE));
        assertEquals(DockingLayer.ROWS, rows.size());
        assertEquals(Kit.CAUTION, rows.get(2).colour(), "the alignment is amber past the tolerance");
        assertEquals("hud.void_reclaimer.docking.backing_off",
                key(DockingLayer.rows(new DockingApproach("", 3, -0.4, new double[3], 0, 0, 10, true, true, Status.IDLE, Vec3.ZERO)).get(1)));
        assertEquals("hud.void_reclaimer.docking.clamp",
                key(DockingLayer.rows(new DockingApproach("", 3, 0.01, new double[3], 0, 0, 10, true, true, Status.IDLE, Vec3.ZERO)).get(0)),
                "a station with no name");
        assertEquals("hud.void_reclaimer.docking.closing",
                key(DockingLayer.rows(new DockingApproach("", 3, -0.01, new double[3], 0, 0, 10, true, true, Status.IDLE, Vec3.ZERO)).get(1)),
                "holding still is not backing off");
    }

    /** Every row at its longest fits {@link DockingLayer#WIDEST}, so only a long station name is ever cut. */
    @Test
    void everyRowFitsTheBlock() throws Exception {
        JsonObject lang = lang();
        List<String> rows = new java.util.ArrayList<>(List.of(
                String.format(lang.get("hud.void_reclaimer.docking.station").getAsString(), "Station Twelve", "64.0"),
                String.format(lang.get("hud.void_reclaimer.docking.clamp").getAsString(), "64.0"),
                String.format(lang.get("hud.void_reclaimer.docking.closing").getAsString(), "999.9"),
                String.format(lang.get("hud.void_reclaimer.docking.backing_off").getAsString(), "999.9"),
                String.format(lang.get("hud.void_reclaimer.docking.align").getAsString(), "45", "180", "10")));
        for (String verdict : VERDICTS) {
            rows.add(lang.get("hud.void_reclaimer.docking." + verdict).getAsString());
        }
        for (String row : rows) {
            // The degree sign is narrower than an o; measuring it as one errs wide.
            int width = HudShortFormsTest.width(row.replace('\u00B0', 'o'));
            assertTrue(width <= DockingLayer.WIDEST, "'" + row + "' is " + width + " px");
        }
    }

    /** The verdict is never cut, even at the smallest GUI, where the attitude rows leave the block less room. */
    @Test
    void everyVerdictFitsTheSmallestScreen() throws Exception {
        JsonObject lang = lang();
        int tilt = HudShortFormsTest.width(String.format(lang.get("hud.void_reclaimer.pilot.tilt").getAsString(), "+90", "-180"));
        int room = DockingLayer.room(320, 240, tilt);
        assertTrue(room < DockingLayer.WIDEST, "the attitude rows stand beside the block at 320x240: " + room);
        assertEquals(DockingLayer.WIDEST, DockingLayer.room(427, 240, tilt), "but not on a wider screen");
        for (String verdict : VERDICTS) {
            String row = lang.get("hud.void_reclaimer.docking." + verdict).getAsString();
            assertTrue(HudShortFormsTest.width(row) <= room, "'" + row + "' is " + HudShortFormsTest.width(row) + " px, the room " + room);
        }
    }

    private static String key(DockingLayer.Row row) {
        return ((net.minecraft.network.chat.contents.TranslatableContents) row.text().getContents()).getKey();
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(DockingLayerTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }
}
