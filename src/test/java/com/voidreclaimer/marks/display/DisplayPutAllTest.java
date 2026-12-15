package com.voidreclaimer.marks.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import com.voidreclaimer.marks.HudDisplay;
import com.voidreclaimer.marks.HudScene;
import com.voidreclaimer.marks.HudTables;
import com.voidreclaimer.marks.ProgramPanel;
import com.voidreclaimer.marks.ProgramPanels;
import com.voidreclaimer.marks.ar.ArEdits;
import com.voidreclaimer.marks.ar.ArGroup;
import com.voidreclaimer.marks.ar.ArLimits;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.annotation.Nullable;
import org.junit.jupiter.api.Test;

/**
 * {@code putAll} on the display API (the {@code display-putall} PR; docs/CC_PERIPHERALS.md, "The display API"): a table of id to object
 * read in id order, the first unsupported id named, the most one call carries, the default an addon's display gets, and the world's and
 * the HUD's batches refused whole: a refused object leaves the scene, the panel and what is sent as they were, and the answer names the
 * first refused id in id order.
 */
class DisplayPutAllTest {
    private static final ArLimits LIMITS = new ArLimits(256, 8_192, 64, 20, 512);
    private static final int LINES = 16;
    private static final int GAUGES = 8;

    private static Map<Object, Object> table(Object... pairs) {
        Map<Object, Object> table = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            table.put(pairs[i], pairs[i + 1]);
        }
        return table;
    }

    private static ArShape box() {
        return ArShape.of(new ArShape.Box(0, 0, 0, 1, 1, 1));
    }

    private static ArEdits.Entry shape(String id) {
        return new ArEdits.Entry(id, box(), ArScene.BAD_SHAPE);
    }

    private static ArEdits.Entry bad(String id) {
        return new ArEdits.Entry(id, null, ArScene.BAD_SHAPE);
    }

    private static ProgramPanels.Entry line(String id, int row, String text) {
        HudTables.Read<HudTables.Spec> read = HudTables.object(table("kind", "text", "row", (double) row, "text", text));
        HudTables.Read<HudScene.Item> placed = read.value().place(LINES, GAUGES);
        return new ProgramPanels.Entry(id, placed.value(), placed.why());
    }

    private static List<String> lines(ProgramPanels panels) {
        return panels.panels().getFirst().lines().stream().map(line -> line.index() + " " + line.text()).toList();
    }

    @Test
    void aBatchIsReadInIdOrderAndAnythingButIdsToTablesIsAMistake() {
        Map<Object, Object> objects = new HashMap<>();
        objects.put("l10", table("kind", "text"));
        objects.put("l02", table("kind", "text"));
        objects.put("a", table("kind", "gauge"));
        SortedMap<String, Map<?, ?>> read = Displays.batch(objects);
        assertEquals(List.of("a", "l02", "l10"), List.copyOf(read.keySet()));
        assertTrue(Displays.batch(Map.of()).isEmpty());
        // A list (keys 1, 2) and an id to a number are a program's mistake, thrown as a Lua error.
        assertNull(Displays.batch(table(1.0, table("kind", "text"))));
        assertNull(Displays.batch(table("a", 3.0)));
    }

    @Test
    void theFirstUnsupportedObjectInIdOrderIsNamed() {
        DisplayCapabilities caps = new HudDisplay().capabilities();
        SortedMap<String, Map<?, ?>> objects = new TreeMap<>();
        objects.put("c", table("kind", "sphere"));
        objects.put("a", table("kind", "text"));
        objects.put("b", table("kind", "box"));
        assertEquals("b", Displays.firstUnsupported(caps, objects));
        objects.remove("b");
        objects.remove("c");
        objects.put("g", table("kind", "gauge"));
        assertNull(Displays.firstUnsupported(caps, objects));
    }

    /** An addon's display: its limits as given, its puts noted, refusing the ids it is told to. */
    private static final class Addon implements DisplayTarget {
        final Map<String, Object> limits;
        final List<String> refuse;
        final List<String> put = new ArrayList<>();

        Addon(Map<String, Object> limits, List<String> refuse) {
            this.limits = limits;
            this.refuse = refuse;
        }

        @Override
        public DisplayCapabilities capabilities() {
            return new DisplayCapabilities(2, List.of("text"), List.of("panel"), List.of("rows"), List.of(), false);
        }

        @Override
        public List<String> names(DisplayComputer computer) {
            return List.of("addon");
        }

        @Override
        public @Nullable Map<String, Object> size(DisplayComputer computer, String name) {
            return null;
        }

        @Override
        public Map<String, Object> limits() {
            return limits;
        }

        @Override
        public Edit setLayer(DisplayComputer computer, String name, String layer, @Nullable Map<?, ?> options) {
            return () -> null;
        }

        @Override
        public Edit put(DisplayComputer computer, String name, String layer, String id, Map<?, ?> object) {
            return () -> {
                if (refuse.contains(id)) {
                    return "full";
                }
                put.add(id);
                return null;
            };
        }

        @Override
        public Edit remove(DisplayComputer computer, String name, String layer, String id) {
            return () -> null;
        }

        @Override
        public Edit removeLayer(DisplayComputer computer, String name, String layer) {
            return () -> null;
        }

        @Override
        public Edit clear(DisplayComputer computer, String name) {
            return () -> null;
        }
    }

    @Test
    void theMostInOneCallIsTheDisplaysObjectsAndAnAddonsDisplayTakesABatchAsPuts() {
        assertEquals(40, new Addon(Map.of("objects", 40), List.of()).mostInBatch());
        assertEquals(DisplayTarget.MOST_IN_BATCH, new Addon(Map.of("rows", 16), List.of()).mostInBatch());
        Addon addon = new Addon(Map.of(), List.of("c", "d"));
        SortedMap<String, Map<?, ?>> objects = new TreeMap<>();
        for (String id : List.of("d", "b", "c", "a")) {
            objects.put(id, table("kind", "text"));
        }
        assertEquals(new DisplayTarget.Refusal("full", "c"), addon.putAll(null, "addon", "main", objects).apply());
        assertEquals(List.of("a", "b"), addon.put, "the default puts in id order and stops at the first refused");
    }

    @Test
    void aWorldBatchIsOneChangeRefusedWholeNamingTheFirstRefusedId() {
        ArScene scene = new ArScene();
        assertNull(scene.setGroup("g", ArGroup.Options.NONE, LIMITS));
        assertNull(scene.add("g", "old", box(), LIMITS));
        Map<String, ArGroup> before = Map.copyOf(scene.groups());
        List<DisplayChange> sent = new ArrayList<>();
        // "b" and "d" are both bad: "b" is named, and "a" (put before it) is taken back.
        assertEquals(new DisplayTarget.Refusal(ArScene.BAD_SHAPE, "b"),
                ArEdits.addAll(scene, 7, "g", List.of(shape("a"), bad("b"), shape("c"), bad("d")), LIMITS, sent::add));
        assertEquals(before, scene.groups());
        assertEquals(List.of(), sent);
        // Past the scene's objects: the one that would pass is refused, and nothing goes in.
        ArLimits two = new ArLimits(2, 8_192, 64, 20, 512);
        assertEquals(new DisplayTarget.Refusal(ArScene.FULL, "y"),
                ArEdits.addAll(scene, 7, "g", List.of(shape("old"), shape("x"), shape("y")), two, sent::add));
        assertEquals(before, scene.groups());
        assertEquals(List.of(), sent);
        // Done: every object is in, and each one's change is handed on in id order.
        assertNull(ArEdits.addAll(scene, 7, "g", List.of(shape("a"), shape("b"), shape("old")), LIMITS, sent::add));
        assertEquals(List.of("old", "a", "b"), List.copyOf(scene.groups().get("g").shapes().keySet()));
        assertEquals(List.of("a", "b", "old"), sent.stream().map(change -> ((DisplayChange.Put) change).id()).toList());
    }

    @Test
    void aHudBatchIsRefusedWholeLeavingThePanelAsItWas() {
        ProgramPanels panels = new ProgramPanels();
        // No layer yet: the first object is refused, and the computer keeps no panel.
        assertEquals(new DisplayTarget.Refusal(ArScene.NO_SUCH_GROUP, "l01"),
                panels.putObjects(1, 1, "Reactor", "main", List.of(line("l01", 1, "one")), LINES, GAUGES));
        assertTrue(panels.isEmpty());
        assertNull(panels.setLayer(1, 1, "Reactor", "main", null, LINES + GAUGES, LINES, GAUGES));
        List<ProgramPanels.Entry> twelve = new ArrayList<>();
        for (int row = 1; row <= 12; row++) {
            twelve.add(line(String.format("l%02d", row), row, "line " + row));
        }
        assertNull(panels.putObjects(1, 1, "Reactor", "main", twelve, LINES, GAUGES));
        List<String> drawn = lines(panels);
        assertEquals(12, drawn.size());
        Map<String, HudScene.Item> objects = new LinkedHashMap<>(panels.scene(1).layer("main").objects());
        // "l01" changes first, then "zz" claims row 2, which "l02" holds: refused whole, "l01" put back.
        assertEquals(new DisplayTarget.Refusal(ProgramPanels.TAKEN, "zz"), panels.putObjects(1, 1, "Reactor", "main",
                List.of(line("l01", 1, "changed"), line("m", 13, "new"), line("zz", 2, "taken")), LINES, GAUGES));
        assertEquals(drawn, lines(panels));
        assertEquals(objects, panels.scene(1).layer("main").objects());
        // A table refused before the scene: named by its id, in order.
        assertEquals(new DisplayTarget.Refusal(ArScene.BAD_SHAPE, "l03"), panels.putObjects(1, 1, "Reactor", "main",
                List.of(line("l01", 1, "changed"), new ProgramPanels.Entry("l03", null, ArScene.BAD_SHAPE)), LINES, GAUGES));
        assertEquals(drawn, lines(panels));
        // Past the lines the player's computers may show: the 17th is refused, nothing goes in.
        List<ProgramPanels.Entry> past = new ArrayList<>();
        for (int row = 13; row <= 16; row++) {
            past.add(line("n" + row, row, "more"));
        }
        assertNull(panels.setLayer(2, 1, "Other", "x", null, LINES + GAUGES, LINES, GAUGES));
        assertNull(panels.putObjects(2, 1, "Other", "x", List.of(line("o", 1, "other")), LINES, GAUGES));
        assertEquals(new DisplayTarget.Refusal(ProgramPanels.TOO_MANY_LINES, "n16"),
                panels.putObjects(1, 1, "Reactor", "main", past, LINES, GAUGES));
        assertEquals(drawn, lines(panels));
        ProgramPanel first = panels.panels().getFirst();
        assertEquals("Reactor", first.title());
    }
}
