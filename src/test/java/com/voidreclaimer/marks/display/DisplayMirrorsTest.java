package com.voidreclaimer.marks.display;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.voidreclaimer.api.display.DisplayCapabilities;
import com.voidreclaimer.api.display.DisplayComputer;
import com.voidreclaimer.api.display.DisplayTarget;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * {@code display.mirror} and {@code display.unmirror} (the {@code display-mirror} PR; docs/design/ui.md, "Mirroring"), the owner's answers
 * of 2026-12-17 one by one, on displays of the test's own that keep their layers in a map: live, refused across 2D and 3D, the first display
 * owns the layer, a display's refusal is an error naming it with nothing half shown, forgotten at a reset, and private never public.
 */
class DisplayMirrorsTest {
    private static final DisplayComputer COMPUTER = new DisplayComputer(null, 7, null, 1, null, BlockPos.ZERO);

    /** A display that keeps each layer's options and objects, takes at most {@code most} objects and {@code rate} counted changes. */
    private static class Kept implements DisplayTarget {
        final DisplayCapabilities capabilities;
        final Map<String, Map<Object, Object>> options = new LinkedHashMap<>();
        final Map<String, Map<String, Map<?, ?>>> layers = new LinkedHashMap<>();
        int most = 100;
        int rate = 100;

        Kept(int dimensions, boolean isPublic, String... frames) {
            this(new DisplayCapabilities(dimensions, dimensions == 3 ? List.of("box", "sphere") : List.of("text"), List.of(frames),
                    List.of("blocks"), List.of(), isPublic));
        }

        Kept(DisplayCapabilities capabilities) {
            this.capabilities = capabilities;
        }

        private @Nullable String counted() {
            return rate-- <= 0 ? "too_fast" : null;
        }

        @Override
        public DisplayCapabilities capabilities() {
            return capabilities;
        }

        @Override
        public List<String> names(DisplayComputer computer) {
            return List.of();
        }

        @Override
        public @Nullable Map<String, Object> size(DisplayComputer computer, String name) {
            return null;
        }

        @Override
        public Map<String, Object> limits() {
            return Map.of("objects", most);
        }

        @Override
        public Edit setLayer(DisplayComputer computer, String name, String layer, @Nullable Map<?, ?> options) {
            return () -> {
                String why = counted();
                if (why != null) {
                    return why;
                }
                if (capabilities.isPublic() && !layers.containsKey(layer) && (options == null || !Boolean.TRUE.equals(options.get("public")))) {
                    return "private";
                }
                layers.computeIfAbsent(layer, key -> new TreeMap<>());
                Map<Object, Object> kept = this.options.computeIfAbsent(layer, key -> new HashMap<>());
                if (options != null) {
                    kept.putAll(options);
                }
                return null;
            };
        }

        @Override
        public Edit put(DisplayComputer computer, String name, String layer, String id, Map<?, ?> object) {
            return () -> {
                String why = counted();
                if (why != null) {
                    return why;
                }
                Map<String, Map<?, ?>> objects = layers.get(layer);
                if (objects == null) {
                    return "no_such_layer";
                }
                if (!objects.containsKey(id) && objects.size() >= most) {
                    return "too_many_objects";
                }
                objects.put(id, object);
                return null;
            };
        }

        @Override
        public Batch putAll(DisplayComputer computer, String name, String layer, SortedMap<String, Map<?, ?>> objects) {
            return () -> {
                String why = counted();
                if (why != null) {
                    return new Refusal(why, null);
                }
                Map<String, Map<?, ?>> kept = layers.get(layer);
                if (kept == null) {
                    return new Refusal("no_such_layer", null);
                }
                Map<String, Map<?, ?>> after = new TreeMap<>(kept);
                after.putAll(objects);
                if (after.size() > most) {
                    return new Refusal("too_many_objects", objects.lastKey());
                }
                kept.putAll(objects);
                return null;
            };
        }

        @Override
        public Edit remove(DisplayComputer computer, String name, String layer, String id) {
            return () -> {
                String why = counted();
                if (why != null) {
                    return why;
                }
                Map<String, Map<?, ?>> objects = layers.get(layer);
                return objects == null || objects.remove(id) == null ? "no_such_object" : null;
            };
        }

        @Override
        public Edit removeLayer(DisplayComputer computer, String name, String layer) {
            return () -> {
                String why = counted();
                if (why != null) {
                    return why;
                }
                options.remove(layer);
                return layers.remove(layer) == null ? "no_such_layer" : null;
            };
        }

        @Override
        public Edit clear(DisplayComputer computer, String name) {
            return () -> {
                layers.clear();
                options.clear();
                return null;
            };
        }
    }

