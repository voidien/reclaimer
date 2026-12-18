package com.voidreclaimer.shipcam;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.display.Displays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * The Video Screen as a display (cam-screen-display): what it draws and refuses, how a program's places become the screen's pixels, what
 * falls off the face, its scene's limits and lifetime by boot, and the bytes it rides to clients.
 */
class ScreenDisplayTest {
    private static final ScreenScene.Limits LIMITS = new ScreenScene.Limits(3, 2);

    private static ScreenObjects.Shape shape(Object... pairs) {
        Map<Object, Object> table = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            table.put(pairs[i], pairs[i + 1]);
        }
        ScreenObjects.Read<ScreenObjects.Shape> read = ScreenObjects.shape(table);
        assertNotNull(read.value(), "refused: " + read.why());
        return read.value();
    }

    private static String why(Object... pairs) {
        Map<Object, Object> table = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            table.put(pairs[i], pairs[i + 1]);
        }
        ScreenObjects.Read<ScreenObjects.Shape> read = ScreenObjects.shape(table);
        assertNull(read.value());
        return read.why();
    }

    private static ScreenObjects.Change change(Map<?, ?> options) {
        return ScreenObjects.options(options).value();
    }

    @Test
    void itIsAPublicFlatDisplayOfTheMonitorsKindsInPixelsOrShares() {
        DisplayCapabilities capabilities = new ScreenDisplay().capabilities();
        assertEquals(2, capabilities.dimensions());
        assertTrue(capabilities.isPublic());
        assertEquals(List.of("text", "rect", "line", "gauge"), capabilities.kinds());
        assertEquals(List.of("screen"), capabilities.frames());
        assertEquals(List.of("pixels", "0..1"), capabilities.units());
        assertEquals(List.of(), capabilities.events());
        // A feed is not drawn on a screen, which shows its own: the global refuses it before the target sees it.
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedObject(capabilities, Map.of("kind", "feed", "camera", 3.0)));
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedObject(capabilities, Map.of("kind", "box")));
        assertEquals(Displays.UNSUPPORTED, Displays.unsupportedLayer(capabilities, Map.of("frame", "world")));
        assertNull(Displays.unsupportedLayer(capabilities, Map.of("frame", "screen")));
    }

    @Test
    void aJoinedScreenIsThirtyTwoPixelsAScreenEachWay() {
        assertEquals(Map.of("width", 32, "height", 32, "wide", 1, "high", 1), ScreenDisplay.size(1, 1));
        assertEquals(Map.of("width", 256, "height", 192, "wide", 8, "high", 6), ScreenDisplay.size(8, 6));
    }

    @Test
    void eachKindReadsItsFieldsAndDefaults() {
        ScreenObjects.Shape text = shape("kind", "text", "text", "Dock 3", "x", 4.0, "y", 2.0);
        assertEquals(new ScreenObjects.Text("Dock 3", 4, 2, 0, ScreenObjects.NONE), text.form());
        assertEquals(ScreenObjects.WHITE, text.colour());
        assertEquals(1f, text.alpha());
        assertEquals(new ScreenObjects.Rect(0, 0, 1, 1, true), shape("kind", "rect").form());
        assertEquals(new ScreenObjects.Rect(1, 2, 3, 4, false), shape("kind", "rect", "x", 1.0, "y", 2.0, "w", 3.0, "h", 4.0, "fill", false).form());
        assertEquals(new ScreenObjects.Line(0, 0, 10, 5, 0), shape("kind", "line", "x2", 10.0, "y2", 5.0).form());
        ScreenObjects.Shape gauge = shape("kind", "gauge", "w", 40.0, "value", 1.5, "label", "Fuel");
        assertEquals(new ScreenObjects.Gauge(0, 0, 40, 0, 1, "Fuel", ScreenObjects.GREY, ScreenObjects.WHITE), gauge.form());
        assertEquals(ScreenObjects.LIME, gauge.colour());
        assertEquals(0x00FFFF, shape("kind", "rect", "colour", "#00FFFF").colour());
        assertEquals(0.25f, shape("kind", "rect", "alpha", 0.25).alpha());
        assertEquals("Red", ((ScreenObjects.Text) shape("kind", "text", "text", "§cRed").form()).text());
    }

    @Test
    void aKindItLacksIsUnsupportedAndAWrongFieldIsABadObject() {
        assertEquals(Displays.UNSUPPORTED, why("kind", "circle"));
        assertEquals(Displays.UNSUPPORTED, why("kind", "feed", "camera", 1.0));
        assertEquals(ArScene.BAD_SHAPE, why("x", 1.0));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "text"));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "text", "text", ""));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "text", "text", "x".repeat(65)));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "rect", "x", "left"));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "rect", "x", 1025.0));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "rect", "w", 0.0));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "rect", "w", Double.NaN));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "rect", "fill", "yes"));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "rect", "alpha", 1.5));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "rect", "colour", "puce"));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "line", "width", -1.0));
        assertEquals(ArScene.BAD_SHAPE, why("kind", "gauge", "label", 4.0));
        // A field it does not know is left alone, so a layer mirrored from the HUD keeps its own fields.
        assertNotNull(shape("kind", "text", "text", "hi", "row", 3.0));
    }

    @Test
    void aLayerTakesPixelsOrSharesAnOffsetAndShownAndNoOtherUnits() {
        ScreenObjects.Options made = change(Map.of("units", "0..1", "x", 0.5, "y", 0.25)).over(ScreenObjects.Options.NEW);
        assertEquals(new ScreenObjects.Options(true, 0.5f, 0.25f, true), made);
        assertEquals(new ScreenObjects.Options(true, 0.5f, 0.25f, false), change(Map.of("shown", false)).over(made));
        assertEquals(new ScreenObjects.Options(false, 0.5f, 0.25f, true), change(Map.of("units", "pixels")).over(made));
        assertEquals(made, change(Map.of("public", true, "frame", "screen")).over(made));
        assertEquals(ScreenObjects.Options.NEW, change(null).over(ScreenObjects.Options.NEW));
        assertEquals(Displays.UNSUPPORTED, ScreenObjects.options(Map.of("units", "cells")).why());
        assertEquals(ArScene.BAD_GROUP, ScreenObjects.options(Map.of("units", 1.0)).why());
        assertEquals(ArScene.BAD_GROUP, ScreenObjects.options(Map.of("shown", "no")).why());
        assertEquals(ArScene.BAD_GROUP, ScreenObjects.options(Map.of("x", 2000.0)).why());
    }

    @Test
    void placesArePixelsFromTheTopLeftOrSharesOfTheWholeJoinedScreen() {
        assertEquals(10f, ScreenSpace.x(false, 10, 3));
        assertEquals(48f, ScreenSpace.x(true, 0.5f, 3));
        assertEquals(96f, ScreenSpace.x(true, 1, 3));
        assertEquals(16f, ScreenSpace.y(true, 0.25f, 2));
        assertEquals(7f, ScreenSpace.y(false, 7, 2));
    }

    @Test
    void whatFallsOffTheFaceIsCutAway() {
        assertEquals(new ScreenSpace.Box(0, 0, 4, 6), ScreenSpace.clip(new ScreenSpace.Box(-4, -2, 8, 8), 32, 32));
        assertEquals(new ScreenSpace.Box(30, 30, 2, 2), ScreenSpace.clip(new ScreenSpace.Box(30, 30, 10, 10), 32, 32));
        assertNull(ScreenSpace.clip(new ScreenSpace.Box(40, 0, 4, 4), 32, 32));
        assertEquals(new ScreenSpace.Segment(0, 5, 32, 5), ScreenSpace.clipLine(new ScreenSpace.Segment(-10, 5, 50, 5), 32, 32));
        assertEquals(new ScreenSpace.Segment(0, 0, 32, 32), ScreenSpace.clipLine(new ScreenSpace.Segment(-8, -8, 40, 40), 32, 32));
        assertNull(ScreenSpace.clipLine(new ScreenSpace.Segment(-8, 40, 40, 40), 32, 32));
        assertTrue(ScreenSpace.textFits(0, 0, 9, 32, 32));
        assertFalse(ScreenSpace.textFits(0, 24, 9, 32, 32));
        assertFalse(ScreenSpace.textFits(-1, 0, 9, 32, 32));
        assertFalse(ScreenSpace.textFits(32, 0, 9, 32, 32));
        ScreenSpace.Box[] edges = ScreenSpace.edges(new ScreenSpace.Box(0, 0, 10, 6), 1);
        assertArrayEquals(new ScreenSpace.Box[] {new ScreenSpace.Box(0, 0, 10, 1), new ScreenSpace.Box(0, 5, 10, 1), new ScreenSpace.Box(0, 1, 1, 4),
                new ScreenSpace.Box(9, 1, 1, 4)}, edges);
    }

    /**
     * A line's quad stays on the face however wide it is asked to be: the review's case, a width of 1,024 across a 1 by 1 screen (32 by
     * 32 pixels), and a line of no length drawn as a square; a thin line inside the face keeps its corners.
     */
    @Test
    void aLinesWidthIsCutToTheFace() {
        float[] wide = ScreenSpace.lineCorners(new ScreenSpace.Segment(0, 16, 32, 16), 1024 * 32, 32, 32);
        float[] dot = ScreenSpace.lineCorners(new ScreenSpace.Segment(30, 30, 30, 30), 500, 32, 32);
        for (float[] corners : List.of(wide, dot)) {
            for (int i = 0; i < 8; i += 2) {
                assertTrue(corners[i] >= 0 && corners[i] <= 32 && corners[i + 1] >= 0 && corners[i + 1] <= 32,
                        "a corner is off the face: " + java.util.Arrays.toString(corners));
            }
        }
        assertArrayEquals(new float[] {0, 32, 0, 0, 32, 0, 32, 32}, wide, 1e-4f);
        assertArrayEquals(new float[] {32, 14, 14, 14, 14, 32, 32, 32}, dot, 1e-4f);
        assertArrayEquals(new float[] {4, 18, 4, 14, 28, 14, 28, 18}, ScreenSpace.lineCorners(new ScreenSpace.Segment(4, 16, 28, 16), 4, 32, 32), 1e-4f);
    }

    @Test
    void eachComputerKeepsItsOwnObjectsAndLayersWithinTheLimits() {
        ScreenScene scene = new ScreenScene();
        ScreenObjects.Change none = change(null);
        assertEquals(ArScene.NO_SUCH_GROUP, scene.put(1, 0, "a", "x", shape("kind", "rect"), LIMITS));
        assertNull(scene.setLayer(1, 0, "a", none, LIMITS));
        assertNull(scene.setLayer(1, 0, "b", none, LIMITS));
        assertEquals(ArScene.TOO_MANY_GROUPS, scene.setLayer(1, 0, "c", none, LIMITS));
        assertNull(scene.setLayer(2, 0, "c", none, LIMITS));
        for (String id : List.of("p", "q", "r")) {
            assertNull(scene.put(1, 0, "a", id, shape("kind", "rect"), LIMITS));
        }
        assertEquals(ArScene.FULL, scene.put(1, 0, "b", "s", shape("kind", "rect"), LIMITS));
        assertNull(scene.put(1, 0, "a", "p", shape("kind", "line"), LIMITS), "an object already there can always change");
        assertEquals(List.of("p", "q", "r"), List.copyOf(scene.layers().get(1).get("a").objects().keySet()), "a replaced object keeps its place");
        assertEquals(ArScene.UNNAMED, scene.setLayer(1, 0, "", none, LIMITS));
        assertEquals(ArScene.BAD_NAME, scene.put(2, 0, "c", "x".repeat(33), shape("kind", "rect"), LIMITS));
        assertEquals(ArScene.NO_SUCH_SHAPE, scene.remove(1, 0, "a", "zz"));
        assertNull(scene.remove(1, 0, "a", "q"));
        assertNull(scene.removeLayer(2, 0, "c"));
        assertEquals(List.of(1), List.copyOf(scene.layers().keySet()), "a computer with no layers left is let go");
    }

    @Test
    void aBatchIsPutWholeOrNotAtAll() {
        ScreenScene scene = new ScreenScene();
        scene.setLayer(1, 0, "a", change(null), LIMITS);
        DisplayTarget.Refusal refused = scene.putAll(1, 0, "a", List.of(new ScreenScene.Entry("m", shape("kind", "rect"), null),
                new ScreenScene.Entry("n", null, ArScene.BAD_SHAPE)), LIMITS);
        assertEquals(new DisplayTarget.Refusal(ArScene.BAD_SHAPE, "n"), refused);
        assertTrue(scene.layers().get(1).get("a").objects().isEmpty(), "a refused batch left " + scene.layers());
        assertNull(scene.putAll(1, 0, "a", List.of(new ScreenScene.Entry("m", shape("kind", "rect"), null)), LIMITS));
        assertEquals(1, scene.layers().get(1).get("a").objects().size());
        assertEquals(ArScene.NO_SUCH_GROUP, scene.putAll(1, 0, "z", List.of(new ScreenScene.Entry("m", shape("kind", "rect"), null)), LIMITS).why());
    }

    @Test
    void aRebootLetsTheOldScenesGoAndPastSixteenComputersIsFull() {
        ScreenScene scene = new ScreenScene();
        scene.setLayer(1, 5, "a", change(null), LIMITS);
        assertFalse(scene.takeDropped());
        assertEquals(ArScene.NO_SUCH_GROUP, scene.put(1, 6, "a", "x", shape("kind", "rect"), LIMITS));
        assertTrue(scene.takeDropped(), "clients are told the old boot's layers went, though the call was refused");
        assertTrue(scene.isEmpty());
        for (int id = 1; id <= ScreenScene.MOST_COMPUTERS; id++) {
            assertNull(scene.setLayer(id, 0, "a", change(null), LIMITS));
        }
        assertEquals(ArScene.FULL, scene.setLayer(99, 0, "a", change(null), LIMITS));
        assertTrue(scene.clear(3));
        assertNull(scene.setLayer(99, 0, "a", change(null), LIMITS));
        assertTrue(scene.clearAll());
        assertTrue(scene.isEmpty());
    }

    @Test
    void theSceneRidesItsBytesWhole() {
        ScreenScene scene = new ScreenScene();
        scene.setLayer(7, 0, "hud", change(Map.of("units", "0..1", "x", 0.1)), LIMITS);
        scene.put(7, 0, "hud", "t", shape("kind", "text", "text", "Fuel", "background", "black", "size", 0.1), LIMITS);
        scene.put(7, 0, "hud", "g", shape("kind", "gauge", "w", 0.5, "value", 0.4, "label", "40%", "alpha", 0.5), LIMITS);
        scene.put(7, 0, "hud", "l", shape("kind", "line", "x2", 1.0, "y2", 1.0, "width", 0.02, "colour", "red"), LIMITS);
        scene.setLayer(9, 3, "box", change(Map.of("shown", false)), LIMITS);
        scene.put(9, 3, "box", "r", shape("kind", "rect", "w", 10.0, "h", 4.0, "fill", false), LIMITS);
        Map<Integer, Map<String, ScreenScene.Layer>> back = ScreenScene.decode(scene.encode());
        assertEquals(scene.layers(), back);
        assertEquals(List.of(7, 9), List.copyOf(back.keySet()));
        assertEquals(List.of("t", "g", "l"), List.copyOf(back.get(7).get("hud").objects().keySet()));
        assertInstanceOf(ScreenObjects.Gauge.class, back.get(7).get("hud").objects().get("g").form());
        assertEquals(Map.of(), ScreenScene.decode(new ScreenScene().encode()));
        assertEquals(Map.of(), ScreenScene.decode(new byte[] {5, 1, 2}));
    }
}
