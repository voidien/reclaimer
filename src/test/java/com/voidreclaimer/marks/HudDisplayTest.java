package com.voidreclaimer.marks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.display.Displays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The {@code "hud"} display (the {@code display-hud2d} PR): its capabilities and limits, its tables ({@link HudTables}: rows, slots and
 * 0..1 down the display, refusals), and its scene on the panel ({@link ProgramPanels}): layers shown and hidden, a row two objects claim,
 * and the limits shared with the player's other computers.
 */
class HudDisplayTest {
    private static final int LINES = 16;
    private static final int GAUGES = 8;
    private static final int LAYERS = LINES + GAUGES;

    private static Map<Object, Object> table(Object... pairs) {
        Map<Object, Object> table = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            table.put(pairs[i], pairs[i + 1]);
        }
        return table;
    }

    private static HudScene.Item item(Map<Object, Object> table) {
        HudTables.Read<HudTables.Spec> read = HudTables.object(table);
        assertNotNull(read.value(), "the table was refused: " + read.why());
        HudTables.Read<HudScene.Item> placed = read.value().place(LINES, GAUGES);
        assertNotNull(placed.value(), "the object was not placed: " + placed.why());
        return placed.value();
    }

    private static String refusal(Map<Object, Object> table) {
        HudTables.Read<HudTables.Spec> read = HudTables.object(table);
        return read.value() == null ? read.why() : read.value().place(LINES, GAUGES).why();
    }

    @Test
    void itsCapabilitiesAndLimits() {
        DisplayCapabilities caps = new HudDisplay().capabilities();
        assertEquals(2, caps.dimensions());
        assertEquals(List.of("text", "gauge", "feed"), caps.kinds());
        assertEquals(List.of("panel"), caps.frames());
        assertEquals(List.of("rows"), caps.units());
        assertEquals(List.of(), caps.events());
        assertFalse(caps.isPublic());
        assertEquals(Map.of("rows", 16, "gauges", 8, "layers", 24, "rate", 10, "waypoints", 16, "mostWaypoints", 32),
                HudDisplay.limits(16, 8, 10, 16, 32));
        assertEquals("hud", HudDisplay.NAME);
        assertEquals("void_reclaimer:hud", Displays.HUD_ID.toString());
    }

    @Test
    void everyOtherKindAndFrameIsUnsupportedNeverDrawnAsSomethingElse() {
        DisplayCapabilities caps = new HudDisplay().capabilities();
        for (String kind : List.of("box", "line", "rect", "circle", "marker", "sphere", "item")) {
            assertEquals(Displays.UNSUPPORTED, Displays.unsupportedObject(caps, table("kind", kind, "text", "x")), kind);
        }
        assertNull(Displays.unsupportedObject(caps, table("kind", "text")));
        assertNull(Displays.unsupportedObject(caps, table("kind", "gauge")));
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedLayer(caps, table("frame", "world")));
        assertNull(Displays.unsupportedLayer(caps, table("frame", "panel")));
        // A kind the display does not draw that reaches the tables anyway is no shape, never a line.
        assertEquals(ArScene.BAD_SHAPE, HudTables.object(table("kind", "box")).why());
    }

    @Test
    void rowsSlotsAndZeroToOneDownTheDisplay() {
        assertEquals(new HudScene.Text(new ProgramPanel.Line(3, "Fuel low", 0x00FF00)),
                item(table("kind", "text", "row", 3.0, "text", "Fuel low", "colour", (double) 0x00FF00)));
        assertEquals(new HudScene.Bar(new ProgramPanel.Gauge(2, "Fuel", 0.5f, ProgramPanel.NO_COLOUR)),
                item(table("kind", "gauge", "slot", 2.0, "label", "Fuel", "value", 0.5)));
        // y from 0 to 1 is the nearest row or slot; left out it is 0, the first.
        assertEquals(1, item(table("kind", "text", "y", 0.0)).index());
        assertEquals(LINES, item(table("kind", "text", "y", 1.0)).index());
        assertEquals(9, item(table("kind", "text", "y", 0.5)).index(), "16 rows: 0.5 is 1 + round(7.5)");
        assertEquals(1, item(table("kind", "text")).index());
        assertEquals(GAUGES, item(table("kind", "gauge", "y", 1.0)).index());
        assertEquals(5, item(table("kind", "gauge", "y", 0.6)).index(), "8 slots: 0.6 is 1 + round(4.2)");
        assertEquals(1, HudTables.nearest(0.4, 1));
        assertEquals(-1, HudTables.nearest(1.01, LINES));
        assertEquals(-1, HudTables.nearest(-0.01, LINES));
        // A gauge's value is held to 0..1 and a line's text cut at 48, as the panel holds them.
        assertEquals(1f, ((HudScene.Bar) item(table("kind", "gauge", "value", 7.0))).bar().value());
        assertEquals(0f, ((HudScene.Bar) item(table("kind", "gauge", "value", -2.0))).bar().value());
        assertEquals(ProgramPanel.LONGEST_LINE, ((HudScene.Text) item(table("kind", "text", "text", "x".repeat(80)))).line().text().length());
    }

    /**
     * A camera feed ({@code cam-display-feed}): the panel's one picture, by its camera's id, a whole number from 1; it takes no row, slot
     * or {@code y}, and one with no camera, or a camera that is no whole number from 1, is no object.
     */
    @Test
    void aFeedIsThePanelsOnePictureByItsCamera() {
        assertEquals(new HudScene.Feed(12), item(table("kind", "feed", "camera", 12.0)));
        assertTrue(item(table("kind", "feed", "camera", 12.0, "row", 3.0)).feed(), "a row turned a feed into a line");
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "feed")), "a feed with no camera");
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "feed", "camera", 0.0)), "camera 0");
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "feed", "camera", 2.5)), "a camera that is no whole number");
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "feed", "camera", "12")), "a camera as text");
    }

    @Test
    void placesPastTheDisplayAndTablesOfTheWrongTypesAreRefused() {
        assertEquals(ProgramPanels.NO_SUCH_LINE, refusal(table("kind", "text", "row", 17.0)));
        assertEquals(ProgramPanels.NO_SUCH_LINE, refusal(table("kind", "text", "row", 0.0)));
        assertEquals(ProgramPanels.NO_SUCH_LINE, refusal(table("kind", "text", "row", 1e12)));
        assertEquals(ProgramPanels.NO_SUCH_LINE, refusal(table("kind", "text", "y", 1.5)));
        assertEquals(ProgramPanels.NO_SUCH_GAUGE, refusal(table("kind", "gauge", "slot", 9.0)));
        assertEquals(ProgramPanels.NO_SUCH_GAUGE, refusal(table("kind", "gauge", "y", -0.5)));
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "text", "row", 2.5)));
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "text", "row", 2.0, "y", 0.5)), "a row and a y both");
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "text", "row", "2")));
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "text", "text", 5.0)));
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "text", "colour", "not a colour")));
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", "gauge", "value", "full")));
        assertEquals(ArScene.BAD_SHAPE, refusal(table("kind", 3.0)));
        assertEquals(ArScene.BAD_SHAPE, refusal(table()));
        assertEquals(ArScene.BAD_GROUP, HudTables.shown(table("shown", "no")).why());
        assertEquals(ArScene.BAD_GROUP, HudTables.shown(table("frame", 2.0)).why());
        assertEquals(Boolean.FALSE, HudTables.shown(table("shown", false, "frame", "panel")).value());
        assertNull(HudTables.shown(null).value());
        assertNull(HudTables.shown(table("x", 4.0)).value(), "an option it does not know is let be");
    }

    @Test
    void aLayerHiddenKeepsItsLinesAndGaugesAndShownPutsThemBack() {
        ProgramPanels panels = new ProgramPanels();
        assertEquals(ArScene.NO_SUCH_GROUP, panels.putObject(1, 1, "Reactor", "main", "fuel", item(table("kind", "text", "row", 1.0)),
                LINES, GAUGES), "a put into a layer never set");
        assertNull(panels.setLayer(1, 1, "Reactor", "main", null, LAYERS, LINES, GAUGES));
        assertNull(panels.putObject(1, 1, "Reactor", "main", "status", item(table("kind", "text", "row", 1.0, "text", "Online")), LINES, GAUGES));
        assertNull(panels.putObject(1, 1, "Reactor", "main", "fuel", item(table("kind", "gauge", "slot", 1.0, "label", "Fuel", "value", 0.8)),
                LINES, GAUGES));
        ProgramPanel panel = panels.panels().getFirst();
        assertEquals("Online", panel.lines().getFirst().text());
        assertEquals(0.8f, panel.gauges().getFirst().value(), 1e-6);

        assertNull(panels.setLayer(1, 1, "Reactor", "main", false, LAYERS, LINES, GAUGES));
        assertTrue(panels.panels().isEmpty(), "a hidden layer's lines stayed on the HUD");
        assertEquals(0, panels.lines());
        assertEquals(2, panels.scene(1).layer("main").objects().size(), "hiding lost the objects");
        assertFalse(panels.isEmpty(), "a computer with only hidden layers was forgotten");
        // A hidden layer's object can still change; it shows when the layer does.
        assertNull(panels.putObject(1, 1, "Reactor", "main", "status", item(table("kind", "text", "row", 1.0, "text", "Docked")), LINES, GAUGES));
        assertTrue(panels.panels().isEmpty());
        assertNull(panels.setLayer(1, 1, "Reactor", "main", true, LAYERS, LINES, GAUGES));
        assertEquals("Docked", panels.panels().getFirst().lines().getFirst().text());
        assertEquals(1, panels.gauges());

        assertNull(panels.removeObject(1, 1, "Reactor", "main", "fuel"));
        assertEquals(0, panels.gauges());
        assertEquals(ArScene.NO_SUCH_SHAPE, panels.removeObject(1, 1, "Reactor", "main", "fuel"));
        assertNull(panels.removeLayer(1, 1, "Reactor", "main"));
        assertEquals(ArScene.NO_SUCH_GROUP, panels.removeLayer(1, 1, "Reactor", "main"));
        assertTrue(panels.isEmpty(), "a computer with nothing left stayed");
    }

    @Test
    void aRowAnotherObjectHoldsIsTakenHiddenOnesToo() {
        ProgramPanels panels = new ProgramPanels();
        panels.setLayer(1, 1, "", "a", null, LAYERS, LINES, GAUGES);
        panels.setLayer(1, 1, "", "b", false, LAYERS, LINES, GAUGES);
        assertNull(panels.putObject(1, 1, "", "b", "hidden", item(table("kind", "text", "row", 4.0)), LINES, GAUGES));
        assertEquals(ProgramPanels.TAKEN, panels.putObject(1, 1, "", "a", "x", item(table("kind", "text", "row", 4.0)), LINES, GAUGES),
                "a row a hidden layer holds was given to another");
        assertNull(panels.putObject(1, 1, "", "a", "x", item(table("kind", "text", "row", 5.0, "text", "first")), LINES, GAUGES));
        assertEquals(ProgramPanels.TAKEN, panels.putObject(1, 1, "", "a", "y", item(table("kind", "text", "row", 5.0)), LINES, GAUGES),
                "the later put took the row from the earlier");
        assertEquals("first", panels.panels().getFirst().lines().getFirst().text());
        // A gauge's slot 5 is not a line's row 5; the object itself may move to its own row again or to a free one.
        assertNull(panels.putObject(1, 1, "", "a", "g", item(table("kind", "gauge", "slot", 5.0)), LINES, GAUGES));
        assertNull(panels.putObject(1, 1, "", "a", "x", item(table("kind", "text", "row", 5.0, "text", "again")), LINES, GAUGES));
        assertNull(panels.putObject(1, 1, "", "a", "x", item(table("kind", "text", "row", 6.0, "text", "moved")), LINES, GAUGES));
        assertEquals(List.of(6), panels.panels().getFirst().lines().stream().map(ProgramPanel.Line::index).toList(),
                "a moved object left its old row drawn");
        // Another computer's rows are its own.
        panels.setLayer(2, 1, "", "a", null, LAYERS, LINES, GAUGES);
        assertNull(panels.putObject(2, 1, "", "a", "x", item(table("kind", "text", "row", 6.0)), LINES, GAUGES));
    }

    @Test
    void theLimitsAreSharedWithTheOtherComputers() {
        ProgramPanels panels = new ProgramPanels();
        panels.setLayer(2, 1, "", "other", null, LAYERS, LINES, GAUGES);
        for (int i = 1; i <= 10; i++) {
            assertNull(panels.putObject(2, 1, "", "other", "other " + i, item(table("kind", "text", "row", (double) i)), LINES, GAUGES));
        }
        panels.setLayer(1, 1, "", "base", null, LAYERS, LINES, GAUGES);
        for (int i = 1; i <= 4; i++) {
            assertNull(panels.putObject(1, 1, "", "base", "mine " + i, item(table("kind", "text", "row", (double) i)), LINES, GAUGES));
        }
        panels.setLayer(1, 1, "", "a", null, LAYERS, LINES, GAUGES);
        assertNull(panels.putObject(1, 1, "", "a", "last", item(table("kind", "text", "row", 9.0)), LINES, GAUGES));
        assertNull(panels.putObject(1, 1, "", "a", "next", item(table("kind", "text", "row", 10.0)), LINES, GAUGES));
        assertEquals(16, panels.lines());
        assertEquals(ProgramPanels.TOO_MANY_LINES, panels.putObject(1, 1, "", "a", "one more", item(table("kind", "text", "row", 12.0)),
                LINES, GAUGES), "a 17th line over this computer's layers and another computer's");
        // An object already there changes with no new room.
        assertNull(panels.putObject(1, 1, "", "base", "mine 2", item(table("kind", "text", "row", 2.0, "text", "mine now")), LINES, GAUGES));
        assertEquals(16, panels.lines());
        assertEquals("mine now", panels.panels().get(1).lines().get(1).text());
        // Moving the object at the limit needs no new room either.
        assertNull(panels.putObject(1, 1, "", "a", "last", item(table("kind", "text", "row", 11.0)), LINES, GAUGES));
        // Hidden, then the room taken by another computer, then shown: refused whole, and the layer stays hidden with its objects.
        assertNull(panels.setLayer(1, 1, "", "a", false, LAYERS, LINES, GAUGES));
        assertEquals(14, panels.lines());
        assertNull(panels.putObject(2, 1, "", "other", "other 11", item(table("kind", "text", "row", 11.0)), LINES, GAUGES));
        assertNull(panels.putObject(2, 1, "", "other", "other 12", item(table("kind", "text", "row", 12.0)), LINES, GAUGES));
        assertEquals(ProgramPanels.TOO_MANY_LINES, panels.setLayer(1, 1, "", "a", true, LAYERS, LINES, GAUGES));
        assertFalse(panels.scene(1).layer("a").shown());
        assertEquals(2, panels.scene(1).layer("a").objects().size(), "a refused show lost the layer's objects");
        assertEquals(16, panels.lines());
        assertNull(panels.removeObject(2, 1, "", "other", "other 12"));
        assertEquals(ProgramPanels.TOO_MANY_LINES, panels.setLayer(1, 1, "", "a", true, LAYERS, LINES, GAUGES),
                "the layer needs two lines and one was freed");
        assertNull(panels.removeObject(2, 1, "", "other", "other 11"));
        assertNull(panels.setLayer(1, 1, "", "a", true, LAYERS, LINES, GAUGES));
        assertEquals(16, panels.lines());
    }

    @Test
    void gaugesShareTheirLimitAndLayersHaveACap() {
        ProgramPanels panels = new ProgramPanels();
        panels.setLayer(1, 1, "", "g", null, LAYERS, LINES, GAUGES);
        for (int i = 1; i <= GAUGES; i++) {
            assertNull(panels.putObject(1, 1, "", "g", "g" + i, item(table("kind", "gauge", "slot", (double) i)), LINES, GAUGES));
        }
        panels.setLayer(2, 1, "", "g", null, LAYERS, LINES, GAUGES);
        assertEquals(ProgramPanels.TOO_MANY_GAUGES, panels.putObject(2, 1, "", "g", "other", item(table("kind", "gauge", "slot", 1.0)),
                LINES, GAUGES), "another computer's gauge passed the limit over the player's computers");
        for (int i = 2; i <= LAYERS; i++) {
            assertNull(panels.setLayer(1, 1, "", "layer " + i, null, LAYERS, LINES, GAUGES));
        }
        assertEquals(ArScene.TOO_MANY_GROUPS, panels.setLayer(1, 1, "", "one more", null, LAYERS, LINES, GAUGES));
        assertNull(panels.setLayer(1, 1, "", "g", null, LAYERS, LINES, GAUGES), "a layer already there could not be set at the cap");
    }

    @Test
    void clearARebootAndAGoneComputerTakeTheScene() {
        ProgramPanels panels = new ProgramPanels();
        panels.setLayer(1, 1, "", "a", false, LAYERS, LINES, GAUGES);
        panels.putObject(1, 1, "", "a", "x", item(table("kind", "text", "row", 1.0)), LINES, GAUGES);
        assertTrue(panels.clear(1));
        assertNull(panels.scene(1));
        panels.setLayer(1, 1, "", "a", null, LAYERS, LINES, GAUGES);
        panels.putObject(1, 1, "", "a", "x", item(table("kind", "text", "row", 1.0)), LINES, GAUGES);
        // A draw from the next boot starts afresh: the old layer is gone.
        assertEquals(ArScene.NO_SUCH_GROUP, panels.putObject(1, 2, "", "a", "x", item(table("kind", "text", "row", 1.0)), LINES, GAUGES));
        assertTrue(panels.dropIf((computer, boot) -> computer == 1));
        assertTrue(panels.isEmpty());
    }
}
