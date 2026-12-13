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
    private static final String[] VERDICTS = {"ready", "unpowered", "held_off", "face_blocked", "line_up", "refused_misaligned", "refused_blocked"};

    private static DockingApproach approach(double yaw, double level, boolean powered, boolean faceClear, Status refused) {
        return new DockingApproach("DockAhead", 3.5, 0.8, new double[] {0.8, 0, 0}, yaw, level, 10.0, powered, faceClear, refused,
                new Vec3(0, 0, 0));
    }

    private static DockingApproach heldOff(boolean powered) {
        return new DockingApproach("DockAhead", 3.5, 0.8, new double[] {0.8, 0, 0}, 2, 1, 10.0, powered, true, true, Status.IDLE,
                new Vec3(0, 0, 0));
    }

    @Test
    void theTargetIsWholeCentredAndNotThePrograde() {
        List<String> rows = DockingLayer.TARGET.rows();
        assertEquals(MarkerShape.FLIGHT_SIZE, rows.size(), "rows");
        for (String row : rows) {
            assertEquals(MarkerShape.FLIGHT_SIZE, row.length(), "a row: " + row);
        }
        int half = MarkerShape.FLIGHT_SIZE / 2;
        assertEquals('#', rows.get(half).charAt(half), "a dot on the point itself");
        assertNotEquals(MarkerShape.PROGRADE.rows(), rows);
        assertNotEquals(MarkerShape.RETROGRADE.rows(), rows);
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
        assertEquals("hud.void_reclaimer.docking.held_off", DockingLayer.verdict(heldOff(true)),
                "a clamp let go by hand while powered takes no ship, lined up or not");
        assertEquals("hud.void_reclaimer.docking.unpowered", DockingLayer.verdict(heldOff(false)), "power before the hold, which power off ends");
        assertEquals(Kit.CAUTION, DockingLayer.verdictColour(heldOff(true)), "held off is still needed, amber");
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
        assertEquals(Kit.CAUTION, rows.get(3).colour(), "the alignment is amber past the tolerance");
        assertEquals("hud.void_reclaimer.docking.drift_none", key(rows.get(2)), "drifting only forward is no sideways drift");
        assertEquals("hud.void_reclaimer.docking.backing_off",
                key(DockingLayer.rows(new DockingApproach("", 3, -0.4, new double[3], 0, 0, 10, true, true, Status.IDLE, Vec3.ZERO)).get(1)));
        assertEquals("hud.void_reclaimer.docking.clamp",
                key(DockingLayer.rows(new DockingApproach("", 3, 0.01, new double[3], 0, 0, 10, true, true, Status.IDLE, Vec3.ZERO)).get(0)),
                "a station with no name");
        assertEquals("hud.void_reclaimer.docking.closing",
                key(DockingLayer.rows(new DockingApproach("", 3, -0.01, new double[3], 0, 0, 10, true, true, Status.IDLE, Vec3.ZERO)).get(1)),
                "holding still is not backing off");
    }

    /** The drift row says which way the vessel drifts across the way in, right then up, from the Helm's frame, and how fast. */
    @Test
    void theDriftRowSaysWhichWayAndHowFast() {
        DockingLayer.Row row = DockingLayer.drift(drifting(0.8, -0.3, 1.25));
        assertEquals("hud.void_reclaimer.docking.drift", key(row));
        Object[] args = ((net.minecraft.network.chat.contents.TranslatableContents) row.text().getContents()).getArgs();
        assertEquals("hud.void_reclaimer.pilot.left", key(args[0]), "drifting left");
        assertEquals("0.3", args[1], "the speed without its sign");
        assertEquals("hud.void_reclaimer.pilot.up", key(args[2]), "drifting up");
        assertEquals("1.3", args[3]);
        Object[] shortArgs = ((net.minecraft.network.chat.contents.TranslatableContents) row.shortText().getContents()).getArgs();
        assertEquals("hud.void_reclaimer.pilot.left.short", key(shortArgs[0]), "the short form names the way by a letter");
        assertEquals("hud.void_reclaimer.pilot.up.short", key(shortArgs[2]));
        Object[] other = ((net.minecraft.network.chat.contents.TranslatableContents) DockingLayer.drift(drifting(0, 0.2, -0.04)).text()
                .getContents()).getArgs();
        assertEquals("hud.void_reclaimer.pilot.right", key(other[0]));
        assertEquals("hud.void_reclaimer.pilot.up", key(other[2]), "under the dead band counts as no way, not down");
        assertEquals("0.0", other[3]);
        assertEquals("hud.void_reclaimer.pilot.down",
                key(((net.minecraft.network.chat.contents.TranslatableContents) DockingLayer.drift(drifting(0, 0, -0.5)).text()
                        .getContents()).getArgs()[2]), "one axis drifting is enough to show the row");
        assertEquals("hud.void_reclaimer.docking.drift_none", key(DockingLayer.drift(drifting(5, 0.04, -0.04))),
                "under the dead band both ways, however fast it closes");
    }

    private static DockingApproach drifting(double forward, double right, double up) {
        return new DockingApproach("DockAhead", 3.5, forward, new double[] {forward, right, up}, 0, 0, 10.0, true, true, Status.IDLE,
                Vec3.ZERO);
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
                String.format(lang.get("hud.void_reclaimer.docking.align").getAsString(), "45", "180", "10"),
                lang.get("hud.void_reclaimer.docking.drift_none").getAsString(),
                driftRow(lang, "")));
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
        List<String> rows = new java.util.ArrayList<>(List.of(driftRow(lang, ".short"),
                lang.get("hud.void_reclaimer.docking.drift_none").getAsString()));
        for (String verdict : VERDICTS) {
            rows.add(lang.get("hud.void_reclaimer.docking." + verdict).getAsString());
        }
        for (String row : rows) {
            assertTrue(HudShortFormsTest.width(row) <= room, "'" + row + "' is " + HudShortFormsTest.width(row) + " px, the room " + room);
        }
    }

    /** The drift row at its widest: the widest way words and three-figure speeds each way. */
    private static String driftRow(JsonObject lang, String form) {
        String widestSide = widest(lang, "hud.void_reclaimer.pilot.left" + form, "hud.void_reclaimer.pilot.right" + form);
        String widestRise = widest(lang, "hud.void_reclaimer.pilot.up" + form, "hud.void_reclaimer.pilot.down" + form);
        return String.format(lang.get("hud.void_reclaimer.docking.drift").getAsString(), widestSide, "999.9", widestRise, "999.9");
    }

    private static String widest(JsonObject lang, String a, String b) {
        String first = lang.get(a).getAsString();
        String second = lang.get(b).getAsString();
        return HudShortFormsTest.width(first) >= HudShortFormsTest.width(second) ? first : second;
    }

    private static String key(DockingLayer.Row row) {
        return ((net.minecraft.network.chat.contents.TranslatableContents) row.text().getContents()).getKey();
    }

    private static String key(Object component) {
        return ((net.minecraft.network.chat.contents.TranslatableContents) ((net.minecraft.network.chat.Component) component).getContents())
                .getKey();
    }

    private static JsonObject lang() throws Exception {
        try (Reader in = new InputStreamReader(DockingLayerTest.class.getResourceAsStream("/assets/void_reclaimer/lang/en_us.json"),
                StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(in).getAsJsonObject();
        }
    }

    /**
     * The block's plate holds every row (centred, with the text's shadow), stays clear of the crosshair's 15 px sprite, and ends where the
     * block does, so the action bar and the hint card that keep under the block keep under its plate too: seeded over screen sizes.
     */
    @Test
    void thePlateHoldsTheRowsAndKeepsTheBlocksPlace() {
        java.util.Random random = new java.util.Random(1211);
        for (int run = 0; run < 5000; run++) {
            int width = 320 + random.nextInt(1600);
            int height = 240 + random.nextInt(900);
            int widest = random.nextInt(DockingLayer.WIDEST + 1);
            int[] plate = DockingLayer.plate(width, height, widest);
            for (int rowWidth : new int[] {widest, random.nextInt(widest + 1)}) {
                int x = width / 2 - rowWidth / 2;
                assertTrue(plate[0] <= x - HudPlate.PAD && x + rowWidth + 1 + HudPlate.PAD <= plate[2],
                        "a row and its shadow inside the plate, its pad round them: " + rowWidth + " at " + width);
            }
            assertTrue(plate[1] < DockingLayer.top(height), "over the first row");
            assertTrue(plate[1] > height / 2 + 7, "clear of the crosshair");
            assertEquals(DockingLayer.bottom(height), plate[3], "ends where the block does");
            assertTrue(plate[3] >= DockingLayer.top(height) + (DockingLayer.ROWS - 1) * HudPiece.ROW + 9, "under the last row's text and shadow");
        }
    }
}