    /** A display that says which layers it still keeps, as the built-in ones do, and lets one go on its own ({@link Program#letGo}). */
    private static final class Holder extends Kept implements LayerHolder {
        boolean reached = true;

        Holder(int dimensions, boolean isPublic, String... frames) {
            super(dimensions, isPublic, frames);
        }

        @Override
        public boolean holds(DisplayComputer computer, String name, String layer) {
            return !reached || layers.containsKey(layer);
        }
    }

    private static Map<Object, Object> table(Object... pairs) {
        Map<Object, Object> table = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            table.put(pairs[i], pairs[i + 1]);
        }
        return table;
    }

    private static Map<Object, Object> box() {
        return table("kind", "box");
    }

    /** A program's calls on one computer: its mirrors and its displays by name. */
    private static final class Program {
        final DisplayMirrors mirrors = new DisplayMirrors();
        final Map<String, Kept> displays = new LinkedHashMap<>();

        Kept add(String name, Kept display) {
            displays.put(name, display);
            return display;
        }

        /** The display lets {@code layer} go on its own, as the world does when the Mk II leaves the core. */
        void letGo(String display, String layer) {
            displays.get(display).layers.remove(layer);
            displays.get(display).options.remove(layer);
        }

        DisplayMirrors.Display at(String name) {
            return new DisplayMirrors.Display(name, displays.get(name));
        }

        DisplayMirrors.Answer setLayer(String display, String layer, @Nullable Map<?, ?> options) {
            return mirrors.setLayer(COMPUTER, at(display), layer, options, displays.get(display).setLayer(COMPUTER, display, layer, options));
        }

        DisplayMirrors.Answer put(String display, String layer, String id, Map<?, ?> object) {
            return mirrors.put(COMPUTER, at(display), layer, id, object, displays.get(display).put(COMPUTER, display, layer, id, object));
        }

        DisplayMirrors.Answer putAll(String display, String layer, SortedMap<String, Map<?, ?>> objects) {
            return mirrors.putAll(COMPUTER, at(display), layer, objects, displays.get(display).putAll(COMPUTER, display, layer, objects));
        }

        DisplayMirrors.Answer remove(String display, String layer, String id) {
            return mirrors.remove(COMPUTER, at(display), layer, id, displays.get(display).remove(COMPUTER, display, layer, id));
        }

        DisplayMirrors.Answer removeLayer(String display, String layer) {
            return mirrors.removeLayer(COMPUTER, at(display), layer, displays.get(display).removeLayer(COMPUTER, display, layer));
        }

        DisplayMirrors.Answer clear(String display) {
            return mirrors.clear(COMPUTER, at(display), displays.get(display).clear(COMPUTER, display));
        }

        DisplayMirrors.Answer mirror(String layer, String... names) {
            List<DisplayMirrors.Display> out = new ArrayList<>();
            for (String name : names) {
                out.add(at(name));
            }
            return mirrors.mirror(COMPUTER, layer, out);
        }
    }

    /** Two 3D displays the player alone sees ({@code world}, {@code other}), a public 3D one ({@code top}) and a 2D one ({@code hud}). */
    private static Program program() {
        Program program = new Program();
        program.add("world", new Holder(3, false, "world", "body"));
        program.add("other", new Holder(3, false, "world"));
        program.add("top", new Holder(3, true, "projector"));
        program.add("hud", new Holder(2, false, "cells"));
        return program;
    }

    @Test
    void aMirrorCopiesTheLayerAndFollowsEveryLaterChange() {
        Program program = program();
        assertTrue(program.setLayer("world", "marks", table("x", 4.0, "frame", "body", "keepWorld", true)).done());
        assertTrue(program.put("world", "marks", "a", box()).done());
        assertTrue(program.mirror("marks", "world", "other").done());
        Kept other = program.displays.get("other");
        assertEquals(Set.of("a"), other.layers.get("marks").keySet());
        // The copy is placed by what was given: no frame the display lacks, and no frame move.
        assertEquals(table("x", 4.0), other.options.get("marks"));

        assertTrue(program.put("world", "marks", "b", box()).done());
        assertTrue(program.putAll("world", "marks", new TreeMap<>(Map.of("c", box(), "d", box()))).done());
        assertTrue(program.remove("world", "marks", "a").done());
        assertTrue(program.setLayer("world", "marks", table("shown", false, "frame", "world", "keepPlace", true)).done());
        assertEquals(Set.of("b", "c", "d"), other.layers.get("marks").keySet());
        assertEquals(false, other.options.get("marks").get("shown"));
        assertEquals(table("x", 4.0, "shown", false, "frame", "world"), other.options.get("marks"), "a frame move reached the mirror");
        assertEquals(List.of("other"), program.mirrors.mirroredOn("world", "marks"));
    }

    @Test
    void aLayerOfTheOtherDimensionsIsALuaErrorNamingTheDisplay() {
        Program program = program();
        program.setLayer("world", "marks", null);
        DisplayMirrors.Refused refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "hud"));
        assertEquals("layer 'marks' is 3D and display 'hud' is 2D", refused.getMessage());
        assertTrue(program.displays.get("hud").layers.isEmpty());
    }

    @Test
    void theFirstDisplayOwnsTheLayerAndAMirrorTakesNoChangeOfItsOwn() {
        Program program = program();
        program.setLayer("world", "marks", null);
        program.put("world", "marks", "a", box());
        program.mirror("marks", "world", "other");
        assertEquals(List.of(false, DisplayMirrors.MIRRORED), program.put("other", "marks", "x", box()).values());
        assertEquals(List.of(false, DisplayMirrors.MIRRORED), program.setLayer("other", "marks", null).values());
        assertEquals(Set.of("a"), program.displays.get("other").layers.get("marks").keySet());
        // A mirror of a mirror names the owner.
        DisplayMirrors.Refused refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "other", "world"));
        assertEquals("layer 'marks' on display 'other' is a mirror of display 'world'", refused.getMessage());
        // A layer the first display lacks.
        assertEquals(List.of(false, DisplayMirrors.NO_SUCH_LAYER), program.mirror("none", "world", "other").values());
    }

    @Test
    void unmirrorClearAndRemovingTheLayerEndAMirror() {
        Program program = program();
        Kept other = program.displays.get("other");
        program.setLayer("world", "marks", null);
        program.mirror("marks", "world", "other");
        assertTrue(program.mirrors.unmirror(COMPUTER, "marks", Set.of("other")).done());
        assertFalse(other.layers.containsKey("marks"));
        assertTrue(program.put("world", "marks", "a", box()).done());
        assertFalse(other.layers.containsKey("marks"));

        // A clear of the owning display takes the layer off its mirrors.
        program.mirror("marks", "world", "other");
        assertTrue(program.clear("world").done());
        assertFalse(other.layers.containsKey("marks"));
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));

        // A clear of the mirror ends it: the owner's next change goes nowhere else, and no error.
        program.setLayer("world", "marks", null);
        program.mirror("marks", "world", "other");
        program.clear("other");
        assertTrue(program.put("world", "marks", "b", box()).done());
        assertFalse(other.layers.containsKey("marks"));

        // removeLayer on the owner goes from the mirrors too.
        program.mirror("marks", "world", "other");
        assertTrue(program.removeLayer("world", "marks").done());
        assertFalse(other.layers.containsKey("marks"));
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));
    }

    @Test
    void aDisplayOverItsLimitsOrRateRefusesTheMirrorWholeNamingIt() {
        Program program = program();
        program.setLayer("world", "marks", null);
        program.put("world", "marks", "a", box());
        program.put("world", "marks", "b", box());
        Kept other = program.displays.get("other");
        other.most = 1;
        DisplayMirrors.Refused refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "other"));
        assertEquals("display 'other' refused layer 'marks': too_many_objects", refused.getMessage());
        assertFalse(other.layers.containsKey("marks"), "the refused mirror left the layer half shown");
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));

        other.most = 100;
        other.rate = 0;
        refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "other"));
        assertEquals("display 'other' refused layer 'marks': too_fast", refused.getMessage());
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));

        // A later change a mirror refuses ends that mirror and is an error naming it; the owner kept the change.
        other.rate = 100;
        assertTrue(program.mirror("marks", "world", "other").done());
        other.rate = 0;
        refused = assertThrows(DisplayMirrors.Refused.class, () -> program.put("world", "marks", "c", box()));
        assertEquals("display 'other' refused layer 'marks' (too_fast), so it no longer mirrors it; it stays on 'other' as that display's own"
                + " (its removal was refused)", refused.getMessage());
        assertTrue(program.displays.get("world").layers.get("marks").containsKey("c"));
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));
    }

    @Test
    void aDisplayThatRefusesToGiveTheLayerBackKeepsItAsItsOwnAndSaysSo() {
        Program program = program();
        program.setLayer("world", "marks", null);
        program.put("world", "marks", "a", box());
        Kept other = program.displays.get("other");
        // Its rate takes the layer but not its objects, nor the roll-back's removal: the layer stays there, known as that display's own.
        other.rate = 1;
        DisplayMirrors.Refused refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "other"));
        assertEquals("display 'other' refused layer 'marks': too_fast; it stays on 'other' as that display's own (its removal was refused)",
                refused.getMessage());
        assertTrue(other.layers.containsKey("marks"));
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));
        other.rate = 100;
        refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "other"));
        assertEquals("display 'other' already has a layer 'marks'", refused.getMessage());
        // The program can take it off itself, and then mirror it.
        assertTrue(program.removeLayer("other", "marks").done());
        assertFalse(other.layers.containsKey("marks"));
        assertTrue(program.mirror("marks", "world", "other").done());
        assertEquals(Map.of("a", box()), other.layers.get("marks"));

        // A mirror whose removal is refused when the owner's layer goes stays known there too.
        other.rate = 0;
        assertTrue(program.removeLayer("world", "marks").done());
        assertTrue(other.layers.containsKey("marks"));
        other.rate = 100;
        refused = assertThrows(DisplayMirrors.Refused.class, () -> {
            program.setLayer("world", "marks", null);
            program.mirror("marks", "world", "other");
        });
        assertEquals("display 'other' already has a layer 'marks'", refused.getMessage());
    }

    @Test
    void aResetForgetsEveryMirror() {
        Program program = program();
        program.setLayer("world", "marks", null);
        program.mirror("marks", "world", "other");
        program.mirrors.reset();
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));
        // The layer is forgotten too: as after a reboot, the program makes it again before it mirrors it.
        assertEquals(List.of(false, DisplayMirrors.NO_SUCH_LAYER), program.mirror("marks", "world", "other").values());
    }

    @Test
    void aPrivateLayerNeverReachesAPublicDisplayAndAPublicOneMayReachAPrivateOne() {
        Program program = program();
        program.setLayer("world", "marks", null);
        DisplayMirrors.Refused refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "top"));
        assertEquals("layer 'marks' is private and display 'top' is public", refused.getMessage());
        assertFalse(program.displays.get("top").layers.containsKey("marks"));

        program.setLayer("world", "shared", table("public", true));
        assertTrue(program.mirror("shared", "world", "top").done());
        assertTrue(program.displays.get("top").layers.containsKey("shared"));
        // Made private later: it leaves the public display.
        assertThrows(DisplayMirrors.Refused.class, () -> program.setLayer("world", "shared", table("public", false)));
        assertFalse(program.displays.get("top").layers.containsKey("shared"));

        program.setLayer("top", "beam", table("public", true));
        program.put("top", "beam", "a", box());
        assertTrue(program.mirror("beam", "top", "world").done());
        assertEquals(Set.of("a"), program.displays.get("world").layers.get("beam").keySet());
    }

    @Test
    void aDisplayWithItsOwnLayerOfTheNameIsNotTakenOver() {
        Program program = program();
        program.setLayer("world", "marks", null);
        program.setLayer("other", "marks", null);
        program.put("other", "marks", "mine", box());
        DisplayMirrors.Refused refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "other"));
        assertEquals("display 'other' already has a layer 'marks'", refused.getMessage());
        assertEquals(Set.of("mine"), program.displays.get("other").layers.get("marks").keySet());
    }

    @Test
    void aKindTheMirrorDoesNotDrawRefusesTheMirrorOrEndsIt() {
        Program program = program();
        Kept boxes = program.add("boxes", new Kept(new DisplayCapabilities(3, List.of("box"), List.of("world"), List.of("blocks"), List.of(), false)));
        program.setLayer("world", "marks", null);
        program.put("world", "marks", "ball", table("kind", "sphere"));
        DisplayMirrors.Refused refused = assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "boxes"));
        assertEquals("display 'boxes' refused layer 'marks': unsupported (object 'ball')", refused.getMessage());
        assertFalse(boxes.layers.containsKey("marks"));

        program.remove("world", "marks", "ball");
        assertTrue(program.mirror("marks", "world", "boxes").done());
        assertThrows(DisplayMirrors.Refused.class, () -> program.put("world", "marks", "ball", table("kind", "sphere")));
        assertFalse(boxes.layers.containsKey("marks"));
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));
    }

    @Test
    void aLayerItsDisplayLetGoIsForgottenWithItsPublicOption() {
        Program program = program();
        program.setLayer("world", "marks", table("public", true));
        program.put("world", "marks", "a", box());
        program.letGo("world", "marks");
        assertEquals(List.of(false, DisplayMirrors.NO_SUCH_LAYER), program.mirror("marks", "world", "top").values());
        assertTrue(program.displays.get("top").layers.isEmpty(), "a layer its own display lost was shown");

        // Remade without public, it is private again, whatever the lost one was: straight away too, with no mirror asked for between.
        assertTrue(program.setLayer("world", "marks", null).done());
        assertEquals("layer 'marks' is private and display 'top' is public",
                assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "top")).getMessage());
        program.setLayer("world", "marks", table("public", true));
        program.letGo("world", "marks");
        assertTrue(program.setLayer("world", "marks", table("x", 1.0)).done());
        assertThrows(DisplayMirrors.Refused.class, () -> program.mirror("marks", "world", "top"));
        assertTrue(program.mirror("marks", "world", "other").done());
        assertEquals(table("x", 1.0), program.displays.get("other").options.get("marks"));
        assertEquals(Set.of(), program.displays.get("other").layers.get("marks").keySet(), "an object of the lost layer came back");
    }

    @Test
    void aLayerItsDisplayLetGoLeavesItsMirrorsAtTheNextCall() {
        Program program = program();
        Kept other = program.displays.get("other");
        for (int call = 0; call < 6; call++) {
            program.setLayer("world", "marks", null);
            program.put("world", "marks", "a", box());
            assertTrue(program.mirror("marks", "world", "other").done());
            program.letGo("world", "marks");
            DisplayMirrors.Answer answer = switch (call) {
                case 0 -> program.put("world", "marks", "b", box());
                case 1 -> program.putAll("world", "marks", new TreeMap<>(Map.of("b", box())));
                case 2 -> program.remove("world", "marks", "a");
                case 3 -> program.removeLayer("world", "marks");
                case 4 -> program.setLayer("world", "marks", null);
                default -> program.put("other", "marks", "b", box());
            };
            assertEquals(call == 4, answer.done(), "call " + call + " said " + answer.values());
            assertFalse(other.layers.containsKey("marks"), "call " + call + " left the lost layer on its mirror");
            assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"), "call " + call);
        }
    }

    @Test
    void aMirrorItsDisplayLetGoIsShownWholeWhenMirroredAgainAndNeverRemadeInPart() {
        Program program = program();
        Kept other = program.displays.get("other");
        program.setLayer("world", "marks", table("x", 4.0));
        program.put("world", "marks", "a", box());
        program.mirror("marks", "world", "other");
        program.letGo("other", "marks");
        assertTrue(program.mirror("marks", "world", "other").done());
        assertEquals(Set.of("a"), other.layers.get("marks").keySet());
        assertEquals(table("x", 4.0), other.options.get("marks"));

        // A change of the options would make an empty layer there: the mirror ends instead, and says so.
        program.letGo("other", "marks");
        DisplayMirrors.Refused refused = assertThrows(DisplayMirrors.Refused.class, () -> program.setLayer("world", "marks", table("x", 5.0)));
        assertEquals("display 'other' refused layer 'marks' (no_such_layer), so it no longer mirrors it", refused.getMessage(),
                "it says more: nothing stayed there");
        assertFalse(other.layers.containsKey("marks"));
        assertEquals(List.of(), program.mirrors.mirroredOn("world", "marks"));
        // Nothing stayed there, so the layer can be mirrored again.
        assertTrue(program.mirror("marks", "world", "other").done());
        assertEquals(table("x", 5.0), other.options.get("marks"));
    }

    @Test
    void aDisplayOutOfReachOrOneThatCanNotSayKeepsTheRecord() {
        Program program = program();
        program.setLayer("world", "marks", null);
        program.put("world", "marks", "a", box());
        Holder world = (Holder) program.displays.get("world");
        world.reached = false;
        program.put("world", "marks", "b", box());
        world.reached = true;
        assertTrue(program.mirror("marks", "world", "other").done());
        assertEquals(Set.of("a", "b"), program.displays.get("other").layers.get("marks").keySet());

        // An addon's display that is no LayerHolder is taken to keep every layer it took.
        program.add("addon", new Kept(3, false, "world"));
        program.setLayer("addon", "own", null);
        program.put("addon", "own", "a", box());
        program.letGo("addon", "own");
        assertTrue(program.mirror("own", "addon", "other").done());
        assertEquals(Set.of("a"), program.displays.get("other").layers.get("own").keySet());
    }

    @Test
    void namesAreAListOfText() {
        assertEquals(List.of("world", "top"), DisplayMirrors.names(table(1.0, "world", 2.0, "top")));
        assertEquals(null, DisplayMirrors.names(table(1.0, "world", 2.0, 3.0)));
        assertEquals(null, DisplayMirrors.names(table("a", "world")));
    }
}
