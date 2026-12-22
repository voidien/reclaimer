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
import com.voidreclaimer.marks.ar.ArMirror;
import com.voidreclaimer.marks.ar.ArScene;
import com.voidreclaimer.marks.ar.ArShape;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.TreeSet;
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

    /**
     * Random batches on one scene, and the same objects put one at a time on another, taken back when one is refused: the same answer, the
     * same scene and the same changes, through every refusal a world batch has.
     */
    @Test
    void aWorldBatchDoesWhatItsObjectsWouldOneAtATime() {
        Random random = new Random(1222);
        ArLimits small = new ArLimits(12, 700, 4, 20, 512);
        ArScene scene = new ArScene();
        ArScene single = new ArScene();
        Set<String> answers = new TreeSet<>();
        for (int round = 0; round < 3_000; round++) {
            String group = "g" + random.nextInt(3);
            if (random.nextInt(4) == 0) {
                assertEquals(single.setGroup(group, ArGroup.Options.NONE, small), scene.setGroup(group, ArGroup.Options.NONE, small));
            }
            if (random.nextInt(4) == 0) {
                assertEquals(single.removeGroup(group), scene.removeGroup(group));
            }
            List<ArEdits.Entry> objects = new ArrayList<>();
            for (int i = random.nextInt(6); i > 0; i--) {
                String id = random.nextInt(40) == 0 ? " " : "s" + random.nextInt(9);
                objects.add(switch (random.nextInt(12)) {
                    case 0 -> bad(id);
                    case 1 -> new ArEdits.Entry(id, ArShape.of(new ArShape.Sphere(0, 0, 0, -1)), ArScene.BAD_SHAPE);
                    case 2, 3, 4 -> new ArEdits.Entry(id, ArShape.of(new ArShape.Sphere(0, random.nextInt(3), 0, 1)), ArScene.BAD_SHAPE);
                    default -> new ArEdits.Entry(id, ArShape.of(new ArShape.Box(random.nextInt(3), 0, 0, 1, 1, 1)), ArScene.BAD_SHAPE);
                });
            }
            ArScene tried = single.copy();
            List<DisplayChange> singly = new ArrayList<>();
            DisplayTarget.Refusal expected = null;
            for (ArEdits.Entry entry : objects) {
                String why = ArEdits.add(tried, 7, group, entry.id(), entry.shape(), entry.why(), small, singly::add);
                if (why != null) {
                    expected = new DisplayTarget.Refusal(why, entry.id());
                    singly.clear();
                    break;
                }
            }
            single = expected == null ? tried : single;
            List<DisplayChange> sent = new ArrayList<>();
            assertEquals(expected, ArEdits.addAll(scene, 7, group, objects, small, sent::add), "round " + round);
            assertEquals(singly, sent, "round " + round);
            assertEquals(order(single), order(scene), "round " + round);
            assertEquals(single.groups(), scene.groups(), "round " + round);
            answers.add(expected == null ? "done" : expected.why());
        }
        assertEquals(new TreeSet<>(Set.of("done", ArScene.NO_SUCH_GROUP, ArScene.UNNAMED, ArScene.BAD_SHAPE, ArScene.FULL,
                ArScene.TOO_MANY_TRIANGLES)), answers, "a refusal the run never met");
    }

    private static List<String> order(ArScene scene) {
        return scene.groups().entrySet().stream().map(entry -> entry.getKey() + ":" + entry.getValue().shapes().keySet()).toList();
    }

    /**
     * A full batch put again makes little garbage: the layer is built once for all its objects on the server, and once on the client when
     * it is read. Built for each object, 256 of them make several MB on each side, 20 times a second for a program at the full rate.
     */
    @Test
    void aFullWorldBatchBuildsItsLayerOnce() {
        ArScene scene = new ArScene();
        assertNull(scene.setGroup("g", ArGroup.Options.NONE, LIMITS));
        List<ArEdits.Entry> objects = new ArrayList<>();
        for (int i = 0; i < LIMITS.shapes(); i++) {
            objects.add(shape("s" + i));
        }
        ArMirror mirror = new ArMirror(Displays.WORLD_ID);
        mirror.apply(new DisplayChange.Layer(Displays.WORLD_ID, 7, "g", ArGroup.NEW));
        List<DisplayChange> sent = new ArrayList<>();
        assertNull(ArEdits.addAll(scene, 7, "g", objects, LIMITS, sent::add));
        sent.forEach(mirror::apply);
        assertEquals(scene.groups(), mirror.groups(7));
        long server = allocated(() -> assertNull(ArEdits.addAll(scene, 7, "g", objects, LIMITS, change -> {})));
        long client = allocated(() -> {
            sent.forEach(mirror::apply);
            assertEquals(LIMITS.shapes(), mirror.groups(7).get("g").shapes().size());
        });
        assertTrue(server < 500_000, "a batch of 256 made " + server + " bytes on the server");
        assertTrue(client < 500_000, "a batch of 256 made " + client + " bytes on the client");
    }

    /** What {@code work} allocates on this thread, the least of three goes (the first loads classes). */
    private static long allocated(Runnable work) {
        com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
        long least = Long.MAX_VALUE;
        for (int go = 0; go < 3; go++) {
            long before = threads.getCurrentThreadAllocatedBytes();
            work.run();
            least = Math.min(least, threads.getCurrentThreadAllocatedBytes() - before);
        }
        return least;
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
